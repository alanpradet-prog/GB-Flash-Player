package fr.alanpradet.gbflashplayer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Épaisseur du contour blanc net (vers l'intérieur de l'élément). */
private val RING = 2.5.dp

/** Portée du halo fondu vers l'extérieur. */
private val HALO_REACH = 16.dp

/** Nombre de couches du halo : plus il y en a, plus le dégradé est lisse (pas de « marches »). */
private const val HALO_LAYERS = 28

/** Opacité du halo au ras du bord ; elle décroît ensuite en courbe douce jusqu'à 0. */
private const val HALO_PEAK = 0.26f

/**
 * Opacité de chaque couche, calculée pour que l'opacité CUMULÉE à la distance d du bord suive
 * HALO_PEAK * (1 - d/portée)^2 (fondu progressif, sans plateau ni bord net).
 * Index 0 = couche la plus large (extérieure).
 */
private val HALO_ALPHAS: FloatArray = FloatArray(HALO_LAYERS).also { a ->
    // bande k (1 = au ras du bord … N = tout au bout) : cumul cible C_k
    fun cum(k: Int): Float {
        val d = (k - 1) / HALO_LAYERS.toFloat()
        val f = 1f - d
        return HALO_PEAK * f * f
    }
    // (1 - a_k) = (1 - C_k) / (1 - C_{k+1}), la couche la plus large (k = N) porte C_N seule
    for (k in HALO_LAYERS downTo 1) {
        val next = if (k == HALO_LAYERS) 0f else cum(k + 1)
        val keep = (1f - cum(k)) / (1f - next)
        a[HALO_LAYERS - k] = (1f - keep).coerceIn(0f, 1f)
    }
}

/**
 * Surbrillance TV / télécommande, qui épouse EXACTEMENT [shape] (la forme réelle de l'élément) :
 *  - un contour blanc fin dessiné à l'intérieur du bord ;
 *  - un halo blanc très doux, uniquement à l'extérieur (rien n'est teinté à l'intérieur du bouton),
 *    dont l'intensité décroît progressivement jusqu'à zéro ;
 *  - une apparition / disparition en fondu quand le focus arrive ou part.
 *
 * À appliquer AVANT .clip() / .clickable (ou directement sur le modifier d'un Button), avec la même
 * forme que l'élément : boutons Material = CircleShape (pilule), cartes = RoundedCornerShape(n.dp).
 */
fun Modifier.tvFocusGlow(shape: Shape): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .tvFocusGlowWhen(focused, shape)
}

/**
 * Même halo et même contour que [tvFocusGlow], mais le focus est donné de l'extérieur : pour dessiner la sélection
 * sur une partie d'un élément (ex. la jaquette d'une pochette du Jukebox, dont l'élément entier reçoit le focus).
 */
fun Modifier.tvFocusGlowWhen(focused: Boolean, shape: Shape): Modifier = composed {
    val progress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "tvFocusGlow"
    )
    this
        .drawWithContent {
            val on = progress > 0.01f
            val path = if (on) {
                Path().apply {
                    when (val o = shape.createOutline(size, layoutDirection, this@drawWithContent)) {
                        is Outline.Rectangle -> addRect(o.rect)
                        is Outline.Rounded -> addRoundRect(o.roundRect)
                        is Outline.Generic -> addPath(o.path)
                    }
                }
            } else null

            // 1) Halo : couches fines et très transparentes, uniquement HORS de la forme.
            if (path != null) {
                clipPath(path, ClipOp.Difference) {
                    val reach = HALO_REACH.toPx()
                    for (i in HALO_LAYERS downTo 1) {
                        val t = i / HALO_LAYERS.toFloat()          // 1 = couche la plus large
                        val w = 2f * reach * t                      // trait centré sur le bord : w/2 dehors
                        drawPath(
                            path = path,
                            color = Color.White.copy(alpha = HALO_ALPHAS[HALO_LAYERS - i] * progress),
                            style = Stroke(width = w, join = StrokeJoin.Round)
                        )
                    }
                }
            }

            drawContent()

            // 2) Contour net, fin, centré sur le bord de la forme (il recouvre la jonction entre le
            //    bouton et le halo : plus de liseré sombre dû à l'anti-crénelage des deux découpes).
            if (path != null) {
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = progress),
                    style = Stroke(width = RING.toPx(), join = StrokeJoin.Round)
                )
            }
        }
}

/** Version pratique : coins arrondis de [cornerRadius] (les rayons trop grands sont ramenés à la forme réelle). */
fun Modifier.tvFocusGlow(cornerRadius: Dp = 6.dp): Modifier = tvFocusGlow(RoundedCornerShape(cornerRadius))

/** Pour les boutons Material (forme « pilule » par défaut). */
fun Modifier.tvFocusPill(): Modifier = tvFocusGlow(CircleShape)

/**
 * [GB Flash Player] Télécommande : appui LONG sur OK. Compose ne déclenche pas toujours onLongClick avec une touche,
 * alors on gère OK nous-mêmes : relâché vite = [onClick], maintenu (la touche se répète) = [onLong] une seule fois.
 * À placer AVANT combinedClickable (au doigt, c'est combinedClickable qui gère l'appui long).
 */
fun Modifier.tvOkLongPress(onClick: () -> Unit, onLong: () -> Unit): Modifier = composed {
    var fired by remember { mutableStateOf(false) }
    var down by remember { mutableStateOf(false) }
    this.onPreviewKeyEvent { e ->
        val k = e.nativeKeyEvent
        val ok = k.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || k.keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
            k.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
        if (!ok) return@onPreviewKeyEvent false
        when (k.action) {
            android.view.KeyEvent.ACTION_DOWN -> {
                if (k.repeatCount == 0) { down = true; fired = false }
                else if (down && !fired) { fired = true; onLong() }
                true
            }
            android.view.KeyEvent.ACTION_UP -> {
                if (down && !fired) onClick()
                down = false; fired = false
                true
            }
            else -> false
        }
    }
}
