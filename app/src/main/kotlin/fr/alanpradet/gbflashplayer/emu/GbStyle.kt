package fr.alanpradet.gbflashplayer.emu

import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

// ───────────────────────────── Palette Game Boy ─────────────────────────────
internal val GbGray = Color(0xFFB4B6BB)      // fond de la façade
internal val GbBezel = Color(0xFF2A2A2E)     // cadre sombre autour de l'écran
internal val GbDark = Color(0xFF2E2E33)      // croix directionnelle
internal val GbBlue = Color(0xFF0B3D91)      // textes (SELECT / START / A / B / logo)
internal val GbaPurple = Color(0xFF5B4B9E)    // coque Game Boy Advance (violet)
internal val GbaGray = Color(0xFFA6A6AE)      // boutons gris
internal val GbaGrayDark = Color(0xFF80808A)  // croix
internal val GbaTitle = Color(0xFFE9E5F8)     // titre sur la coque violette
internal val GbMagentaLight = Color(0xFFA43C70)
internal val GbMagentaDark = Color(0xFF7A2250)

// ──────────────────── Zone tactile « glissante » multi-doigts ────────────────────

/**
 * Zone qui suit chaque doigt en continu : on peut GLISSER d'une direction / d'un bouton à l'autre
 * sans lever le doigt. [keysAt] donne les touches actives pour une position (en pixels) dans la zone ;
 * à chaque événement on compare à l'état précédent et on envoie seulement les appuis / relâchements.
 */
@Composable
internal fun SlideZone(
    modifier: Modifier,
    press: (Int, Boolean) -> Unit,
    keysAt: (Offset, IntSize) -> Set<Int>,
    content: @Composable BoxScope.(Set<Int>) -> Unit
) {
    val pressRef by rememberUpdatedState(press)
    val hitRef by rememberUpdatedState(keysAt)
    var active by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val downSet = remember { HashSet<Int>() }
    DisposableEffect(Unit) {
        onDispose {
            downSet.forEach { pressRef(it, false) }
            downSet.clear()
        }
    }
    Box(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent()
                    val now = HashSet<Int>()
                    for (c in ev.changes) {
                        if (c.pressed) now.addAll(hitRef(c.position, size))
                        c.consume()
                    }
                    for (k in downSet) if (k !in now) pressRef(k, false)
                    for (k in now) if (k !in downSet) pressRef(k, true)
                    downSet.clear()
                    downSet.addAll(now)
                    if (active != now) active = now
                }
            }
        }
    ) { content(active) }
}

