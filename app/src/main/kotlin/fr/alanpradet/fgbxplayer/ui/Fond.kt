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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
fun AppBackground(modifier: Modifier = Modifier, gameBackdrop: ImageBitmap? = null) {
    val dark = isDarkTheme()
    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val portrait = maxWidth < maxHeight
        val logoSize = if (portrait) maxWidth * 1.45f else maxHeight * 1.35f
        val place = if (portrait) Modifier.align(Alignment.TopCenter).offset(y = 24.dp)
        else Modifier.align(Alignment.CenterEnd).offset(x = logoSize * 0.12f)
        val logo = place.requiredSize(logoSize).rotate(-8f)
        // Le logo s'efface quand le fond d'un jeu arrive (les deux ne se superposent pas)
        val logoAlpha by animateFloatAsState(if (gameBackdrop == null) 1f else 0f, tween(700), label = "logo")
        Image(
            painterResource(R.drawable.fond_logo_flou), contentDescription = null,
            modifier = logo.alpha((if (dark) 0.7f else 0.3f) * logoAlpha), contentScale = ContentScale.Fit
        )
        // [GB Flash Player] Cartouche identifiée : écran titre du jeu, flouté, PAR-DESSUS le fond de base
        // (fondu enchaîné quand on change de cartouche ; disparaît à la déconnexion).
        Crossfade(targetState = gameBackdrop, animationSpec = tween(700), label = "fondJeu") { img ->
            if (img != null) {
                Image(
                    bitmap = img, contentDescription = null, contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,      // agrandissement lissé = flou (toutes versions d'Android)
                    modifier = Modifier.fillMaxSize().blur(10.dp).alpha(if (dark) 0.75f else 0.35f)  // blur : Android 12+
                )
            }
        }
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
            if (gameBackdrop == null) Image(
                painterResource(R.drawable.fond_etoiles), contentDescription = null,
                modifier = logo.alpha(0.95f), contentScale = ContentScale.Fit
            )
        }
    }
}

/**
 * Image très réduite (réductions successives lissées = flou « boîte ») pour le fond d'un jeu.
 * Affichée agrandie avec lissage : rendu flou même sans le flou d'Android 12. null si illisible.
 */
fun loadBlurredBackdrop(file: java.io.File): ImageBitmap? = try {
    val src = android.graphics.BitmapFactory.decodeFile(file.path)
    if (src == null) null else {
        var b: android.graphics.Bitmap = src
        while (b.width > 100) {   // moins réduit = moins flou
            val nb = android.graphics.Bitmap.createScaledBitmap(b, b.width / 2, maxOf(1, b.height / 2), true)
            if (b !== src) b.recycle()
            b = nb
        }
        val up = android.graphics.Bitmap.createScaledBitmap(b, b.width * 3, b.height * 3, true)
        if (b !== src) b.recycle()
        src.recycle()
        up.asImageBitmap()
    }
} catch (_: Throwable) { null }
