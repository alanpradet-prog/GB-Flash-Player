package fr.alanpradet.gbflashplayer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import fr.alanpradet.gbflashplayer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Niveaux du flou du fond d'écran (Paramètres) : 0 = Aucun, 1 = Léger (défaut), 2 = Fort. Rayon en pixels d'une image de 1600 px de large. */
private val BLUR_RADIUS = intArrayOf(0, 2, 12)

/** Flou en boîte (3 passes) sur une copie réduite : même code sur toutes les versions d'Android, télé comme téléphone. */
private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horiz: Boolean) {
    val len = if (horiz) w else h
    val lines = if (horiz) h else w
    val div = 2 * r + 1
    for (l in 0 until lines) {
        var sr = 0; var sg = 0; var sb = 0
        for (k in -r..r) {
            val i = k.coerceIn(0, len - 1)
            val c = src[if (horiz) l * w + i else i * w + l]
            sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
        }
        for (i in 0 until len) {
            dst[if (horiz) l * w + i else i * w + l] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            val a = src[if (horiz) l * w + (i + r + 1).coerceAtMost(len - 1) else (i + r + 1).coerceAtMost(len - 1) * w + l]
            val s = src[if (horiz) l * w + (i - r).coerceAtLeast(0) else (i - r).coerceAtLeast(0) * w + l]
            sr += ((a shr 16) and 255) - ((s shr 16) and 255)
            sg += ((a shr 8) and 255) - ((s shr 8) and 255)
            sb += (a and 255) - (s and 255)
        }
    }
}

private fun blurredBitmap(ctx: android.content.Context, res: Int, radius: Int): ImageBitmap? = runCatching {
    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
    val bmp = android.graphics.BitmapFactory.decodeResource(ctx.resources, res, opts) ?: return null
    val w = bmp.width; val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val r = maxOf(1, Math.round(radius * w / 800f))
    val tmp = IntArray(px.size)
    repeat(3) { blurPass(px, tmp, w, h, r, true); blurPass(tmp, px, w, h, r, false) }
    val out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    out.setPixels(px, 0, w, 0, 0, w, h)
    out.asImageBitmap()
}.getOrNull()

@Composable
private fun blurredPainter(res: Int, level: Int): Painter {
    val base = painterResource(res)
    if (level <= 0) return base
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, res, level) {
        value = withContext(Dispatchers.Default) { blurredBitmap(ctx, res, BLUR_RADIUS[level.coerceIn(0, 2)]) }
    }
    return bmp?.let { BitmapPainter(it) } ?: base
}

/**
 * [GB Flash Player] Refonte V1 : fond de l'appli = un des fonds dessinés pour l'appli (au choix dans les Paramètres),
 * à peine flouté (flou léger déjà appliqué dans l'image : rien à calculer, toutes versions d'Android).
 * Un voile par-dessus garde les textes lisibles (sombre en thème noir, clair en thème blanc).
 */
/** Fonds d'écran au choix (Paramètres > Fond d'écran). L'ordre est enregistré : nouveaux fonds TOUJOURS à la fin. */
/** (image ou null = fond uni, nom traduit dans strings.xml) */
val WALLPAPERS: List<Pair<Int?, Int>> = listOf(
    R.drawable.fond_1 to R.string.wallpaper_1,
    R.drawable.fond_2 to R.string.wallpaper_2,
    R.drawable.fond_3 to R.string.wallpaper_3,
    R.drawable.fond_4 to R.string.wallpaper_4,
    R.drawable.fond_5 to R.string.wallpaper_5,
    null to R.string.wallpaper_gbrewfr,
    R.drawable.fond_6 to R.string.wallpaper_6,
)

@Composable
private fun solidBackground() = if (isDarkTheme()) Color(0xFF11111B) else Color(0xFFDEE2FF)

@Composable
internal fun wallpaperPainter(res: Int?): Painter =
    if (res == null) ColorPainter(solidBackground()) else painterResource(res)

/** Version portrait (logo centré) des fonds dont le logo est à droite : choisie par le code selon la forme de l'écran, pas par une ressource (les aperçus des Paramètres restent en paysage). */
private val PORTRAIT_VARIANT: Map<Int, Int> = mapOf(
    R.drawable.fond_1 to R.drawable.fond_1_port,
    R.drawable.fond_6 to R.drawable.fond_6_port,
)

@Composable
fun AppBackground(modifier: Modifier = Modifier, wallpaper: Int = 0, blur: Int = 1) {
    val res = WALLPAPERS.getOrElse(wallpaper) { WALLPAPERS[0] }.first
    if (res == null) {
        Box(modifier.fillMaxSize().background(solidBackground()))
        return
    }
    val colors = when {
        isGBrewTheme() -> listOf(Color(0xB31E1E2E), Color(0xED11111B))
        isDarkTheme() -> listOf(Color(0x5908080C), Color(0xA608080C))
        else -> listOf(Color(0xA6FFFFFF), Color(0xD9FFFFFF))
    }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val img = if (maxHeight > maxWidth) PORTRAIT_VARIANT[res] ?: res else res
        Image(
            blurredPainter(img, blur), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors,
                        center = Offset(size.width / 2f, size.height * 0.4f),
                        radius = maxOf(size.width, size.height) * 0.75f
                    )
                )
            }
        )
    }
}