/** Croix directionnelle : 8 directions (diagonales comprises), zone morte au centre. */
internal fun dpadHit(p: Offset, s: IntSize): Set<Int> {
    val half = s.width / 2f
    val dx = p.x - s.width / 2f
    val dy = p.y - s.height / 2f
    val dist = sqrt(dx * dx + dy * dy)
    if (dist < half * 0.14f || dist > half * 1.8f) return emptySet()
    val out = HashSet<Int>(2)
    if (abs(dx) / dist > 0.383f) out += if (dx < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
    if (abs(dy) / dist > 0.383f) out += if (dy < 0) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
    return out
}

/** Bouton rond / pastille : (touche, centre en fraction de la zone, rayon en fraction de la largeur). */
internal class HitItem(val key: Int, val cx: Float, val cy: Float, val r: Float)

/** Touche la plus proche du doigt (tolérance [maxRatio] × rayon) : permet de glisser A ↔ B. */
internal fun nearestHit(p: Offset, s: IntSize, items: List<HitItem>, maxRatio: Float = 1.5f): Set<Int> {
    var best: HitItem? = null
    var bestRatio = Float.MAX_VALUE
    for (it in items) {
        val dx = p.x - it.cx * s.width
        val dy = p.y - it.cy * s.height
        val ratio = sqrt(dx * dx + dy * dy) / (it.r * s.width)
        if (ratio < bestRatio) { bestRatio = ratio; best = it }
    }
    return if (best != null && bestRatio <= maxRatio) setOf(best.key) else emptySet()
}

// ──────────────────────────── Croix directionnelle ────────────────────────────

@Composable
internal fun GbDpad(modifier: Modifier, press: (Int, Boolean) -> Unit, size: Dp, gba: Boolean = false) {
    val body = if (gba) GbaGrayDark else GbDark
    val hub = if (gba) Color(0xFF6A6A74) else Color(0xFF222226)
    SlideZone(modifier.size(size), press, ::dpadHit) { act ->
        Canvas(Modifier.size(size)) {
            val s = this.size.minDimension
            val t = s / 3f
            val r = CornerRadius(s * 0.09f)
            fun cross(dy: Float, c: Color) {
                drawRoundRect(c, Offset(0f, t + dy), Size(s, t), r)
                drawRoundRect(c, Offset(t, dy), Size(t, s), r)
            }
            cross(s * 0.03f, Color(0x40000000))
            cross(0f, body)
            val hi = Color(0x33FFFFFF)
            if (KeyEvent.KEYCODE_DPAD_LEFT in act) drawRoundRect(hi, Offset(0f, t), Size(t, t), r)
            if (KeyEvent.KEYCODE_DPAD_RIGHT in act) drawRoundRect(hi, Offset(2 * t, t), Size(t, t), r)
            if (KeyEvent.KEYCODE_DPAD_UP in act) drawRoundRect(hi, Offset(t, 0f), Size(t, t), r)
            if (KeyEvent.KEYCODE_DPAD_DOWN in act) drawRoundRect(hi, Offset(t, 2 * t), Size(t, t), r)
            drawCircle(hub, s * 0.15f, Offset(s / 2, s / 2))
            // flèches discrètes
            val a = t * 0.2f
            val tri = Path().apply {
                moveTo(s / 2, t * 0.5f - a)
                lineTo(s / 2 - a, t * 0.5f + a * 0.7f)
                lineTo(s / 2 + a, t * 0.5f + a * 0.7f)
                close()
            }
            for (angle in floatArrayOf(0f, 90f, 180f, 270f)) {
                rotate(angle, Offset(s / 2, s / 2)) { drawPath(tri, Color(0x22FFFFFF)) }
            }
        }
    }
}

// ─────────────────────────────── Boutons A / B ───────────────────────────────

/**
 * Même disposition que les anciens boutons : B en bas à gauche, A en haut à droite, dans un cadre
 * (2s + 20) × 2s ; [s] = diamètre d'un bouton.
 *  - GB / GBC : boutons magenta, libellés bleus penchés sous les boutons (zone agrandie vers le bas).
 *  - GBA      : boutons gris, lettre « gravée » dans le bouton.
 */
@Composable
internal fun GbButtonsAB(modifier: Modifier, press: (Int, Boolean) -> Unit, s: Dp, gba: Boolean = false, angle: Float? = null) {
    val sv = s.value
    val extra = if (gba) 0f else sv * 0.45f       // place pour les libellés GB sous les boutons
    val r = sv / 2f
    val w: Float
    val h: Float
    val bC: Offset
    val aC: Offset
    if (angle == null) {
        // Disposition d'origine : B en bas à gauche, A en haut à droite
        w = sv * 2 + 20f
        h = sv * 2 + extra
        bC = Offset(r, sv * 2 - r)                // centre de B (dp)
        aC = Offset(w - r, r)                     // centre de A (dp)
    } else {
        // Bloc tourné / en miroir : même écart entre les centres, [angle] = direction de B vers A (degrés,
        // 0 = A à droite, sens des aiguilles d'une montre). Les lettres restent droites.
        val half = hypot(sv + 20f, sv) / 2f
        val t = Math.toRadians(angle.toDouble())
        val dx = (half * cos(t)).toFloat()
        val dy = (half * sin(t)).toFloat()
        val labelW = if (gba) 0f else sv * 0.4f
        w = abs(dx) * 2 + sv + labelW
        h = abs(dy) * 2 + sv + extra
        val c = Offset(r + abs(dx), r + abs(dy))
        aC = c + Offset(dx, dy)
        bC = c - Offset(dx, dy)
    }
    val items = listOf(
        HitItem(KeyEvent.KEYCODE_BUTTON_B, bC.x / w, bC.y / h, r / w),
        HitItem(KeyEvent.KEYCODE_BUTTON_A, aC.x / w, aC.y / h, r / w),
    )
    SlideZone(modifier.size(w.dp, h.dp), press, { p, z -> nearestHit(p, z, items) }) { act ->
        Canvas(Modifier.size(w.dp, h.dp)) {
            val k = size.width / w   // dp -> px
            for (it in items) {
                val c = Offset(it.cx * size.width, it.cy * size.height)
                val rr = r * k
                val down = it.key in act
                drawCircle(Color(0x44000000), rr, c + Offset(0f, rr * if (down) 0.05f else 0.14f))
                val cc = c + Offset(0f, if (down) rr * 0.05f else 0f)
                val light = if (gba) Color(0xFFBDBDC5) else GbMagentaLight
                val dark = if (gba) Color(0xFF8A8A94) else GbMagentaDark
                drawCircle(
                    Brush.radialGradient(
                        listOf(if (down) dark else light, dark),
                        center = cc + Offset(-rr * 0.3f, -rr * 0.3f), radius = rr * 1.4f
                    ),
                    rr * if (down) 0.96f else 1f, cc
                )
            }
        }
        if (gba) {
            // Lettre « taillée » dans le bouton : ombre sombre + reflet clair décalé
            val fs = (sv * 0.42f).sp
            for ((label, c) in listOf("B" to bC, "A" to aC)) {
                Box(Modifier.offset((c.x - r).dp, (c.y - r).dp).size(s), contentAlignment = Alignment.Center) {
                    Text(label, color = Color(0x99FFFFFF), fontSize = fs, fontWeight = FontWeight.Black,
                        modifier = Modifier.offset(1.2.dp, 1.2.dp))
                    Text(label, color = Color(0xFF55555F), fontSize = fs, fontWeight = FontWeight.Black)
                }
            }
        } else {
            val fs = (sv * 0.36f).sp
            Text(
                "B", color = GbBlue, fontSize = fs, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
                modifier = Modifier.align(Alignment.TopStart).offset((bC.x + r * 0.55f).dp, (bC.y + r * 0.85f).dp).rotate(-20f)
            )
            Text(
                "A", color = GbBlue, fontSize = fs, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
                modifier = Modifier.align(Alignment.TopStart).offset((aC.x + r * 0.75f).dp, (aC.y + r * 0.55f).dp).rotate(-20f)
            )
        }
    }
}

/** Taille de la zone d'UN bouton A ou B : rond de diamètre [s] + place du libellé GB (en bas à droite). */
internal fun gbSingleSize(s: Dp, gba: Boolean): Pair<Dp, Dp> =
    if (gba) s to s else (s * 1.4f) to (s * 1.45f)

/**
 * Un seul bouton A ou B (même dessin que [GbButtonsAB]) : sert quand A et B se placent
 * et se règlent séparément. Le rond est en haut à gauche de la zone.
 */
@Composable
internal fun GbSingleButton(modifier: Modifier, press: (Int, Boolean) -> Unit, key: Int, label: String, s: Dp, gba: Boolean = false) {
    val sv = s.value
    val (wd, hd) = gbSingleSize(s, gba)
    val w = wd.value
    val h = hd.value
    val r = sv / 2f
    val items = listOf(HitItem(key, r / w, r / h, r / w))
    SlideZone(modifier.size(wd, hd), press, { p, z -> nearestHit(p, z, items) }) { act ->
        Canvas(Modifier.size(wd, hd)) {
            val k = size.width / w
            val c = Offset(r * k, r * k)
            val rr = r * k
            val down = key in act
            drawCircle(Color(0x44000000), rr, c + Offset(0f, rr * if (down) 0.05f else 0.14f))
            val cc = c + Offset(0f, if (down) rr * 0.05f else 0f)
            val light = if (gba) Color(0xFFBDBDC5) else GbMagentaLight
            val dark = if (gba) Color(0xFF8A8A94) else GbMagentaDark
            drawCircle(
                Brush.radialGradient(
                    listOf(if (down) dark else light, dark),
                    center = cc + Offset(-rr * 0.3f, -rr * 0.3f), radius = rr * 1.4f
                ),
                rr * if (down) 0.96f else 1f, cc
            )
        }
        if (gba) {
            val fs = (sv * 0.42f).sp
            Box(Modifier.size(s), contentAlignment = Alignment.Center) {
                Text(label, color = Color(0x99FFFFFF), fontSize = fs, fontWeight = FontWeight.Black,
                    modifier = Modifier.offset(1.2.dp, 1.2.dp))
                Text(label, color = Color(0xFF55555F), fontSize = fs, fontWeight = FontWeight.Black)
            }
        } else {
            Text(
                label, color = GbBlue, fontSize = (sv * 0.36f).sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
                modifier = Modifier.align(Alignment.TopStart).offset((r + r * 0.65f).dp, (r + r * 0.7f).dp).rotate(-20f)
            )
        }
    }
}

/** Taille du bloc A/B d'origine ([GbButtonsAB]) : place de départ de A et B séparés. */
/** Direction de B vers A dans le bloc d'origine (environ −36°) : point de départ du miroir et de la rotation. */
internal const val AB_DEFAULT_ANGLE = -36f

internal fun abGroupSize(s: Dp, gba: Boolean): Pair<Dp, Dp> {
    val sv = s.value
    return (sv * 2 + 20f).dp to (sv * 2 + if (gba) 0f else sv * 0.45f).dp
}

// ───────────────────────────── SELECT / START GB ─────────────────────────────

private const val SS_W = 220f
private const val SS_H = 84f
private val SS_ITEMS = listOf(
    HitItem(KeyEvent.KEYCODE_BUTTON_SELECT, 58f / SS_W, 30f / SS_H, 38f / SS_W),
    HitItem(KeyEvent.KEYCODE_BUTTON_START, 162f / SS_W, 30f / SS_H, 38f / SS_W),
)

@Composable
internal fun GbSelectStart(modifier: Modifier, press: (Int, Boolean) -> Unit, scale: Float = 1f) {
    val w = (SS_W * scale).dp
    val h = (SS_H * scale).dp
    SlideZone(modifier.size(w, h), press, { p, s -> nearestHit(p, s, SS_ITEMS) }) { act ->
        Canvas(Modifier.size(w, h)) {
            val pw = 70.dp.toPx() * scale
            val ph = 20.dp.toPx() * scale
            for (it in SS_ITEMS) {
                val c = Offset(it.cx * size.width, it.cy * size.height)
                val down = it.key in act
                rotate(-28f, c) {
                    drawRoundRect(
                        Color(0x40000000), c - Offset(pw / 2, ph / 2 - ph * 0.18f),
                        Size(pw, ph), CornerRadius(ph / 2)
                    )
                    drawRoundRect(
                        Brush.verticalGradient(
                            if (down) listOf(Color(0xFF3A3A3E), Color(0xFF2E2E32))
                            else listOf(Color(0xFF66666A), Color(0xFF3E3E42)),
                            startY = c.y - ph / 2, endY = c.y + ph / 2
                        ),
                        c - Offset(pw / 2, ph / 2), Size(pw, ph), CornerRadius(ph / 2)
                    )
                }
            }
        }
        val fs = (12 * scale).sp
        Text(
            "SELECT", color = GbBlue, fontSize = fs, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
            modifier = Modifier.align(Alignment.TopStart).offset(w * (30f / SS_W), h * (46f / SS_H)).rotate(-28f)
        )
        Text(
            "START", color = GbBlue, fontSize = fs, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
            modifier = Modifier.align(Alignment.TopStart).offset(w * (140f / SS_W), h * (46f / SS_H)).rotate(-28f)
        )
    }
}

// ───────────────────── Petits boutons MENU / TURBO assortis ─────────────────────

/** Pastille assortie à la façade : bleu GB (MENU) ; TURBO gris foncé, ambre quand actif. */
@Composable
internal fun GbPill(label: String, w: Dp, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(w, 36.dp)
            .background(Color(0x33000000), RoundedCornerShape(18.dp))
            .padding3()
            .background(bg, RoundedCornerShape(18.dp))
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, maxLines = 1, softWrap = false)
    }
}

