package fr.alanpradet.fgbxplayer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import fr.alanpradet.fgbxplayer.R

/**
 * [GB Flash Player] Refonte V1 (0.9.4) : fond de l'appli = logo du Discord « Game Boy - Jeux, Homebrews, Mods »,
 * flouté. Les images sont DÉJÀ floutées (le flou en direct n'existe qu'à partir d'Android 12 ; les box TV sont
 * souvent en Android 9). Téléphone portrait : logo centré en haut ; paysage / télé : logo à droite.
 * Thème sombre : voile sombre par-dessus (lisibilité) puis étoiles floutées ; thème clair : logo très discret.
 */
@Composable
fun AppBackground(modifier: Modifier = Modifier) {
    val dark = isDarkTheme()
    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val portrait = maxWidth < maxHeight
        val logoSize = if (portrait) maxWidth * 1.45f else maxHeight * 1.35f
        val place = if (portrait) Modifier.align(Alignment.TopCenter).offset(y = 24.dp)
        else Modifier.align(Alignment.CenterEnd).offset(x = logoSize * 0.12f)
        val logo = place.requiredSize(logoSize).rotate(-8f)
        Image(
            painterResource(R.drawable.fond_logo_flou), contentDescription = null,
            modifier = logo.alpha(if (dark) 0.7f else 0.3f), contentScale = ContentScale.Fit
        )
        if (dark) {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color(0x2608080C), Color(0xC708080C)),
                            center = Offset(size.width / 2f, size.height * 0.35f),
                            radius = maxOf(size.width, size.height) * 0.8f
                        )
                    )
                }
            )
            Image(
                painterResource(R.drawable.fond_etoiles), contentDescription = null,
                modifier = logo.alpha(0.95f), contentScale = ContentScale.Fit
            )
        }
    }
}
