package fr.alanpradet.fgbxplayer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import fr.alanpradet.fgbxplayer.R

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
)

@Composable
private fun solidBackground() = if (isDarkTheme()) Color(0xFF11111B) else Color(0xFFDEE2FF)

@Composable
internal fun wallpaperPainter(res: Int?): Painter =
    if (res == null) ColorPainter(solidBackground()) else painterResource(res)

@Composable
fun AppBackground(modifier: Modifier = Modifier, wallpaper: Int = 0) {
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
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(
            painterResource(res), contentDescription = null,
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