/** Petit décalage vertical pour laisser voir l'ombre sous la pastille. */
private fun Modifier.padding3(): Modifier = this.then(Modifier.offset(0.dp, (-2).dp))

internal val GbMenuBg = Color(0xFF1F4E9C)
internal val GbTurboOff = Color(0xFF55555A)
internal val GbTurboOn = Color(0xFFE3A21A)

// ───────────────────── SELECT / START Game Boy Advance (2 boutons ronds) ─────────────────────

private const val GS_W = 170f
private const val GS_H = 80f
private val GS_ITEMS = listOf(
    HitItem(KeyEvent.KEYCODE_BUTTON_SELECT, 48f / GS_W, 24f / GS_H, 20f / GS_W),
    HitItem(KeyEvent.KEYCODE_BUTTON_START, 122f / GS_W, 24f / GS_H, 20f / GS_W),
)

@Composable
internal fun GbaSelectStart(modifier: Modifier, press: (Int, Boolean) -> Unit, scale: Float = 1f) {
    val w = (GS_W * scale).dp
    val h = (GS_H * scale).dp
    SlideZone(modifier.size(w, h), press, { p, s -> nearestHit(p, s, GS_ITEMS) }) { act ->
        Canvas(Modifier.size(w, h)) {
            val rr = 17.dp.toPx() * scale
            for (it in GS_ITEMS) {
                val c = Offset(it.cx * size.width, it.cy * size.height)
                val down = it.key in act
                drawCircle(Color(0x44000000), rr, c + Offset(0f, rr * if (down) 0.05f else 0.14f))
                val cc = c + Offset(0f, if (down) rr * 0.05f else 0f)
                drawCircle(
                    Brush.radialGradient(
                        listOf(if (down) Color(0xFF8A8A94) else Color(0xFFBDBDC5), Color(0xFF8A8A94)),
                        center = cc + Offset(-rr * 0.3f, -rr * 0.3f), radius = rr * 1.4f
                    ),
                    rr * if (down) 0.96f else 1f, cc
                )
            }
        }
        val fs = (10 * scale).sp
        for ((label, cx) in listOf("SELECT" to 48f, "START" to 122f)) {
            Box(
                Modifier.align(Alignment.TopStart).offset(((cx - 36f) * scale).dp, (40f * scale).dp).size((72f * scale).dp, (24f * scale).dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = GbaTitle, fontSize = fs, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}
