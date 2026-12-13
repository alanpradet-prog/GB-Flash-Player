package fr.alanpradet.fgbxplayer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
val WALLPAPERS: List<Pair<Int, String>> = listOf(
    R.drawable.fond_1 to "Logo du Discord, bleu GBA",
    R.drawable.fond_2 to "Bleu GBA, motifs",
    R.drawable.fond_3 to "Violet Game Boy Color",
    R.drawable.fond_4 to "Écran Game Boy vert",
    R.drawable.fond_5 to "Nuit pixel",
    R.drawable.fond_gbrewfr to "GBrewFR",
)

@Composable
internal fun wallpaperPainter(res: Int): Painter {
    if (res != R.drawable.fond_gbrewfr) return painterResource(res)
    // Partie illustrée de la bannière GBrewFR (1500 × 500), sans le slogan ni le bandeau inférieur.
    return BitmapPainter(
        ImageBitmap.imageResource(res),
        srcOffset = IntOffset(824, 0),
        srcSize = IntSize(676, 430)
    )
}

@Composable
fun AppBackground(modifier: Modifier = Modifier, wallpaper: Int = 0) {
    val res = WALLPAPERS.getOrElse(wallpaper) { WALLPAPERS[0] }.first
    val mountains = res == R.drawable.fond_gbrewfr
    val colors = when {
        mountains && isDarkTheme() -> listOf(Color(0x3311111B), Color(0x6611111B))
        isGBrewTheme() -> listOf(Color(0xB31E1E2E), Color(0xED11111B))
        isDarkTheme() -> listOf(Color(0x5908080C), Color(0xA608080C))
        else -> listOf(Color(0xA6FFFFFF), Color(0xD9FFFFFF))
    }
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(
            wallpaperPainter(res), contentDescription = null,
            alignment = if (mountains) Alignment.BottomCenter else Alignment.Center,
            contentScale = if (mountains) ContentScale.FillWidth else ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(if (mountains) Color(0xFF11111B) else Color.Transparent)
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
