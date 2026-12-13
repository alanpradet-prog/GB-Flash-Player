package fr.alanpradet.fgbxplayer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import fr.alanpradet.fgbxplayer.R

/**
 * [GB Flash Player] Refonte V1 : fond de l'appli = un des 5 fonds dessinés pour l'appli (au choix dans les Paramètres),
 * à peine flouté (flou léger déjà appliqué dans l'image : rien à calculer, toutes versions d'Android).
 * Un voile par-dessus garde les textes lisibles (sombre en thème noir, clair en thème blanc).
 */
/** Fonds d'écran au choix (Paramètres > Fond d'écran). L'ordre est enregistré : nouveaux fonds TOUJOURS à la fin. */
/** (image, nom traduit dans strings.xml) */
val WALLPAPERS: List<Pair<Int, Int>> = listOf(
    R.drawable.fond_1 to R.string.wallpaper_1,
    R.drawable.fond_2 to R.string.wallpaper_2,
    R.drawable.fond_3 to R.string.wallpaper_3,
    R.drawable.fond_4 to R.string.wallpaper_4,
    R.drawable.fond_5 to R.string.wallpaper_5,
)

@Composable
fun AppBackground(modifier: Modifier = Modifier, wallpaper: Int = 0) {
    val dark = isDarkTheme()
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(
            painterResource(WALLPAPERS.getOrElse(wallpaper) { WALLPAPERS[0] }.first), contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                // Fond clair : voile sombre léger en thème noir (les panneaux « verre » restent lisibles)
                val colors = if (dark) listOf(Color(0x5908080C), Color(0xA608080C))
                else listOf(Color(0xA6FFFFFF), Color(0xD9FFFFFF))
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
