package fr.alanpradet.gbflashplayer.ui

import fr.alanpradet.gbflashplayer.i18n.tr
import fr.alanpradet.gbflashplayer.i18n.trn
import fr.alanpradet.gbflashplayer.R
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import fr.alanpradet.gbflashplayer.AppViewModel
import fr.alanpradet.gbflashplayer.UiState
import fr.alanpradet.gbflashplayer.CartOrigin
import fr.alanpradet.gbflashplayer.ShareRequest
import fr.alanpradet.gbflashplayer.data.AppTheme
import fr.alanpradet.gbflashplayer.data.BoxArt
import fr.alanpradet.gbflashplayer.data.Backup
import fr.alanpradet.gbflashplayer.data.CustomMeta
import fr.alanpradet.gbflashplayer.data.GameEntry
import fr.alanpradet.gbflashplayer.data.Library
import fr.alanpradet.gbflashplayer.data.SaveSlot
import fr.alanpradet.gbflashplayer.hw.CartInfo
import fr.alanpradet.gbflashplayer.hw.CartMode
import fr.alanpradet.gbflashplayer.hw.GbaSave
import java.io.File
import kotlinx.coroutines.launch

private enum class Tab(private val labelRes: Int) {
    PANEL(R.string.tab_home), LIBRARY(R.string.tab_library), MUSIC(R.string.tab_jukebox), SETTINGS(R.string.tab_settings);
    val label: String get() = tr(labelRes)
}


/** Petite console style Game Boy pour l'onglet Panneau. */
private val GameBoyIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GameBoy",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // boîtier
        path(fill = SolidColor(Color(0xFFB0BEC5))) {
            moveTo(6f, 1.5f)
            horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f)
            verticalLineToRelative(17f)
            curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
            verticalLineToRelative(-17f)
            curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f)
            close()
        }
        // écran
        path(fill = SolidColor(Color(0xFF455A64))) {
            moveTo(7.5f, 3.5f)
            horizontalLineToRelative(9f)
            verticalLineToRelative(8f)
            horizontalLineToRelative(-9f)
            close()
        }
        // D-pad croix
        path(fill = SolidColor(Color(0xFF37474F))) {
            moveTo(9f, 14.5f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(1.2f)
            horizontalLineToRelative(1.2f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-1.2f)
            verticalLineToRelative(1.2f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(-1.2f)
            horizontalLineToRelative(-1.2f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(1.2f)
            close()
        }
        // boutons A B
        path(fill = SolidColor(Color(0xFFC62828))) {
            moveTo(15.2f, 16.2f)
            curveToRelative(0.7f, 0f, 1.2f, 0.5f, 1.2f, 1.2f)
            reflectiveCurveToRelative(-0.5f, 1.2f, -1.2f, 1.2f)
            reflectiveCurveToRelative(-1.2f, -0.5f, -1.2f, -1.2f)
            reflectiveCurveToRelative(0.5f, -1.2f, 1.2f, -1.2f)
            close()
        }
        path(fill = SolidColor(Color(0xFFC62828))) {
            moveTo(17.6f, 14.5f)
            curveToRelative(0.7f, 0f, 1.2f, 0.5f, 1.2f, 1.2f)
            reflectiveCurveToRelative(-0.5f, 1.2f, -1.2f, 1.2f)
            reflectiveCurveToRelative(-1.2f, -0.5f, -1.2f, -1.2f)
            reflectiveCurveToRelative(0.5f, -1.2f, 1.2f, -1.2f)
            close()
        }
    }.build()
}



/** Icône de l'onglet Bibliothèque : une cartouche Game Boy (même style que la console de l'Accueil). */
private val CartridgeIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Cartridge",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // cartouche : silhouette unie avec une petite encoche CARRÉE retirée en haut à droite
        path(fill = SolidColor(Color(0xFFB0BEC5))) {
            moveTo(4.5f, 3f)
            horizontalLineTo(15.5f)
            verticalLineTo(7f)
            horizontalLineTo(19.5f)
            verticalLineTo(20f)
            curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
            horizontalLineToRelative(-14f)
            curveToRelative(-0.55f, 0f, -1f, -0.45f, -1f, -1f)
            verticalLineToRelative(-16f)
            close()
        }
    }.build()
}

/** Couleurs des jaquettes dessinées (jeux sans jaquette) : choisies d'après le titre, toujours les mêmes pour un jeu. */
private val NO_COVER_PALETTE = listOf(
    0xFFE3E6EC to 0xFF8C95A6, 0xFFF2C94C to 0xFFC46A1B, 0xFF6FB1E8 to 0xFF3A3F8F, 0xFFE2564A to 0xFF8E2420,
    0xFFF08A3C to 0xFFA4341F, 0xFF8BD17C to 0xFF2E7D5B, 0xFFC792EA to 0xFF5B3A8F,
)

/**
 * [GB Flash Player] Jaquette dessinée pour un jeu sans jaquette (maquette) : fond dégradé, titre en écriture pixel,
 * et une cartouche Game Boy vue de face, à plat (modèle fourni par le propriétaire). Cartouche gris foncé pour la GBA. Sans titre (aucune cartouche) : la cartouche seule.
 * En petit (mode liste), le titre est caché.
 */
@Composable
private fun NoCoverArt(title: String?, modifier: Modifier = Modifier, gba: Boolean = false) {
    val clean = title?.substringBefore(" (")?.trim()?.ifBlank { null }
    val idx = if (clean == null) 0 else (clean.lowercase().hashCode() and 0x7fffffff) % NO_COVER_PALETTE.size
    val c1 = Color(NO_COVER_PALETTE[idx].first)
    val c2 = Color(NO_COVER_PALETTE[idx].second)
    BoxWithConstraints(modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2)))) {
        val side = if (maxWidth < maxHeight) maxWidth else maxHeight
        val showTitle = clean != null && side >= 80.dp
        if (showTitle) {
            val fs = with(androidx.compose.ui.platform.LocalDensity.current) { (side * 0.095f).toSp() }
            Text(
                clean!!.uppercase(),
                fontFamily = PixelFont,
                fontSize = fs,
                lineHeight = fs * 1.15f,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = androidx.compose.ui.text.TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(Color(0x40000000), androidx.compose.ui.geometry.Offset(2f, 2f), 0f)
                ),
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .padding(top = side * 0.16f, start = side * 0.08f, end = side * 0.08f)
            )
        }
        val cw = side * (if (showTitle) 0.40f else 0.50f)
        androidx.compose.foundation.Canvas(
            Modifier.align(if (showTitle) Alignment.BottomCenter else Alignment.Center)
                .padding(bottom = if (showTitle) side * 0.06f else 0.dp)
                .size(width = cw * 1.03f, height = cw * 1.154f + cw * 0.035f)
        ) { drawFlatCartridge(c1, c2, gba) }
    }
}

/**
 * [GB Flash Player] La même jaquette dessinée que [NoCoverArt], en image : pour Android Auto (grille des jeux,
 * lecteur), la notification et l'écran verrouillé, quand le jeu n'a pas de jaquette (sinon la voiture affiche un
 * triangle d'avertissement). [px] = côté de l'image carrée.
 */
internal fun noCoverBitmap(ctx: android.content.Context, title: String?, gba: Boolean, px: Int): android.graphics.Bitmap {
    val clean = title?.substringBefore(" (")?.trim()?.ifBlank { null }
    val idx = if (clean == null) 0 else (clean.lowercase().hashCode() and 0x7fffffff) % NO_COVER_PALETTE.size
    val c1 = Color(NO_COVER_PALETTE[idx].first)
    val c2 = Color(NO_COVER_PALETTE[idx].second)
    val side = px.toFloat()
    val density = androidx.compose.ui.unit.Density(1f)
    val ld = androidx.compose.ui.unit.LayoutDirection.Ltr
    val showTitle = clean != null
    // même mise en page que NoCoverArt (1 px = 1 dp ici)
    val cw = side * (if (showTitle) 0.40f else 0.50f)
    val cartW = cw * 1.03f
    val cartH = cw * 1.154f + cw * 0.035f
    val cart = androidx.compose.ui.graphics.ImageBitmap(kotlin.math.ceil(cartW).toInt(), kotlin.math.ceil(cartH).toInt())
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(density, ld,
        androidx.compose.ui.graphics.Canvas(cart), androidx.compose.ui.geometry.Size(cartW, cartH)) {
        drawFlatCartridge(c1, c2, gba)
    }
    val img = androidx.compose.ui.graphics.ImageBitmap(px, px)
    androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(density, ld,
        androidx.compose.ui.graphics.Canvas(img), androidx.compose.ui.geometry.Size(side, side)) {
        drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2)))
        if (showTitle) {
            val measurer = androidx.compose.ui.text.TextMeasurer(
                androidx.compose.ui.text.font.createFontFamilyResolver(ctx), density, ld)
            val fs = (side * 0.095f).sp
            val layout = measurer.measure(
                androidx.compose.ui.text.AnnotatedString(clean!!.uppercase()),
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = PixelFont, fontSize = fs, lineHeight = fs * 1.15f, color = Color.White,
                    textAlign = TextAlign.Center,
                    shadow = androidx.compose.ui.graphics.Shadow(Color(0x40000000), androidx.compose.ui.geometry.Offset(2f, 2f), 0f)
                ),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                constraints = androidx.compose.ui.unit.Constraints.fixedWidth((side * 0.84f).toInt())
            )
            drawText(layout, topLeft = androidx.compose.ui.geometry.Offset(side * 0.08f, side * 0.16f))
        }
        val top = if (showTitle) side - side * 0.06f - cartH else (side - cartH) / 2
        drawImage(cart, androidx.compose.ui.geometry.Offset((side - cartW) / 2, top))
    }
    return img.asAndroidBitmap()
}

/**
 * Cartouche Game Boy vue de face, « 3D à plat » : forme du modèle fourni par le propriétaire (encoche en haut à
 * droite, plaque du logo arrondie, rainures sur les côtés, grand renfoncement, rails, flèche) SANS le trou, sans les
 * deux traits de la plaque ni le grand trait horizontal (demandé). Relief : dégradé, biseau clair / foncé, ombre
 * portée, plaque en saillie, étiquette aux couleurs du jeu dans le renfoncement, flèche gravée. Gris foncé pour la GBA.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFlatCartridge(c1: Color, c2: Color, gba: Boolean) {
    val W = size.width / 1.03f
    val H = W * 1.154f
    fun u(x: Float) = x * W
    fun v(y: Float) = y * H
    fun o(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(u(x), v(y))
    val hi = Color.White.copy(alpha = 0.55f)
    val sh = Color(0xFF26263A).copy(alpha = 0.35f)
    val edge = if (gba) Color(0xFF34364A) else Color(0xFF6E6E78)
    fun silhouette(dx: Float = 0f, dy: Float = 0f) = androidx.compose.ui.graphics.Path().apply {
        moveTo(u(0f) + dx, v(0f) + dy); lineTo(u(0.925f) + dx, v(0f) + dy); lineTo(u(0.925f) + dx, v(0.052f) + dy)
        lineTo(u(1f) + dx, v(0.052f) + dy); lineTo(u(1f) + dx, v(1f) + dy); lineTo(u(0f) + dx, v(1f) + dy); close()
    }
    // ombre portée, corps en dégradé, contour
    drawPath(silhouette(W * 0.03f, W * 0.035f), Color.Black.copy(alpha = 0.22f))
    val body = silhouette()
    drawPath(body, androidx.compose.ui.graphics.Brush.verticalGradient(
        if (gba) listOf(Color(0xFF8A8DA0), Color(0xFF585B6E)) else listOf(Color(0xFFD9D9DF), Color(0xFFA9A9B2)), v(0f), v(1f)))
    drawPath(body, edge, style = androidx.compose.ui.graphics.drawscope.Stroke(width = W * 0.012f))
    // biseau : clair en haut et à gauche, foncé en bas et à droite
    val b = W * 0.018f
    drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(u(0f) + b, v(1f) - b); lineTo(u(0f) + b, v(0f) + b); lineTo(u(0.925f) - b / 2, v(0f) + b)
        moveTo(u(0.925f) + b / 2, v(0.052f) + b); lineTo(u(1f) - b, v(0.052f) + b)
    }, hi, style = androidx.compose.ui.graphics.drawscope.Stroke(width = b))
    drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(u(1f) - b, v(0.052f) + b); lineTo(u(1f) - b, v(1f) - b); lineTo(u(0f) + b, v(1f) - b)
    }, sh, style = androidx.compose.ui.graphics.drawscope.Stroke(width = b))
    // rainures en relief sur les côtés
    val gw = W * 0.009f
    // 5 entailles de chaque côté, comme sur une vraie cartouche
    for (k in 0 until 5) {
        val y = 0.090f + k * 0.0335f
        for ((x1, x2) in listOf(0.012f to 0.095f, 0.912f to 0.988f)) {
            drawLine(sh, o(x1, y), o(x2, y), strokeWidth = gw)
            drawLine(hi, androidx.compose.ui.geometry.Offset(u(x1), v(y) + gw), androidx.compose.ui.geometry.Offset(u(x2), v(y) + gw), strokeWidth = gw)
        }
    }
    // plaque du logo en saillie (vide)
    val t = 0.074f; val bb = 0.239f; val m = (t + bb) / 2
    fun plate(dy: Float) = androidx.compose.ui.graphics.Path().apply {
        moveTo(u(0.185f), v(t) + dy); lineTo(u(0.827f), v(t) + dy)
        cubicTo(u(0.90f), v(t) + dy, u(0.916f), v(t + 0.03f) + dy, u(0.916f), v(m) + dy)
        cubicTo(u(0.916f), v(bb - 0.03f) + dy, u(0.90f), v(bb) + dy, u(0.827f), v(bb) + dy)
        lineTo(u(0.185f), v(bb) + dy)
        cubicTo(u(0.11f), v(bb) + dy, u(0.09f), v(bb - 0.03f) + dy, u(0.09f), v(m) + dy)
        cubicTo(u(0.09f), v(t + 0.03f) + dy, u(0.11f), v(t) + dy, u(0.185f), v(t) + dy)
        close()
    }
    drawPath(plate(W * 0.012f), sh)
    drawPath(plate(0f), androidx.compose.ui.graphics.Brush.verticalGradient(
        if (gba) listOf(Color(0xFF9598AB), Color(0xFF686B7E)) else listOf(Color(0xFFE6E6EB), Color(0xFFBDBDC5)), v(t), v(bb)))
    // renfoncement + étiquette aux couleurs du jeu (avec reflet)
    val rx = u(0.109f); val ry = v(0.316f); val rw = 0.759f * W; val rh = 0.563f * H; val r = W * 0.045f
    drawRoundRect(if (gba) Color(0xFF44465A) else Color(0xFF8F8F99), androidx.compose.ui.geometry.Offset(rx, ry),
        androidx.compose.ui.geometry.Size(rw, rh), androidx.compose.ui.geometry.CornerRadius(r))
    drawRoundRect(hi, androidx.compose.ui.geometry.Offset(rx, ry + W * 0.012f), androidx.compose.ui.geometry.Size(rw, rh),
        androidx.compose.ui.geometry.CornerRadius(r), style = androidx.compose.ui.graphics.drawscope.Stroke(width = W * 0.01f))
    val inset = W * 0.03f
    val lo = androidx.compose.ui.geometry.Offset(rx + inset, ry + inset * 1.3f)
    val ls = androidx.compose.ui.geometry.Size(rw - 2 * inset, rh - 2 * inset)
    drawRoundRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c1, c2), androidx.compose.ui.geometry.Offset(rx, ry),
        androidx.compose.ui.geometry.Offset(rx + rw, ry + rh)), lo, ls, androidx.compose.ui.geometry.CornerRadius(r * 0.6f))
    drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), ry, ry + rh * 0.5f),
        lo, ls, androidx.compose.ui.geometry.CornerRadius(r * 0.6f))
    // rails latéraux (creux)
    drawRect(sh, o(0.012f, 0.404f), androidx.compose.ui.geometry.Size(u(0.031f) - u(0.012f), v(0.985f) - v(0.404f)))
    drawRect(sh, o(0.969f, 0.404f), androidx.compose.ui.geometry.Size(u(0.988f) - u(0.969f), v(0.985f) - v(0.404f)))
    // flèche gravée
    fun arrow(dy: Float) = androidx.compose.ui.graphics.Path().apply {
        moveTo(u(0.403f), v(0.896f) + dy); lineTo(u(0.597f), v(0.896f) + dy); lineTo(u(0.5f), v(0.972f) + dy); close()
    }
    drawPath(arrow(W * 0.008f), hi)
    drawPath(arrow(0f), sh)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GbFlashPlayerApp(vm: AppViewModel, onPlay: (File) -> Unit) {
    val s by vm.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.PANEL) }
    // Jeu ouvert dans l'onglet Musique (aussi ouvert depuis la fiche d'un jeu de la bibliothèque)
    var musicOpen by rememberSaveable { mutableStateOf<String?>(null) }
    val theme by vm.theme.collectAsStateWithLifecycle()

    // Fenêtre de progression, au premier plan quel que soit l'onglet ; seulement pendant une opération
    BusyDialog(busy = s.busy, label = s.busyLabel, progress = s.progress, onCancel = vm::cancel)
    s.shareRequest?.let { req -> ShareTargetsDialog(req, onDismiss = vm::dismissShare) }

    // [GB Flash Player] Retour sur l'écran principal : confirmation avant de quitter (suggestion testeur :
    // à la télécommande, un « Retour » de trop faisait sortir de l'appli). « Rester » est sélectionné par défaut.
    var askQuit by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? android.app.Activity
    androidx.activity.compose.BackHandler(enabled = !askQuit) { askQuit = true }
    if (askQuit) {
        val stayFocus = remember { androidx.compose.ui.focus.FocusRequester() }
        AlertDialog(
            onDismissRequest = { askQuit = false },
            title = { Text(tr(R.string.quit_title)) },
            text = { Text(tr(R.string.quit_text)) },
            confirmButton = {
                TextButton(onClick = { askQuit = false; activity?.finish() }, modifier = Modifier.tvFocusPill()) {
                    Text(tr(R.string.quit_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { askQuit = false },
                    modifier = Modifier.focusRequester(stayFocus).tvFocusPill()
                ) { Text(tr(R.string.quit_stay)) }
            }
        )
        LaunchedEffect(Unit) { try { stayFocus.requestFocus() } catch (_: Exception) {} }
    }

    // Barre du bas réduite en paysage (l'écran est bas, on garde la place pour le contenu)
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // TV : grand écran vu de loin -> barre et icônes nettement plus grandes (suggestion testeur)
    val ctxBar = LocalContext.current
    val tv = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctxBar) }
    // Refonte V1 : télé plus fine qu'avant (60 -> 46), téléphone portrait inchangé (icône + texte).
    val barHeight = when { tv -> 46.dp; landscape -> 42.dp; else -> 64.dp }
    val barIcon = when { tv -> 20.dp; landscape -> 22.dp; else -> 24.dp }

    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
    val wallpaperBlur by vm.wallpaperBlur.collectAsStateWithLifecycle()
    AppBackground(wallpaper = wallpaper, blur = wallpaperBlur)
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            // Paysage + Bibliothèque : pas de titre d'appli (la bibliothèque a son propre en-tête)
            if (tab != Tab.PANEL && !landscape) TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(fr.alanpradet.gbflashplayer.R.drawable.logo_appli),
                            contentDescription = null,
                            modifier = Modifier.size(30.dp)
                        )
                        Text("GB Flash Player", fontFamily = PixelFont, fontSize = 15.sp, maxLines = 1)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                expandedHeight = 40.dp
            )
        },
        bottomBar = {
          // (barre du système en dessous, Android 15+ : la barre de l'appli reste au-dessus)
          Column(Modifier.navigationBarsPadding()) {
            // Barre de musique dans tout le Jukebox (liste des jeux, page d'un autre jeu) dès qu'un morceau est chargé ;
            // pas dans la page du jeu en cours, qui a déjà la sienne. Dans les autres onglets : la notification suffit.
            val player by fr.alanpradet.gbflashplayer.music.MusicPlayer.state.collectAsStateWithLifecycle()
            val playingRom = player.rom?.absolutePath
            // (pas sur la liste du Jukebox : le bandeau Reprendre y sert déjà de lecteur)
            if (player.current != null && tab == Tab.MUSIC && musicOpen != null && musicOpen != playingRom) {
                MiniPlayer(player, s.games.firstOrNull { it.rom.absolutePath == playingRom }, landscape, Modifier,
                    onOpen = { musicOpen = playingRom; tab = Tab.MUSIC })
            }
            // [GB Flash Player] Refonte V1 (0.9.4) : barre « verre » flottante à 4 onglets.
            // Téléphone portrait : icône + texte ; télé : plus fine, icône + texte côte à côte ; téléphone paysage : icônes seules.
            val barShape = RoundedCornerShape(barHeight / 4)
            val itemShape = RoundedCornerShape((barHeight - 10.dp) / 4)
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (tv || landscape) 0.dp else 12.dp,
                        end = if (tv || landscape) 0.dp else 12.dp,
                        top = 4.dp,
                        bottom = if (landscape && !tv) 6.dp else 10.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    (if (tv || landscape) Modifier else Modifier.fillMaxWidth())
                        .height(barHeight)
                        .clip(barShape)
                        .background(glassColor())
                        .border(glassBorder(), barShape)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (landscape && !tv) 8.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val musicPlaying = fr.alanpradet.gbflashplayer.music.MusicPlayer.state.collectAsStateWithLifecycle().value.playing
                    Tab.entries.forEach { t ->
                        val selected = tab == t
                        val dot = t == Tab.MUSIC && musicPlaying && tab != Tab.MUSIC
                        // Jukebox (maquette Musique V2) : onglet Musique en menthe
                        val accent = if (t == Tab.MUSIC) Mint else MaterialTheme.colorScheme.primary
                        val bg = if (selected) accent.copy(alpha = 0.2f) else Color.Transparent
                        val fg = if (selected) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant
                        val weightOrNot = when {
                            tv -> Modifier.fillMaxHeight()
                            landscape -> Modifier.width(64.dp).fillMaxHeight()
                            else -> Modifier.weight(1f).fillMaxHeight()
                        }
                        val item = weightOrNot
                            .tvFocusGlow(9.dp)
                            .clip(itemShape)
                            .background(bg)
                            .clickable { tab = t }
                        val labelWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        when {
                            tv -> Row(
                                item.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TabIcon(t, fg, barIcon, dot)
                                Text(t.label, color = fg, fontSize = 13.sp, fontWeight = labelWeight, maxLines = 1)
                            }
                            landscape -> Box(item, contentAlignment = Alignment.Center) { TabIcon(t, fg, barIcon, dot) }
                            else -> Column(
                                item,
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                            ) {
                                TabIcon(t, fg, barIcon, dot)
                                Text(t.label, color = fg, fontSize = 10.sp, fontWeight = labelWeight, maxLines = 1)
                            }
                        }
                    }
                }
            }
          }
        }
    ) { pad ->
        // Jukebox : la page descend sous la barre du bas (voile jusqu'en bas, pochettes qui passent sous la barre)
        val ldir = androidx.compose.ui.platform.LocalLayoutDirection.current
        val padNow = if (tab == Tab.MUSIC) PaddingValues(start = pad.calculateStartPadding(ldir), top = pad.calculateTopPadding(),
            end = pad.calculateEndPadding(ldir)) else pad
        val bottomPx = with(androidx.compose.ui.platform.LocalDensity.current) { pad.calculateBottomPadding().toPx() }
        // Télé : lecteur en haut à droite dans Accueil, Bibliothèque et Paramètres (le Jukebox a déjà le sien)
        val playerNow = fr.alanpradet.gbflashplayer.music.MusicPlayer.state.collectAsStateWithLifecycle()
        val hasTrack by remember { derivedStateOf { playerNow.value.current != null } }
        val tvPlayer: @Composable (Modifier) -> Unit = { m ->
            TvNowPlaying(s.games, m) { rom -> musicOpen = rom; tab = Tab.MUSIC }
        }
        Box(Modifier.padding(padNow).fillMaxSize()) {
            CompositionLocalProvider(LocalTvPlayer provides (if (tv && hasTrack) tvPlayer else null)) { when (tab) {
                Tab.PANEL -> PanelScreen(vm, s)
                Tab.LIBRARY -> LibraryScreen(vm, s.games, onPlay, onOpenMusic = { musicOpen = it.rom.absolutePath; tab = Tab.MUSIC })
                Tab.MUSIC -> CompositionLocalProvider(LocalJukeboxBottom provides bottomPx) {
                    MusicScreen(s.games, musicOpen) { musicOpen = it }
                }
                Tab.SETTINGS -> SettingsScreen(vm, theme)
            } }
        }
    }
    }
}


/** Hauteur (px) de la barre du bas : le Jukebox s'étend dessous (voile et pochettes jusqu'en bas de l'écran). */
private val LocalJukeboxBottom = compositionLocalOf { 0f }

/** Télé : lecteur « en cours » à placer en haut à droite de l'écran ; null = rien à afficher (téléphone, ou aucun morceau chargé). */
private val LocalTvPlayer = compositionLocalOf<(@Composable (Modifier) -> Unit)?> { null }

/** Icône d'un onglet de la barre du bas (Game Boy et cartouche gardent leurs couleurs). */
@Composable
private fun TabIcon(t: Tab, fg: Color, size: androidx.compose.ui.unit.Dp, musicPlaying: Boolean = false) {
    val m = Modifier.size(size)
    when (t) {
        Tab.PANEL -> Icon(TabHomeIcon, contentDescription = t.label, tint = fg, modifier = m)
        Tab.LIBRARY -> Icon(TabLibraryIcon, contentDescription = t.label, tint = fg, modifier = m)
        Tab.MUSIC -> Box {
            Icon(TabMusicIcon, contentDescription = t.label, tint = fg, modifier = m)
            // Musique en cours alors qu'on est sur un autre onglet : petit point menthe qui respire doucement
            // (discret ; indique où retrouver les commandes, surtout à la télé où la notification est peu visible)
            if (musicPlaying) {
                val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "musique").animateFloat(
                    initialValue = 0.35f, targetValue = 1f, label = "point",
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        androidx.compose.animation.core.tween(1200), androidx.compose.animation.core.RepeatMode.Reverse)
                )
                Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(6.dp)
                    .alpha(pulse).clip(CircleShape).background(Mint))
            }
        }
        Tab.SETTINGS -> Icon(TabSettingsIcon, contentDescription = t.label, tint = fg, modifier = m)
    }
}

// ============================================================ Affichage « Bande » (style Switch) et fiche du jeu
// Maquettes validées « TV_Bibliotheque_Bande » et « TV_Bibliotheque_Fiche ».
private val IconStar by lazy { strokeIcon("Star", "M12 3l2.8 5.7 6.2 0.9-4.5 4.4 1.1 6.2L12 17.3 6.4 20.2l1.1-6.2L3 9.6l6.2-0.9z") }
private val IconStarFull by lazy {
    ImageVector.Builder(name = "StarFull", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(pathData = androidx.compose.ui.graphics.vector.addPathNodes("M12 3l2.8 5.7 6.2 0.9-4.5 4.4 1.1 6.2L12 17.3 6.4 20.2l1.1-6.2L3 9.6l6.2-0.9z"),
            fill = SolidColor(Color.Black)).build()
}
private val IconTrash by lazy { strokeIcon("Trash", "M4 7h16", "M10 11v6", "M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3") }
private val IconBand by lazy { strokeIcon("Band", "M3 15h4v5H3z", "M9 12h6v8H9z", "M17 15h4v5h-4z", "M4 5h16") }

/** Libellé de la console d'après l'extension. */
/** Nom du type de cartouche (mapper) : seuls les mots français « ROM seule », « PILE », « Inconnu » sont traduits. */
private fun mapperLabel(name: String): String = name
    .replace("ROM seule", tr(R.string.mapper_rom_only))
    .replace("PILE", tr(R.string.mapper_battery))
    .replace("Inconnu", tr(R.string.mapper_unknown))

private fun consoleLabel(ext: String) = when (ext.lowercase()) { "gba" -> "Game Boy Advance"; "gbc" -> "Game Boy Color"; else -> "Game Boy" }

/** Tailles lisibles (Ko / Mo en français, KB / MB en anglais). */
private fun sizeLabel(bytes: Long): String {
    val mo = bytes / (1024.0 * 1024.0)
    return when {
        mo < 0.1 -> tr(R.string.size_kb, bytes / 1024)
        kotlin.math.abs(mo - mo.toInt()) < 0.05 -> tr(R.string.size_mb, mo.toInt())
        else -> tr(R.string.size_mb_dec, mo)
    }
}

/** Libellé d'un filtre de liste (la clé interne reste en français, seul l'affichage est traduit). */
private fun filterLabel(key: String): String = when (key) {
    "Tous" -> tr(R.string.filter_all)
    "Favoris" -> tr(R.string.filter_favorites)
    else -> key
}

/**
 * Bande de jaquettes qui défile de gauche à droite en bas de l'écran ; le jeu sélectionné est plus grand (132 au lieu
 * de 112), et ses infos s'affichent en grand au-dessus. Télécommande : les flèches sélectionnent, OK ouvre.
 * Tactile : un premier appui sélectionne, un second ouvre.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun GameBand(
    games: List<GameEntry>,
    header: @Composable () -> Unit,
    info: @Composable (GameEntry) -> String,
    bottomSpace: androidx.compose.ui.unit.Dp = 0.dp,
    focusName: String? = null,
    onFocused: () -> Unit = {},
    onLongPress: ((GameEntry) -> Unit)? = null,
    onOpen: (GameEntry) -> Unit,
) {
    var sel by rememberSaveable { mutableStateOf(0) }
    if (sel >= games.size) sel = 0
    // Retour (fiche, bande-son) : la sélection revient sur le jeu qu'on vient de quitter
    val target = if (focusName == null) -1 else games.indexOfFirst { it.name == focusName }
    val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
    val itemFocus = remember { FocusRequester() }
    LaunchedEffect(focusName) {
        if (target >= 0) {
            sel = target
            rowState.scrollToItem(target)
            kotlinx.coroutines.delay(80)
            try { itemFocus.requestFocus() } catch (_: Exception) {}
            onFocused()
        }
    }
    val current = games.getOrNull(sel)
    // Téléphone en paysage (écran bas) : titre sur une ligne et jaquettes plus petites, sinon le titre est coupé
    val ctxB = LocalContext.current
    val shortScreen = remember { !fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctxB) } &&
        androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val bigSize = if (shortScreen) 104.dp else 132.dp
    val smallSize = if (shortScreen) 88.dp else 112.dp
    Column(Modifier.fillMaxSize().padding(top = if (shortScreen) 12.dp else 22.dp, bottom = bottomSpace)) {
        Box(Modifier.padding(horizontal = 32.dp)) { header() }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp).padding(bottom = if (shortScreen) 8.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)
        ) {
            if (current != null) {
                Text(consoleLabel(current.rom.extension), fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                Text(rememberGameTitle(current), fontSize = if (shortScreen) 22.sp else 34.sp,
                    lineHeight = if (shortScreen) 25.sp else 37.sp, fontWeight = FontWeight.Bold,
                    maxLines = if (shortScreen) 1 else 2, overflow = TextOverflow.Ellipsis)
                Text(info(current), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        // Tactile (téléphone) : la jaquette sélectionnée suit le défilement (la première affichée, alignée à gauche)
        val ctxBand = LocalContext.current
        val tvBand = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctxBand) }
        // (le 1er élément « visible » de la liste peut être caché sous la marge de gauche : on prend le premier dont le
        // milieu n'a pas encore dépassé le début de la bande, sinon l'agrandissement arrivait trop tard vers la droite)
        if (!tvBand) LaunchedEffect(rowState) {
            androidx.compose.runtime.snapshotFlow {
                rowState.layoutInfo.visibleItemsInfo.firstOrNull { it.offset + it.size / 2 > 0 }?.index
            }.collect { if (it != null) sel = it }
        }
        val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
        androidx.compose.foundation.lazy.LazyRow(
            state = rowState,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Bottom,
            // fin de liste : assez de marge pour que le dernier jeu puisse venir en première place
            contentPadding = PaddingValues(start = 32.dp + 16.dp, end = if (tvBand) 32.dp + 16.dp else (screenW - bigSize).coerceAtLeast(48.dp),
                top = 16.dp, bottom = 6.dp + 16.dp),
            flingBehavior = if (tvBand) androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior()
                else androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(rowState),
            modifier = Modifier.fillMaxWidth().haloRoom()
        ) {
            items(games.size, key = { games[it].name }) { i ->
                val g = games[i]
                val selected = i == sel
                val size by androidx.compose.animation.core.animateDpAsState(if (selected) bigSize else smallSize, label = "bande")
                val shape = RoundedCornerShape(7.dp)
                Box(
                    Modifier.size(size)
                        .then(if (i == target) Modifier.focusRequester(itemFocus) else Modifier)
                        .onFocusChanged { if (it.isFocused) sel = i }
                        .tvFocusGlow(shape).clip(shape)
                        .then(if (onLongPress != null) Modifier.tvOkLongPress({ if (sel == i || !tvBand) onOpen(g) else sel = i }, { onLongPress(g) }) else Modifier)
                        .combinedClickable(
                            onClick = { if (sel == i || !tvBand) onOpen(g) else sel = i },
                            onLongClick = onLongPress?.let { f -> { f(g) } }
                        )
                ) { GameCoverBox(g, rememberGameTitle(g), Modifier.fillMaxSize()) }
            }
        }
    }
}

/** Fiche d'un jeu (ouverte depuis la bande) : grande jaquette, infos, Jouer et nos options. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GameSheet(
    entry: GameEntry,
    favorite: Boolean,
    onPlay: () -> Unit,
    onSaves: () -> Unit,
    onMusic: (() -> Unit)?,
    onExportRom: () -> Unit,
    onShareRom: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    androidx.activity.compose.BackHandler(onBack = onBack)
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val title = rememberGameTitle(entry)
    val isGba = entry.rom.extension.equals("gba", true)
    val sha1 = remember(entry.rom.absolutePath) { BoxArt.headerSha1(entry.rom).orEmpty() }
    val db = remember(sha1) { if (sha1.isBlank()) null else BoxArt.lookupBySha1(ctx, sha1, isGba) }
    val region = db?.region?.takeIf { it.isNotBlank() } ?: (if (sha1.isNotBlank()) CustomMeta.get(ctx, sha1)?.region?.takeIf { it.isNotBlank() } else null)
    val romLabel = sizeLabel(entry.rom.length())
    val saveLabel = if (entry.save.exists()) tr(R.string.save_kb, maxOf(1, ((entry.save.length() + 1023) / 1024).toInt())) else tr(R.string.no_save)
    val tracks by produceState<Int?>(null, entry.rom.absolutePath) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
            ML.load(ctx, ML.keyCached(entry.rom))?.takeIf { it.found }?.tracks?.size
        }
    }
    val added = remember(entry.rom.absolutePath) {
        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.FRANCE).format(java.util.Date(entry.rom.lastModified()))
    }
    var romDialog by remember { mutableStateOf(false) }
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(entry.rom.absolutePath) { try { playFocus.requestFocus() } catch (_: Exception) {} }

    val chip: @Composable (String) -> Unit = { t ->
        Text(t, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                .padding(horizontal = 9.dp, vertical = 4.dp))
    }
    // Boutons à icône, de même largeur dans une rangée (rien ne passe à la ligne, même en portrait)
    val sheetButton: @Composable (ImageVector, String, Boolean, Modifier, () -> Unit) -> Unit = { icon, label, primary, m, onClick ->
        val shape = RoundedCornerShape(7.dp)
        val fg = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        Row(
            m.height(46.dp).tvFocusGlow(shape).clip(shape)
                .background(if (primary) MaterialTheme.colorScheme.primary else glassColor())
                .then(if (primary) Modifier else Modifier.border(glassBorder(), shape))
                .clickable(onClick = onClick).padding(horizontal = if (landscape) 16.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (landscape) 8.dp else 6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(label, fontSize = if (landscape) 15.sp else 13.sp, fontWeight = FontWeight.Bold, color = fg,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val details: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(consoleLabel(entry.rom.extension), fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            Text(title, fontSize = if (landscape) 34.sp else 26.sp, lineHeight = if (landscape) 37.sp else 30.sp,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // pas d'« Officielle » ici : c'est une copie, pas une lecture de cartouche (seul l'accueil le dit)
                chip("ROM $romLabel"); chip(saveLabel); if (region != null) chip(region)
            }
            Text(
                tr(R.string.sheet_file_added, entry.rom.name, added) + (tracks?.let { tr(R.string.sheet_soundtrack_tracks, it) } ?: ""),
                fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
            )
            val gap = if (landscape) 12.dp else 8.dp
            // Télé / paysage : largeur naturelle (maquette) ; portrait : 3 boutons de même largeur par rangée
            Row((if (landscape) Modifier else Modifier.fillMaxWidth()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val w = if (landscape) Modifier else Modifier.weight(1f)
                sheetButton(Icons.Filled.PlayArrow, tr(R.string.common_play), true, w.focusRequester(playFocus), onPlay)
                sheetButton(IconBackupSave, if (landscape) tr(R.string.saves_title) else tr(R.string.saves_short), false, w, onSaves)
                if (onMusic != null) sheetButton(TabMusicIcon, tr(R.string.tab_music), false, w, onMusic)
            }
            Row(if (landscape) Modifier else Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val w = if (landscape) Modifier else Modifier.weight(1f)
                sheetButton(IconFlashRom, "ROM", false, w) { romDialog = true }
                sheetButton(if (favorite) IconStarFull else IconStar, tr(R.string.favorite), false, w, onToggleFavorite)
                sheetButton(IconTrash, tr(R.string.common_delete), false, w, onDelete)
            }
        }
    }
    val coverShape = RoundedCornerShape(11.dp)
    if (landscape) {
        Row(
            Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 26.dp, bottom = 12.dp).verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Box(Modifier.size(300.dp).clip(coverShape)) { GameCoverBox(entry, title, Modifier.fillMaxSize()) }
            Box(Modifier.weight(1f)) { details() }
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(Modifier.fillMaxWidth(0.7f).aspectRatio(1f).align(Alignment.CenterHorizontally).clip(coverShape)) {
                GameCoverBox(entry, title, Modifier.fillMaxSize())
            }
            details()
        }
    }
    if (romDialog) {
        AlertDialog(
            onDismissRequest = { romDialog = false },
            title = { Text("ROM", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { romDialog = false; onExportRom() }, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)) { Text(tr(R.string.rom_export)) }
                    OutlinedButton(onClick = { romDialog = false; onShareRom() }, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)) { Text(tr(R.string.rom_share)) }
                }
            },
            confirmButton = { TextButton(onClick = { romDialog = false }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_close)) } }
        )
    }
}

// ============================================================ Musique
// Maquettes validées « Musique » (téléphone 390 × 844) et « TV_Musique » (960 × 540), À LA LETTRE.
// Décidé avec le propriétaire (hors maquette) : l'onglet s'ouvre sur la grille des jeux (on touche un jeu pour
// ouvrir sa bande-son, avec un retour) ; pistes « Piste 01 »… renommables (appui long) ; durée affichée pour les
// jingles, ↻ pour les musiques qui bouclent ; playlists (puces / « Mes playlists ») : version suivante.
private val IconShuffle by lazy { strokeIcon("Shuffle", "M16 3h5v5", "M4 20L21 3", "M21 16v5h-5", "M15 15l6 6", "M4 4l5 5") }
private val IconPrev by lazy { strokeIcon("Prev", "M19 5L9 12l10 7z", "M5 5v14") }
private val IconNext by lazy { strokeIcon("Next", "M5 5l10 7-10 7z", "M19 5v14") }
private val IconPause by lazy { strokeIcon("Pause", "M8 5v14", "M16 5v14") }
private val IconPlayLine by lazy { strokeIcon("PlayLine", "M7 4l13 8-13 8z") }
private val IconRepeat by lazy {
    strokeIcon("Repeat", "M17 2l4 4-4 4", "M3 11V9a3 3 0 0 1 3-3h15", "M7 22l-4-4 4-4", "M21 13v2a3 3 0 0 1-3 3H3")
}
private val IconVolume by lazy { strokeIcon("Volume", "M4 9v6h4l5 4V5L8 9z", "M16 9a4 4 0 0 1 0 6") }
// Sortie audio (enceinte / casque / Cast) : écran avec ondes, comme l'icône de la notification
private val IconOutput by lazy { strokeIcon("Output", "M3 9V6a1 1 0 0 1 1-1h16a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1h-6", "M3 13a6 6 0 0 1 6 6", "M3 17a2 2 0 0 1 2 2") }
private val IconBack by lazy { strokeIcon("Back", "M15 5l-7 7 7 7") }
private val IconDiag by lazy { strokeIcon("Diag", "M3 12h4l3-7 4 14 3-7h4") }

/** Titre affiché d'un jeu (nom perso, base, ou fichier). */
@Composable
private fun rememberGameTitle(entry: GameEntry): String {
    val ctx = LocalContext.current
    return remember(entry.rom.absolutePath) {
        val sha1 = BoxArt.headerSha1(entry.rom).orEmpty()
        (if (sha1.isNotBlank()) CustomMeta.get(ctx, sha1)?.name?.takeIf { it.isNotBlank() } else null)
            ?: BoxArt.displayName(ctx, entry.rom, entry.name)
    }
}

/** Jaquette d'un jeu (ou jaquette dessinée), qui remplit la boîte. */
@Composable
private fun GameCoverBox(entry: GameEntry?, title: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val path = entry?.rom?.absolutePath.orEmpty()
    val sha1 = remember(path) { entry?.let { BoxArt.headerSha1(it.rom) }.orEmpty() }
    var cover by remember(path) {
        mutableStateOf(entry?.let { CustomMeta.imageFile(ctx, sha1) ?: BoxArt.cachedPath(ctx, it.rom) })
    }
    LaunchedEffect(path) { if (cover == null && entry != null) cover = BoxArt.getOrFetch(ctx, entry.rom) }
    Box(modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
        val f = cover
        if (f != null) AsyncImage(
            model = ImageRequest.Builder(ctx).data(f).crossfade(true).build(),
            contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
        ) else NoCoverArt(title, Modifier.fillMaxSize(), gba = entry?.rom?.extension.equals("gba", true))
    }
}

private fun fmtTime(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

@Composable
private fun MusicScreen(games: List<GameEntry>, openPath: String?, onOpenChange: (String?) -> Unit) {
    val ctx = LocalContext.current
    val musicGames = remember(games) { games.filter { fr.alanpradet.gbflashplayer.music.MusicLibrary.supported(it) } }
    val open = musicGames.firstOrNull { it.rom.absolutePath == openPath }
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // 3 affichages des jeux, comme la bibliothèque : 0 = grille, 1 = liste, 2 = bande (mémorisé)
    val prefs = remember { ctx.getSharedPreferences("library_view", Context.MODE_PRIVATE) }
    var mode by remember { mutableStateOf(prefs.getInt("music_mode", 0)) }
    fun toggleMode() { mode = (mode + 1) % 3; prefs.edit().putInt("music_mode", mode).apply() }
    // Jeu qu'on vient de quitter : au retour, la sélection revient dessus
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    val close = { lastOpened = openPath; onOpenChange(null) }
    androidx.activity.compose.BackHandler(enabled = open != null) { close() }
    // La musique continue quand on change d'onglet ou qu'on quitte l'appli (lecture en arrière-plan, notification) ;
    // seul le lancement d'un jeu la coupe (MainActivity.startEmulator).
    val content: @Composable () -> Unit = {
        val bottom = with(androidx.compose.ui.platform.LocalDensity.current) { LocalJukeboxBottom.current.toDp() }
        if (open != null) Box(Modifier.padding(bottom = bottom)) { MusicAlbum(open, landscape, onBack = close) }
        else MusicGamesPicker(musicGames, games.size - musicGames.size, landscape, mode, ::toggleMode,
            focusPath = lastOpened, onFocused = { lastOpened = null }, bottomInset = bottom) { onOpenChange(it.rom.absolutePath) }
    }
    if (landscape) {
        // Télé (960 × 540) : même rapport que la maquette ; réduit à l'échelle sur un écran moins haut
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val d = androidx.compose.ui.platform.LocalDensity.current
            // hauteur utile = sans la barre du bas (la page passe dessous, mais l'échelle reste celle d'avant)
            val k = ((maxHeight.value - LocalJukeboxBottom.current / d.density) / 480f).coerceIn(0.72f, 1f)
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density * k, d.fontScale)
            ) { content() }
        }
    } else content()
}

/** Infos d'un jeu pour la musique : nombre de pistes (lu sur l'appareil ; la ROM n'est lue qu'une fois). */
@Composable
private fun rememberMusicInfo(g: GameEntry, short: Boolean = false): String {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
    val key by produceState<String?>(null, g.rom.absolutePath) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.keyCached(g.rom) }
    }
    val scans by ML.scans.collectAsStateWithLifecycle()
    val changes by ML.changes.collectAsStateWithLifecycle()
    val scanning = key != null && scans.containsKey(key)
    val info by produceState<fr.alanpradet.gbflashplayer.music.GameMusic?>(null, key, scanning, changes) {
        val k = key ?: return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.load(ctx, k) }
    }
    val m = info
    return when {
        scanning -> if (short) "…" else tr(R.string.music_searching)
        m == null -> if (short) "" else tr(R.string.music_to_discover)
        !m.found -> if (short) "—" else tr(R.string.music_none_found)
        else -> if (short) "${m.tracks.size} ♪" else tr(R.string.music_tracks_count, m.tracks.size)
    }
}

/**
 * [GB Flash Player] Champ de recherche : la sélection (télécommande) NE fait PAS apparaître le clavier ; il faut
 * appuyer sur OK (ou toucher le champ) pour écrire. Valeurs de la maquette (téléphone 44 / paysage 38).
 */
@Composable
private fun SearchBox(query: String, onQuery: (String) -> Unit, landscape: Boolean, modifier: Modifier = Modifier,
                      placeholder: String? = null, autoEdit: Boolean = false, height: androidx.compose.ui.unit.Dp? = null,
                      radius: androidx.compose.ui.unit.Dp? = null, textColor: Color? = null) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var editing by remember { mutableStateOf(autoEdit) }
    val fieldFocus = remember { FocusRequester() }
    val boxFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(radius ?: if (landscape) 6.dp else 7.dp)
    LaunchedEffect(editing) {
        if (editing) { try { fieldFocus.requestFocus() } catch (_: Exception) {}; keyboard?.show() }
    }
    Row(
        modifier.height(height ?: if (landscape) 38.dp else 44.dp).focusRequester(boxFocus).tvFocusGlow(shape).clip(shape)
            .background(glassColor()).border(glassBorder(), shape)
            .clickable { editing = true }
            .padding(horizontal = if (landscape) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (landscape) 8.dp else 10.dp)
    ) {
        val fs = if (landscape) 13.sp else 14.sp
        Icon(IconSearch, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (landscape) 16.dp else 18.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(if (editing) "" else placeholder ?: tr(R.string.search_game), fontSize = fs,
                color = textColor ?: MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                readOnly = !editing,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = {
                    keyboard?.hide(); editing = false; try { boxFocus.requestFocus() } catch (_: Exception) {}
                }),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = fs, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus)
                    .focusProperties { canFocus = editing }
                    .onFocusChanged { if (!it.isFocused && editing) { editing = false; keyboard?.hide() } }
            )
        }
        if (query.isNotEmpty()) Text(
            "✕", color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clip(CircleShape).clickable { onQuery("") }.padding(4.dp)
        )
    }
}

/** Choix du jeu dans l'onglet Musique : grille, liste ou bande (style Switch), avec recherche et filtres. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MusicGamesPicker(
    games: List<GameEntry>, gbaCount: Int, landscape: Boolean, mode: Int, onToggle: () -> Unit,
    focusPath: String?, onFocused: () -> Unit, bottomInset: androidx.compose.ui.unit.Dp = 0.dp, onOpen: (GameEntry) -> Unit,
) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("library_view", Context.MODE_PRIVATE) }
    val favorites = remember { prefs.getStringSet("favoris", emptySet())!!.toSet() }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Tous") }
    val names by produceState(initialValue = emptyMap<String, String>(), games) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            games.associate { it.name to BoxArt.displayName(ctx, it.rom, it.name) }
        }
    }
    val shown = remember(games, names, query, filter) {
        games.filter { g ->
            val ext = g.rom.extension.lowercase()
            val okF = when (filter) { "GB" -> ext == "gb"; "GBC" -> ext == "gbc"; "GBA" -> ext == "gba"; "Favoris" -> g.name in favorites; else -> true }
            okF && (query.isBlank() || (names[g.name] ?: g.name).contains(query, true) || g.name.contains(query, true))
        }
    }
    // (Réinitialiser la bande-son / choix du moteur : dans le Diagnostic de la page du jeu, plus par appui long)
    // Le bouton d'affichage garde la sélection quand on change d'affichage
    val viewFocus = remember { FocusRequester() }
    var refocus by remember { mutableStateOf(false) }
    val toggle = { refocus = true; onToggle() }
    LaunchedEffect(mode) { if (refocus) { refocus = false; kotlinx.coroutines.delay(60); try { viewFocus.requestFocus() } catch (_: Exception) {} } }

    if (mode == 2 && games.isNotEmpty()) {
        Box(Modifier.padding(bottom = bottomInset)) {
        GameBand(
            games = shown.ifEmpty { games },
            header = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(tr(R.string.jukebox_title), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(tr(R.string.games_count, games.size), fontFamily = PixelFont, fontSize = 10.sp, color = Mint)
                    Spacer(Modifier.weight(1f))
                    val shape = RoundedCornerShape(6.dp)
                    Box(
                        Modifier.size(if (landscape) 38.dp else 40.dp).focusRequester(viewFocus).tvFocusGlow(shape).clip(shape)
                            .background(glassColor()).border(glassBorder(), shape).clickable(onClick = toggle),
                        contentAlignment = Alignment.Center
                    ) { Icon(IconGrid, contentDescription = tr(R.string.view_grid), tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(if (landscape) 18.dp else 20.dp)) }
                }
            },
            info = { g -> rememberMusicInfo(g) },
            focusName = games.firstOrNull { it.rom.absolutePath == focusPath }?.name,
            onFocused = onFocused,
            onOpen = onOpen
        )
        }
        return
    }
    // --- Jukebox (maquette validée « Musique V2 » : téléphone 390 × 844 / télé 960 × 540)
    val MP = fr.alanpradet.gbflashplayer.music.MusicPlayer
    val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
    LaunchedEffect(Unit) { MP.loadResume(ctx) }
    val resume by MP.resume.collectAsStateWithLifecycle()
    val player by MP.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val tvDevice = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctx) }
    // Téléphone en paysage : écran bas → en-tête compact (titre et Reprendre sur une ligne fine), seules les pochettes défilent
    val scrollHeader = false
    val compactHead = landscape && !tvDevice
    val totals = rememberJukeboxTotals(games)
    var searching by rememberSaveable { mutableStateOf(false) }
    // Bandeau « Reprendre » : le morceau en cours s'il y en a un, sinon le dernier écouté
    val live = player.current
    val cardGame = (if (live != null) player.rom?.absolutePath else resume?.romPath)
        ?.let { p -> games.firstOrNull { it.rom.absolutePath == p } }
    val cardPlay: () -> Unit = {
        val r = resume
        if (live != null) MP.toggle()
        else if (r != null && cardGame != null) scope.launch {
            // lecture directe depuis le Jukebox, sans ouvrir la page du jeu, à la position gardée
            val mm = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                ML.keyCached(cardGame.rom)?.let { k -> ML.load(ctx, k)?.let { k to it } }
            }
            if (mm != null && mm.second.found) {
                val tr0 = mm.second.tracks
                val i = tr0.indexOfFirst { it.value == r.value && it.params == r.params }.takeIf { it >= 0 }
                    ?: tr0.indexOfFirst { it.number == r.number }.takeIf { it >= 0 }
                if (i != null) MP.play(ctx, mm.first, r.gameTitle, cardGame.rom, mm.second, tr0, i, startSec = r.positionSec)
                else { MP.pendingResume = r; onOpen(cardGame) }
            } else { MP.pendingResume = r; onOpen(cardGame) }
        }
    }
    val cardOpen: () -> Unit = {
        if (cardGame != null) { if (live == null) MP.pendingResume = resume; onOpen(cardGame) }
    }
    val viewBtn: @Composable () -> Unit = {
        val shape = RoundedCornerShape(6.dp)
        Box(
            Modifier.size(if (landscape) 34.dp else 44.dp).focusRequester(viewFocus).tvFocusGlow(shape).clip(shape)
                .background(glassColor()).border(glassBorder(), shape).clickable(onClick = toggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (mode == 0) IconList else IconBand, contentDescription = if (mode == 0) tr(R.string.view_list) else tr(R.string.view_shelf),
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        }
    }
    // Sortie audio (enceinte, casque Bluetooth, Cast) : même fenêtre que le bouton de la notification
    val outputBtn: @Composable () -> Unit = {
        if (remember { fr.alanpradet.gbflashplayer.music.AudioOutput.available(ctx) }) {
            val shape = RoundedCornerShape(6.dp)
            Box(
                Modifier.size(if (landscape) 34.dp else 44.dp).tvFocusGlow(shape).clip(shape)
                    .background(glassColor()).border(glassBorder(), shape)
                    .clickable { fr.alanpradet.gbflashplayer.music.AudioOutput.show(ctx) },
                contentAlignment = Alignment.Center
            ) {
                Icon(IconOutput, contentDescription = tr(R.string.player_output),
                    tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            }
        }
    }
    val filters: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Tous", "GB", "GBC", "GBA", "Favoris").forEach { f -> MintPill(filterLabel(f), filter == f) { filter = f } }
        }
    }
    val heading: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(IconEqualizer, contentDescription = null, tint = Mint, modifier = Modifier.size(18.dp))
                Text(tr(R.string.tab_music), fontFamily = PixelFont, fontSize = 11.sp, color = Mint, maxLines = 1)
            }
            Text(tr(R.string.jukebox_title), fontSize = 26.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(trn(R.plurals.jukebox_count, totals.first, totals.first, totals.second), fontSize = 12.sp, color = MintMuted, maxLines = 1)
        }
    }
    val resumeCard: @Composable (Modifier) -> Unit = { mod ->
        val r = resume
        val g = cardGame
        if (g != null && live != null) JukeboxResume(g, player.gameTitle, live.number, live.name, player.positionSec,
            player.durationSec, player.playing, landscape && !compactHead, mod, cardOpen, cardPlay, compactHead)
        else if (g != null && r != null) JukeboxResume(g, r.gameTitle, r.number, r.name, r.positionSec, r.durationSec,
            false, landscape && !compactHead, mod, cardOpen, cardPlay, compactHead)
    }
    // En-tête complet (maquette) : titre, « Reprendre », filtres, recherche, affichage
    val header: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(if (compactHead) 10.dp else if (landscape) 18.dp else 14.dp)) {
            if (compactHead) {
                // téléphone en paysage : une ligne fine (égaliseur + Jukebox + nombres | Reprendre), puis filtres
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(IconEqualizer, contentDescription = null, tint = Mint, modifier = Modifier.size(18.dp))
                    Column {
                        Text(tr(R.string.jukebox_title), fontSize = 20.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(trn(R.plurals.jukebox_count, totals.first, totals.first, totals.second), fontSize = 11.sp, lineHeight = 13.sp,
                            color = MintMuted, maxLines = 1)
                    }
                    Spacer(Modifier.weight(1f))
                    resumeCard(Modifier.widthIn(max = 380.dp))
                }
                Row(Modifier.haloRoom().fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    filters()
                    Spacer(Modifier.weight(1f))
                    JukeboxSearchPill(query, { query = it })
                    outputBtn()
                    viewBtn()
                }
            } else if (landscape) {
                // télé : titre en haut, à la hauteur du bandeau Reprendre (en-tête condensé : 2 rangées entières de pochettes)
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    heading()
                    Spacer(Modifier.weight(1f))
                    resumeCard(Modifier.widthIn(max = 420.dp))
                }
                Row(Modifier.haloRoom().fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    filters()
                    Spacer(Modifier.weight(1f))
                    JukeboxSearchPill(query, { query = it })
                    outputBtn()
                    viewBtn()
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { heading() }
                    val shape = RoundedCornerShape(6.dp)
                    Box(
                        Modifier.size(44.dp).tvFocusGlow(shape).clip(shape).background(glassColor()).border(glassBorder(), shape)
                            .clickable { searching = !searching || query.isNotEmpty(); if (!searching) query = "" },
                        contentAlignment = Alignment.Center
                    ) { Icon(IconSearch, contentDescription = tr(R.string.jukebox_search), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp)) }
                    outputBtn()
                    viewBtn()
                }
                // la loupe ouvre le champ de recherche (fermé, l'en-tête est celui de la maquette)
                if (searching || query.isNotEmpty()) SearchBox(query, { query = it }, false, Modifier.fillMaxWidth(),
                    placeholder = tr(R.string.jukebox_search), autoEdit = query.isEmpty())
                resumeCard(Modifier.fillMaxWidth())
                Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp)) { filters() }
            }
            if (games.isEmpty()) Text(tr(R.string.music_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else if (shown.isEmpty()) Text(tr(R.string.search_no_match), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    // Retour depuis la bande-son : la sélection revient sur le jeu qu'on vient de quitter
    val headIdx = if (scrollHeader) 1 else 0
    val target = shown.indexOfFirst { it.rom.absolutePath == focusPath }
    val itemFocus = remember { FocusRequester() }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(focusPath, mode) {
        if (target >= 0) {
            if (mode == 1) listState.scrollToItem(target + headIdx) else gridState.scrollToItem(target + headIdx)
            kotlinx.coroutines.delay(80)
            try { itemFocus.requestFocus() } catch (_: Exception) {}
            onFocused()
        }
    }
    Box(Modifier.fillMaxSize().jukeboxGlow()) {
    Column(
        Modifier.fillMaxSize().padding(
            start = if (landscape) 32.dp else 16.dp, end = if (landscape) 32.dp else 16.dp,
            top = if (compactHead) 10.dp else if (landscape) 14.dp else 20.dp
        ),
        // espace égal au-dessus et au-dessous des filtres (télé 18, téléphone paysage 10) : gridTop complète
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // haut de la grille : télé 18 (place pour le contour et la lueur), téléphone paysage 10, portrait 14
        val gridTop = if (compactHead) 10.dp else if (landscape) 18.dp else 14.dp
        if (!scrollHeader) header()
        if (shown.isEmpty()) { if (scrollHeader) header(); return@Column }
        if (mode == 1) {
            // Liste qui défile vers le bas (même ligne que la liste de la bibliothèque)
            androidx.compose.foundation.lazy.LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = gridTop, bottom = 12.dp),
                modifier = Modifier.padding(bottom = bottomInset).fillMaxSize().haloRoom(16.dp, 0.dp)
                    .softEdges(listState.canScrollBackward, listState.canScrollForward)
            ) {
                if (scrollHeader) item(key = "entete") { Box(Modifier.padding(bottom = 8.dp)) { header() } }
                items(shown.size, key = { shown[it].name }) { i ->
                    val g = shown[i]
                    val title = rememberGameTitle(g)
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.fillMaxWidth().then(if (i == target) Modifier.focusRequester(itemFocus) else Modifier)
                            .tvFocusGlow(shape).clip(shape).background(glassColor()).border(glassBorder(), shape)
                            .clickable { onOpen(g) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(5.dp))) { GameCoverBox(g, title, Modifier.fillMaxSize()) }
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(consoleLabel(g.rom.extension) + " · " + rememberMusicInfo(g), fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Icon(IconNext, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            }
            return@Column
        }
        // Pochettes avec vinyle : télé 6 par ligne (jaquette 104), téléphone 2 colonnes (jaquette 128)
        val wDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
        LazyVerticalGrid(
            state = gridState,
            columns = if (landscape) { if (wDp >= 760) GridCells.Fixed(6) else GridCells.Adaptive(minSize = 133.dp) }
                      else if (wDp < 600) GridCells.Fixed(2) else GridCells.Adaptive(minSize = 163.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalArrangement = Arrangement.spacedBy(if (landscape) 18.dp else 14.dp),
            // Haut : la grille commence sous les filtres (les pochettes ne repassent plus sur les boutons en défilant) ;
            // marge pour le contour et la lueur de la pochette sélectionnée. Bas : passe sous la barre jusqu'en bas.
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = gridTop, bottom = 8.dp),
            modifier = Modifier.padding(bottom = bottomInset).fillMaxSize().haloRoom(24.dp, 0.dp)
                .softEdges(gridState.canScrollBackward, gridState.canScrollForward)
        ) {
            if (scrollHeader) item(key = "entete", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { header() }
            items(shown.size, key = { shown[it].name }) { i ->
                val g = shown[i]
                JukeboxSleeve(
                    g, rememberGameTitle(g), rememberMusicInfo(g, short = true), landscape,
                    (if (i == target) Modifier.focusRequester(itemFocus) else Modifier),
                    onLongPress = {}
                ) { onOpen(g) }
            }
        }
    }
    }
}

/**
 * Jukebox : les pochettes s'effacent doucement en haut (sous les filtres) et en bas (au-dessus de la barre) quand il
 * reste de quoi défiler de ce côté, au lieu d'être coupées net.
 */
private fun Modifier.softEdges(top: Boolean, bottom: Boolean): Modifier = composed {
    val t by androidx.compose.animation.core.animateFloatAsState(if (top) 1f else 0f, label = "fondu haut")
    val b by androidx.compose.animation.core.animateFloatAsState(if (bottom) 1f else 0f, label = "fondu bas")
    this.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val f = 28.dp.toPx()
            if (t > 0f) drawRect(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black.copy(alpha = 1f - t), Color.Black), startY = 0f, endY = f),
                size = androidx.compose.ui.geometry.Size(size.width, f), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
            )
            if (b > 0f) drawRect(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - b)),
                    startY = size.height - f, endY = size.height),
                topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - f),
                size = androidx.compose.ui.geometry.Size(size.width, f), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
            )
        }
}

// --- Jukebox : couleurs de la maquette
private val Mint = Color(0xFF5EE6C8)
private val MintMuted = Color(0xFFA9B8B6)
private val SleeveLabels = listOf(0xFFD8DEE8, 0xFFF2D35B, 0xFFA7D38B, 0xFF9AD6A8, 0xFF8FB3F0, 0xFFF08A6E).map { Color(it) }

private val IconEqualizer by lazy {
    val b = ImageVector.Builder(name = "Equalizer", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    listOf(
        "M4 10h1a1 1 0 0 1 1 1v8a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-8a1 1 0 0 1 1-1z",
        "M9 5h1a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z",
        "M14 12h1a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-1a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z",
        "M19 7h1a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1h-1a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1z",
    ).forEach { b.addPath(pathData = androidx.compose.ui.graphics.vector.addPathNodes(it), fill = SolidColor(Color.Black)) }
    b.build()
}

/** Lueur menthe de la maquette (en haut à gauche) et voile sombre, par-dessus le fond de l'appli. */
private fun Modifier.jukeboxGlow(): Modifier = this.drawBehind {
    drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x59061416), Color(0x8C061416))))
    // ellipse « farthest-corner » centrée à 15 % / 0 % : la lueur s'éteint à 55 %
    val cx = size.width * 0.15f
    val rx = maxOf(cx, size.width - cx) * 1.4142f
    val ry = size.height * 1.4142f
    scale(scaleX = 1f, scaleY = ry / rx, pivot = androidx.compose.ui.geometry.Offset(cx, 0f)) {
        drawCircle(
            androidx.compose.ui.graphics.Brush.radialGradient(
                0f to Mint.copy(alpha = 0.22f), 0.55f to Mint.copy(alpha = 0f),
                center = androidx.compose.ui.geometry.Offset(cx, 0f), radius = rx
            ),
            radius = rx, center = androidx.compose.ui.geometry.Offset(cx, 0f)
        )
    }
}

/** Disque vinyle (dégradé « circle » CSS : les % sont comptés jusqu'au coin, soit rayon × √2). */
private fun vinylBrush(label: Color, size: Float, stops: List<Float>, grooves: List<Color>): androidx.compose.ui.graphics.Brush {
    val cs = ArrayList<Pair<Float, Color>>()
    cs += 0f to label; cs += stops[0] to label
    for (i in grooves.indices) {
        cs += stops[2 * i + 1] to grooves[i]
        cs += stops[2 * i + 2] to grooves[i]
    }
    return androidx.compose.ui.graphics.Brush.radialGradient(*cs.toTypedArray(), radius = size / 2f * 1.4142f)
}

/** Nombre de bandes-son trouvées et total de leurs morceaux (lus sur l'appareil). */
@Composable
private fun rememberJukeboxTotals(games: List<GameEntry>): Pair<Int, Int> {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
    val changes by ML.changes.collectAsStateWithLifecycle()
    val totals by produceState(0 to 0, games, changes) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            var n = 0; var t = 0
            games.forEach { g ->
                val m = try { ML.keyCached(g.rom)?.let { ML.load(ctx, it) } } catch (_: Exception) { null }
                if (m != null && m.found && m.tracks.isNotEmpty()) { n++; t += m.tracks.size }
            }
            n to t
        }
    }
    return totals
}

/** Filtre du Jukebox (pilule menthe de la maquette). */
@Composable
private fun MintPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        Modifier.height(30.dp).tvFocusGlow(shape).clip(shape)
            .background(if (selected) Mint.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (selected) Mint else Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Mint else Color(0xFFC9CDD3), maxLines = 1)
    }
}

/** Télé : « Rechercher une bande-son » (pilule verre) ; OK pour écrire. */
@Composable
private fun JukeboxSearchPill(query: String, onQuery: (String) -> Unit) {
    SearchBox(query, onQuery, true, Modifier.width(230.dp),
        placeholder = tr(R.string.jukebox_search), height = 34.dp, radius = 17.dp, textColor = Color(0xFFC9CDD3))
}

/**
 * Bandeau « Reprendre » : morceau en cours (ou dernier écouté) avec la jaquette du jeu, sa position et lecture / pause.
 * Couleurs du thème (comme le lecteur de la page d'un jeu) ; [compact] = téléphone en paysage.
 */
@Composable
private fun JukeboxResume(game: GameEntry, gameTitle: String, number: Int, name: String, positionSec: Int, durationSec: Int,
                          playing: Boolean, tv: Boolean, modifier: Modifier, onOpen: () -> Unit, onPlay: () -> Unit,
                          compact: Boolean = false) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val shape = RoundedCornerShape(if (compact) 10.dp else 14.dp)
    Row(
        modifier.clip(shape).background(glassColor()).border(1.dp, accent.copy(alpha = 0.35f), shape)
            .focusProperties { canFocus = false }.clickable(onClick = onOpen)
            .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compact) 6.dp else if (tv) 9.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp)
    ) {
        // jaquette du jeu (à la place du disque de la maquette, demandé le 13/12)
        val art = if (compact) 40.dp else if (tv) 60.dp else 64.dp
        val artShape = RoundedCornerShape(if (compact) 5.dp else 7.dp)
        Box(
            Modifier.size(art)
                .drawBehind {
                    drawRoundRect(accent.copy(alpha = 0.5f), topLeft = androidx.compose.ui.geometry.Offset(-2.dp.toPx(), -2.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius((if (compact) 7.dp else 9.dp).toPx()))
                }
                .clip(artShape)
        ) { GameCoverBox(game, gameTitle, Modifier.fillMaxSize()) }
        Column(Modifier.weight(1f, fill = false).widthIn(min = 140.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)) {
            if (!compact) Text(tr(R.string.jukebox_resume), fontFamily = PixelFont, fontSize = 10.sp, color = accent)
            Text("%02d · %s".format(number, name), fontSize = if (compact) 13.sp else if (tv) 16.sp else 15.sp, fontWeight = FontWeight.Bold,
                lineHeight = if (compact) 15.sp else androidx.compose.ui.unit.TextUnit.Unspecified, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(gameTitle + " · " + fmtTime(positionSec) + " / " + fmtTime(durationSec), fontSize = if (compact) 11.sp else 12.sp,
                lineHeight = if (compact) 13.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val f = if (durationSec > 0) (positionSec.toFloat() / durationSec).coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth().height(if (compact) 3.dp else 4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.12f))) {
                Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(accent))
            }
        }
        val b = if (compact) 34.dp else if (tv) 46.dp else 42.dp
        Box(
            Modifier.size(b).tvFocusGlow(CircleShape).clip(CircleShape).background(accent).clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (playing) IconPause else IconPlayLine,
                contentDescription = if (playing) tr(R.string.player_pause) else tr(R.string.jukebox_resume_play),
                tint = onAccent, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
        }
    }
}

/** Pochette du Jukebox : jaquette carrée (badge console) et vinyle qui dépasse à droite ; titre et « N ♪ » en dessous. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun JukeboxSleeve(g: GameEntry, title: String, info: String, tv: Boolean, modifier: Modifier,
                          onLongPress: () -> Unit, onOpen: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val label = SleeveLabels[(g.name.hashCode() and 0x7fffffff) % SleeveLabels.size]
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // maquette : téléphone 163 de large → jaquette 128 ; télé 133 → 104 (même rapport)
        val cover = maxWidth * (if (tv) 104f / 133f else 128f / 163f)
        val disc = cover * (if (tv) 95f / 104f else 117f / 128f)
        val d = androidx.compose.ui.platform.LocalDensity.current
        val discPx = with(d) { disc.toPx() }
        val shape = RoundedCornerShape(7.dp)
        Column(
            Modifier.onFocusChanged { focused = it.isFocused }
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null, onClick = onOpen, onLongClick = onLongPress
                ),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(cover)) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(top = cover * (5f / 128f)).size(disc)
                        .shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(CircleShape)
                        .background(vinylBrush(label, discPx, listOf(0.14f, 0.15f, 0.17f, 0.18f, 0.30f, 0.31f, 0.44f, 0.45f, 0.58f, 0.59f, 1f),
                            listOf(Color(0xFF121214), Color(0xFF1B1B20), Color(0xFF141418), Color(0xFF1B1B20), Color(0xFF121214))))
                )
                Box(
                    Modifier.size(cover)
                        // sélection télé : même halo et même contour que la Bibliothèque
                        .tvFocusGlowWhen(focused, shape)
                        .shadow(12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(shape)
                ) {
                    GameCoverBox(g, title, Modifier.fillMaxSize())
                    Text(
                        g.rom.extension.uppercase().let { if (it == "GB" || it == "GBC" || it == "GBA") it else "GB" }, fontFamily = PixelFont, fontSize = 9.sp, color = Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            // (plus de titre ni de nombre sous la pochette : le nom est sur la jaquette, comme dans la Bibliothèque)
        }
    }
}

/**
 * Diagnostic de la bande-son (idée de Smalink) : moteur utilisé, état de la lecture, canaux à couper un par un,
 * et le texte à copier, partager (Discord, mail…) ou exporter dans un fichier.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MusicDiagnosticDialog(entry: GameEntry, title: String, key: String?, music: fr.alanpradet.gbflashplayer.music.GameMusic?,
                                  onReset: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
    val MP = fr.alanpradet.gbflashplayer.music.MusicPlayer
    val player by MP.state.collectAsStateWithLifecycle()
    val status by MP.status.collectAsStateWithLifecycle()
    val mask by MP.muted.collectAsStateWithLifecycle()
    val scans by ML.scans.collectAsStateWithLifecycle()
    val gba = entry.rom.extension.equals("gba", true)
    val choice = remember(key) { if (key == null) null else ML.choiceOf(ctx, key) }
    // Deux versions du même diagnostic : affichée dans la langue de l'interface, et copiée / partagée / exportée
    // toujours en français (pour Alan, qui lit les rapports).
    fun report(en: Boolean): String {
        fun l(fr: String, english: String) = if (en) english else fr
        val version = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?" } catch (_: Exception) { "?" }
        val m = music
        return buildString {
            appendLine("GB Flash Player $version — " + l("diagnostic musique", "music diagnostic"))
            appendLine(l("Appareil", "Device") + " : ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}")
            appendLine(l("Jeu", "Game") + " : $title")
            appendLine(l("Fichier", "File") + " : ${entry.rom.name} (${entry.rom.length()} " + l("octets", "bytes") + ")")
            appendLine("SHA-1 : ${key ?: "?"}")
            appendLine(l("Choix du moteur", "Engine choice") + " : ${choice ?: "?"}")
            key?.let { k -> scans[k]?.let { appendLine(l("Recherche en cours", "Search in progress") + " : ${it.phase} ${it.percent} %") } }
            when {
                m == null -> appendLine(l("Bande-son : pas encore cherchée", "Soundtrack: not searched yet"))
                !m.found -> appendLine(l("Bande-son : aucun morceau trouvé (moteur ", "Soundtrack: no track found (engine ") + m.engine.joinToString(",") + ")")
                else -> {
                    val eng = when {
                        m.route.isNotEmpty() -> fr.alanpradet.gbflashplayer.music.Specialized.engineName(m.route)
                        m.engine.firstOrNull() == fr.alanpradet.gbflashplayer.music.MusicLibrary.ENGINE_GBA -> "GB Flash Player · agbplay MP2K"
                        else -> "GB Flash Player · gbsplay · ${m.engine.joinToString(",")}"
                    }
                    appendLine(l("Moteur", "Engine") + " : $eng")
                    appendLine(l("Morceaux", "Tracks") + " : ${m.tracks.size} (jingles : ${m.tracks.count { it.jingle }})")
                }
            }
            player.current?.let { t ->
                appendLine(l("En lecture", "Playing") + " : ${t.number}. ${t.name} (n° ${t.value}${if (t.params.isNotEmpty()) " " + t.params else ""})")
                // état du lecteur (MusicPlayer.status, écrit en français) : traduit pour l'affichage seulement
                val st = if (!en) status else status.replace("· moteur ", "· engine ").replace(" · morceau ", " · track ")
                    .replace(" · son oui", " · sound yes").replace(" · son non", " · sound no")
                appendLine(l("Lecteur", "Player") + " : $st")
            }
            appendLine(l("Canaux coupés", "Muted channels") + " : " + if (mask == 0) l("aucun", "none") else (0..3).filter { (mask shr it) and 1 == 1 }.joinToString(",") { "${it + 1}" })
        }
    }
    val english = fr.alanpradet.gbflashplayer.i18n.Lang.resources().configuration.locales[0].language != "fr"
    val shownText = remember(music, player.current, status, mask, scans, choice, english) { report(english) }
    val text = remember(music, player.current, status, mask, scans, choice) { report(false) }
    val export = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) try { ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } } catch (_: Exception) {} }
    val doCopy = {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("GB Flash Player diagnostic", text))
    }
    val doShare = {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "GB Flash Player — diagnostic musique ($title)")
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        try { ctx.startActivity(android.content.Intent.createChooser(send, tr(R.string.common_share))) } catch (_: Exception) {}
    }
    val doExport = {
        val safe = title.replace(Regex("[^A-Za-z0-9 ._-]"), "").trim().ifBlank { "jeu" }
        try { export.launch("Diagnostic musique - $safe.txt") } catch (_: Exception) {}
    }
    val portrait = androidx.compose.ui.platform.LocalConfiguration.current.orientation !=
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (portrait) {
        // Téléphone portrait (maquette « Diagnostic_V2 ») : infos en lignes, 4 canaux égaux, moteur pleine largeur,
        // Copier / Partager / Exporter de même largeur en bas
        androidx.compose.ui.window.Dialog(onDismissRequest = onClose,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp).clip(shape)
                    .background(Color(0xF51C1A26)).border(1.dp, Color.White.copy(alpha = 0.1f), shape)
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(IconDiag, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    Text(tr(R.string.diag_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.06f)).clickable(onClick = onClose),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = tr(R.string.common_close), tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp))
                    }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // lignes « Libellé : valeur » du diagnostic (la 1re = version de l'appli)
                    val lines = shownText.lines().filter { it.isNotBlank() }
                    val cs = RoundedCornerShape(12.dp)
                    Column(Modifier.fillMaxWidth().clip(cs).background(glassColor()).border(glassBorder(), cs).padding(horizontal = 14.dp, vertical = 2.dp)) {
                        lines.forEachIndexed { i, l ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.07f)))
                            val k = l.indexOf(" : ")
                            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (k > 0) {
                                    Text(l.substring(0, k), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(108.dp))
                                    Text(l.substring(k + 3), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                } else Text(l, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr(R.string.diag_channels), fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (gba) Text(tr(R.string.diag_channels_gba), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(R.string.diag_ch1, R.string.diag_ch2, R.string.diag_ch3, R.string.diag_ch4).forEachIndexed { i, label ->
                                val on = (mask shr i) and 1 == 0
                                val bs = RoundedCornerShape(10.dp)
                                val acc = MaterialTheme.colorScheme.primary
                                Column(
                                    Modifier.weight(1f).height(44.dp).tvFocusGlow(bs).clip(bs)
                                        .background(if (on) acc.copy(alpha = 0.16f) else glassColor())
                                        .border(1.dp, if (on) acc else Color.White.copy(alpha = 0.12f), bs)
                                        .clickable { MP.muted.value = mask xor (1 shl i) },
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                                ) {
                                    Text("${i + 1}", fontFamily = PixelFont, fontSize = 10.sp, lineHeight = 12.sp, color = if (on) acc else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(tr(label), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold,
                                        color = if (on) acc else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                }
                            }
                        }
                    }
                    val bs = RoundedCornerShape(10.dp)
                    Row(Modifier.fillMaxWidth().height(46.dp).tvFocusGlow(bs).clip(bs).background(glassColor()).border(glassBorder(), bs)
                        .clickable(onClick = onReset), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(R.string.diag_engine_button), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(tr(R.string.common_copy) to doCopy, tr(R.string.common_share) to doShare, tr(R.string.common_export) to doExport).forEach { (l, f) ->
                        val bs = RoundedCornerShape(10.dp)
                        Box(Modifier.weight(1f).height(46.dp).tvFocusGlow(bs).clip(bs).background(glassColor()).border(glassBorder(), bs)
                            .clickable { f() }, contentAlignment = Alignment.Center) {
                            Text(l, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                Text(tr(R.string.diag_fr_note), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr(R.string.diag_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(shownText, fontSize = 12.sp, lineHeight = 16.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                Text(tr(R.string.diag_channels), fontWeight = FontWeight.SemiBold)
                if (gba) Text(tr(R.string.diag_channels_gba), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.diag_ch1, R.string.diag_ch2, R.string.diag_ch3, R.string.diag_ch4).forEachIndexed { i, label ->
                        val on = (mask shr i) and 1 == 0
                        FilterChip(selected = on, onClick = { MP.muted.value = mask xor (1 shl i) },
                            label = { Text(tr(label)) }, modifier = Modifier.tvFocusGlow(8.dp))
                    }
                }
                // Moteur de la bande-son (Automatique / spécialisés / GB Flash Player) : choisi en réinitialisant
                Text(tr(R.string.diag_engine_section), fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = onReset, modifier = Modifier.tvFocusGlow(7.dp)) { Text(tr(R.string.diag_engine_button)) }
                // Boutons à la ligne si l'écran est étroit (avant : « Exporter » écrasé en hauteur sur téléphone)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("GB Flash Player diagnostic", text))
                    }, modifier = Modifier.tvFocusGlow(7.dp)) { Text(tr(R.string.common_copy)) }
                    OutlinedButton(onClick = {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "GB Flash Player — diagnostic musique ($title)")
                            putExtra(android.content.Intent.EXTRA_TEXT, text)
                        }
                        try { ctx.startActivity(android.content.Intent.createChooser(send, tr(R.string.common_share))) } catch (_: Exception) {}
                    }, modifier = Modifier.tvFocusGlow(7.dp)) { Text(tr(R.string.common_share)) }
                    OutlinedButton(onClick = {
                        val safe = title.replace(Regex("[^A-Za-z0-9 ._-]"), "").trim().ifBlank { "jeu" }
                        try { export.launch("Diagnostic musique - $safe.txt") } catch (_: Exception) {}
                    }, modifier = Modifier.tvFocusGlow(7.dp)) { Text(tr(R.string.common_export)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_close)) } }
    )
}

/**
 * Réinitialiser la bande-son d'un jeu : efface ce qui a été trouvé (pistes, titres, noms donnés) ; la recherche
 * recommence à la prochaine ouverture du jeu dans Musique.
 */
@Composable
private fun ResetSoundtrackDialog(g: GameEntry, onDone: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
    val title = rememberGameTitle(g)
    val scope = rememberCoroutineScope()
    // moteur à utiliser pour la prochaine recherche (retenu pour ce jeu)
    var choice by remember { mutableStateOf(fr.alanpradet.gbflashplayer.music.EngineChoice.AUTO) }
    LaunchedEffect(g.rom.absolutePath) {
        choice = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.choiceOf(ctx, ML.keyCached(g.rom)) }
    }
    AlertDialog(
        onDismissRequest = { onDone(false) },
        title = { Text(tr(R.string.reset_soundtrack)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(R.string.reset_soundtrack_text, title))
                Text(tr(R.string.engine_choice_title), fontWeight = FontWeight.SemiBold)
                listOf(fr.alanpradet.gbflashplayer.music.EngineChoice.AUTO to R.string.engine_auto, fr.alanpradet.gbflashplayer.music.EngineChoice.SPECIALIZED to R.string.engine_specialized, fr.alanpradet.gbflashplayer.music.EngineChoice.APP to R.string.engine_app)
                    .forEach { (c, label) ->
                        val sel = choice == c
                        val shape = RoundedCornerShape(6.dp)
                        Row(
                            Modifier.fillMaxWidth().tvFocusGlow(shape).clip(shape)
                                .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable { choice = c }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = sel, onClick = null)
                            Text(tr(label), fontSize = 14.sp)
                        }
                    }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val k = ML.keyCached(g.rom)
                        ML.cancel(k)
                        ML.setChoice(ctx, k, choice)
                        ML.forget(ctx, k)
                    }
                    onDone(true)
                }
            }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_reset)) }
        },
        dismissButton = { TextButton(onClick = { onDone(false) }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_cancel)) } }
    )
}

/** Bande-son d'un jeu (maquette) : en-tête, Tout lire / Aléatoire, onglets, liste des pistes. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MusicAlbum(entry: GameEntry, landscape: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.gbflashplayer.music.MusicLibrary
    val MP = fr.alanpradet.gbflashplayer.music.MusicPlayer
    val title = rememberGameTitle(entry)
    val key by produceState<String?>(null, entry.rom.absolutePath) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.keyCached(entry.rom) }
    }
    var music by remember(entry.rom.absolutePath) { mutableStateOf<fr.alanpradet.gbflashplayer.music.GameMusic?>(null) }
    var cancelled by remember(entry.rom.absolutePath) { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val scans by ML.scans.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LaunchedEffect(key, reload) {
        val k = key ?: return@LaunchedEffect
        music = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.load(ctx, k) }
    }
    // Titres des pistes : lus une fois en ligne (fiche Zophar, texte seulement), puis gardés sur l'appareil.
    // Hors ligne : « Piste NN » et on réessaiera à la prochaine ouverture.
    LaunchedEffect(music?.key, music?.titlesTried) {
        val mm = music ?: return@LaunchedEffect
        if (!mm.found || mm.titlesTried) return@LaunchedEffect
        try {
            val t = fr.alanpradet.gbflashplayer.music.MusicTitles.fetch(ctx, title, mm.tracks, entry.rom)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.applyTitles(ctx, mm.key, t) }
            reload++
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) { }
    }
    fun startScan() {
        val k = key ?: return
        cancelled = false
        scope.launch {
            val m = ML.scan(ctx, k, entry.rom)
            if (m == null) cancelled = true else music = m
        }
    }
    // Première ouverture d'un jeu jamais analysé : la recherche démarre toute seule
    LaunchedEffect(key) {
        val k = key ?: return@LaunchedEffect
        val known = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.load(ctx, k) }
        if (known == null && !scans.containsKey(k)) startScan()
    }
    val player by MP.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    var renameTrack by remember { mutableStateOf<fr.alanpradet.gbflashplayer.music.MusicTrack?>(null) }
    // Diagnostic → « Choisir le moteur et réinitialiser » : réinitialiser puis relancer la recherche tout de suite
    var askReset by remember { mutableStateOf(false) }
    var showDiag by remember { mutableStateOf(false) }
    if (showDiag) MusicDiagnosticDialog(entry, title, key, music, onReset = { showDiag = false; askReset = true }) { showDiag = false }
    // Liste prête (fin de la recherche ou ouverture) : la sélection va sur la 1re piste, pas sur la barre du bas
    val firstTrack = remember { FocusRequester() }
    LaunchedEffect(music?.key, music?.found, music?.tracks?.size) {
        if (music?.found == true) {
            kotlinx.coroutines.delay(150)
            try { firstTrack.requestFocus() } catch (_: Exception) {}
        }
    }
    if (askReset) ResetSoundtrackDialog(entry) { done ->
        askReset = false
        if (done) { MP.stop(keepQueue = false); music = null; startScan() }
    }
    val m = music
    val all = m?.tracks.orEmpty()
    val shown = when (tab) { 0 -> all.filter { !it.jingle }; 1 -> all.filter { it.jingle }; else -> all }
    fun playFrom(list: List<fr.alanpradet.gbflashplayer.music.MusicTrack>, i: Int, shuffle: Boolean = false) {
        val k = key ?: return
        if (m == null || list.isEmpty()) return
        MP.play(ctx, k, title, entry.rom, m, list, i, shuffle)
    }
    // « Reprendre » (Jukebox) : le morceau gardé repart à sa position dès que la bande-son est prête
    LaunchedEffect(key, m?.key, m?.tracks?.size) {
        val r = MP.pendingResume ?: return@LaunchedEffect
        if (r.romPath != entry.rom.absolutePath) { MP.pendingResume = null; return@LaunchedEffect }
        val k = key ?: return@LaunchedEffect
        val mm = m ?: return@LaunchedEffect
        if (!mm.found) { MP.pendingResume = null; return@LaunchedEffect }
        MP.pendingResume = null
        val i = mm.tracks.indexOfFirst { it.value == r.value && it.params == r.params }.takeIf { it >= 0 }
            ?: mm.tracks.indexOfFirst { it.number == r.number }.takeIf { it >= 0 } ?: return@LaunchedEffect
        MP.play(ctx, k, title, entry.rom, mm, mm.tracks, i, startSec = r.positionSec)
    }

    // --- valeurs de la maquette : téléphone / télé
    val pad = if (landscape) PaddingValues(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 0.dp)
              else PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp)
    // Le lecteur suit la page du jeu ; au retour au Jukebox il continue (bandeau Reprendre), quitter l'onglet le coupe.
    // Retour au Jukebox : la musique continue (le bandeau Reprendre devient le lecteur) ; elle s'arrête quand on
    // quitte l'onglet Jukebox (voir MusicScreen).
    val playingHere = player.current != null && player.gameKey == key
    val miniSpace = if (playingHere) (if (landscape) 62.dp else 72.dp) else 0.dp
    // Maquettes « Jukebox_Barre » (télé, paysage, portrait) : en-tête (retour, jaquette, console, titre, nombre de
    // morceaux · moteur, Aléatoire et Diagnostic), pilules Musiques / Jingles, morceaux en cartes « verre »
    // (2 colonnes en télé et en paysage, 1 en portrait).
    val tvAlbum = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctx) }
    val shortLand = landscape && !tvAlbum
    if (tab > 1) tab = 0
    val engineLabel = when {
        m == null || !m.found -> null
        m.route.isNotEmpty() -> fr.alanpradet.gbflashplayer.music.Specialized.engineName(m.route)
        m.engine.firstOrNull() == fr.alanpradet.gbflashplayer.music.MusicLibrary.ENGINE_GBA -> "agbplay MP2K"
        else -> "GB Flash Player"
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(if (shortLand) PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp) else pad),
        verticalArrangement = Arrangement.spacedBy(if (shortLand) 10.dp else 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (landscape) 16.dp else 14.dp)) {
            val bSize = if (shortLand) 34.dp else 38.dp
            val bs = RoundedCornerShape(10.dp)
            Box(
                Modifier.size(bSize).tvFocusGlow(bs).clip(bs).background(glassColor()).border(glassBorder(), bs).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) { Icon(IconBack, contentDescription = tr(R.string.music_back_to_games), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp)) }
            val cs = RoundedCornerShape(9.dp)
            Box(Modifier.size(if (shortLand) 64.dp else if (landscape) 96.dp else 92.dp).clip(cs)) {
                GameCoverBox(entry, title, Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(consoleLabel(entry.rom.extension), fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Text(title, fontSize = if (shortLand) 20.sp else if (landscape) 26.sp else 22.sp,
                    lineHeight = if (shortLand) 23.sp else if (landscape) 30.sp else 26.sp,
                    fontWeight = FontWeight.Bold, maxLines = if (landscape) 1 else 2, overflow = TextOverflow.Ellipsis)
                if (m?.found == true) Text(
                    tr(R.string.music_tracks_count, all.size) + (if (landscape && engineLabel != null) " · $engineLabel" else ""),
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (landscape) {
                if (m?.found == true) {
                    // Aléatoire : pilule « verre » 36
                    val ps = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.height(36.dp).tvFocusGlow(ps).clip(ps).background(glassColor()).border(glassBorder(), ps)
                            .clickable { playFrom(shown, 0, shuffle = true) }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(IconShuffle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                        Text(tr(R.string.shuffle), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                val ds = RoundedCornerShape(10.dp)
                Box(
                    Modifier.size(36.dp).tvFocusGlow(ds).clip(ds).background(glassColor()).border(glassBorder(), ds).clickable { showDiag = true },
                    contentAlignment = Alignment.Center
                ) { Icon(IconDiag, contentDescription = tr(R.string.diag_title), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp)) }
            }
        }
        val k = key
        val scan = if (k != null) scans[k] else null
        when {
            scan != null || (m == null && !cancelled) -> {
                // Recherche en cours (une seule fois par jeu)
                val shape = RoundedCornerShape(9.dp)
                Column(
                    Modifier.fillMaxWidth().background(glassColor(), shape).border(glassBorder(), shape).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(scan?.phase ?: tr(R.string.preparing), fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(progress = { (scan?.percent ?: 0) / 100f }, modifier = Modifier.fillMaxWidth())
                    Text(
                        tr(R.string.music_scan_explain),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { k?.let { ML.cancel(it) } }, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.tvFocusGlow(7.dp)) { Text(tr(R.string.common_cancel)) }
                }
            }
            m == null || !m.found -> {
                val shape = RoundedCornerShape(9.dp)
                Column(
                    Modifier.fillMaxWidth().background(glassColor(), shape).border(glassBorder(), shape).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(if (m == null) tr(R.string.music_search_cancelled) else tr(R.string.music_none_auto), fontWeight = FontWeight.SemiBold)
                    if (m != null) Text(
                        tr(R.string.music_engine_unknown),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { k?.let { ML.forget(ctx, it) }; music = null; startScan() },
                        shape = RoundedCornerShape(7.dp), modifier = Modifier.tvFocusGlow(7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) { Text(tr(R.string.common_retry)) }
                }
            }
            else -> {
                // Pilules Musiques · N / Jingles · N (+ Diagnostic à droite en portrait)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(tr(R.string.music_tab_songs) + " · " + all.count { !it.jingle }, tr(R.string.music_tab_jingles) + " · " + all.count { it.jingle })
                        .forEachIndexed { i, label ->
                            val sel = tab == i
                            val ps = RoundedCornerShape(15.dp)
                            Box(
                                Modifier.height(30.dp).tvFocusGlow(ps).clip(ps)
                                    .background(if (sel) MaterialTheme.colorScheme.primary else glassColor())
                                    .then(if (sel) Modifier else Modifier.border(glassBorder(), ps))
                                    .clickable { tab = i }.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else Color(0xFFD7D4E2))
                            }
                        }
                    if (!landscape) {
                        Spacer(Modifier.weight(1f))
                        val ds = RoundedCornerShape(10.dp)
                        // Aléatoire (demandé le 13/12) : même carré que le Diagnostic, juste à côté
                        Box(
                            Modifier.size(34.dp).tvFocusGlow(ds).clip(ds).background(glassColor()).border(glassBorder(), ds)
                                .clickable { playFrom(shown, 0, shuffle = true) },
                            contentAlignment = Alignment.Center
                        ) { Icon(IconShuffle, contentDescription = tr(R.string.shuffle), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp)) }
                        Box(
                            Modifier.size(34.dp).tvFocusGlow(ds).clip(ds).background(glassColor()).border(glassBorder(), ds).clickable { showDiag = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(IconDiag, contentDescription = tr(R.string.diag_title), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp)) }
                    }
                }
                if (shown.isEmpty()) Text(
                    if (tab == 1) tr(R.string.music_no_jingle) else tr(R.string.music_no_track),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ) else {
                    val trackGrid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    LazyVerticalGrid(
                        state = trackGrid,
                        columns = GridCells.Fixed(if (landscape) 2 else 1),
                        verticalArrangement = Arrangement.spacedBy(if (shortLand) 6.dp else 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (shortLand) 6.dp else 8.dp),
                        // Lecteur affiché : la liste s'arrête au-dessus de lui (et s'y efface en dégradé, softEdges) ; sans lecteur, elle va jusqu'en bas
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                        modifier = Modifier.padding(bottom = miniSpace).fillMaxSize().haloRoom(16.dp, 0.dp).softEdges(trackGrid.canScrollBackward, trackGrid.canScrollForward)
                    ) {
                        items(shown.size, key = { shown[it].value }) { i ->
                            val t = shown[i]
                            val playing = player.gameKey == key && player.current?.value == t.value
                            val rs = RoundedCornerShape(10.dp)
                            Row(
                                Modifier.fillMaxWidth().height(if (shortLand) 34.dp else if (landscape) 40.dp else 46.dp)
                                    .then(if (i == 0) Modifier.focusRequester(firstTrack) else Modifier)
                                    .tvFocusGlow(rs).clip(rs)
                                    .background(if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else glassColor())
                                    .border(if (playing) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else glassBorder(), rs)
                                    .combinedClickable(onClick = { playFrom(shown, i) }, onLongClick = { renameTrack = t })
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(Modifier.width(22.dp)) {
                                    if (playing) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(14.dp)) {
                                        val bars = if (isGBrewTheme()) MaterialTheme.colorScheme.secondary else Color(0xFFFFB74D)
                                        listOf(8, 14, 5).forEach { h -> Box(Modifier.width(3.dp).height(h.dp).background(bars)) }
                                    } else Text("%02d".format(t.number), fontFamily = PixelFont, fontSize = 10.sp, color = Color(0xFF8E8A9E))
                                }
                                Text(
                                    t.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontSize = if (shortLand) 12.sp else if (landscape) 13.sp else 14.sp, fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        !playing -> MaterialTheme.colorScheme.onSurface
                                        isGBrewTheme() -> MaterialTheme.colorScheme.secondary
                                        else -> Color(0xFFFFCC80)
                                    }
                                )
                                Text(
                                    if (t.jingle) fmtTime(maxOf(1, t.seconds)) else "↻",
                                    fontSize = if (shortLand) 11.sp else 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (playingHere) MiniPlayer(player, entry, landscape, Modifier.align(Alignment.BottomCenter))
    }
    renameTrack?.let { t ->
        var name by remember(t) { mutableStateOf(t.name) }
        AlertDialog(
            onDismissRequest = { renameTrack = null },
            title = { Text(tr(R.string.track_rename_title, t.number)) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text(tr(R.string.track_rename_hint, t.number)) }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    key?.let { ML.rename(ctx, it, t.value, name) }
                    renameTrack = null; reload++
                }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { renameTrack = null }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_cancel)) } }
        )
    }
}

/**
 * [GB Flash Player] Licences open source : mentions des composants repris (licences/NOTICES.txt) et textes complets
 * des licences, lus dans les assets de l'APK (licences/ ; à la racine pour ceux du module musique).
 */
@Composable
private fun LicencesDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val files = listOf(
        "licences/NOTICES.txt", "licences/GPL-3.0.txt", "licences/GPL-2.0.txt", "licences/GPL-1.0.txt",
        "licences/LGPL-3.0.txt", "licences/MPL-2.0.txt", "licences/Apache-2.0.txt", "licences/OFL-1.1-Silkscreen.txt",
        "music-notices.txt", "GB2MID-GPLv3.txt", "SameBoy-LICENSE.txt", "libgme-LGPL.txt", "Maxmod-ISC.txt"
    )
    var current by remember { mutableStateOf(files[0]) }
    val text by produceState("", current) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try { ctx.assets.open(current).bufferedReader().use { it.readText() } } catch (_: Exception) { "?" }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.about_licences_button)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(files.size) { i ->
                        val f = files[i]
                        FilterChip(
                            selected = f == current, onClick = { current = f },
                            label = { Text(f.substringAfterLast('/').removeSuffix(".txt"), maxLines = 1) },
                            modifier = Modifier.tvFocusPill()
                        )
                    }
                }
                // un paragraphe = un élément sélectionnable : la télécommande fait défiler tout le texte
                val paras = remember(text) { text.split(Regex("\\n\\s*\\n")).filter { it.isNotBlank() } }
                androidx.compose.foundation.lazy.LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(paras.size) { i ->
                        Text(paras[i].trim(), style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_close)) } }
    )
}

/**
 * Télé : morceau en cours, en haut à droite (maquette validée le 22/12, idée de Mister Choco) : jaquette, titre,
 * progression, lecture / pause et arrêt. OK sur le titre ouvre la bande-son. Arrêt = plus de morceau chargé : le lecteur
 * disparaît ; la position est gardée (« Reprendre » du Jukebox).
 */
@Composable
private fun TvNowPlaying(games: List<GameEntry>, modifier: Modifier, onOpen: (String?) -> Unit) {
    val MP = fr.alanpradet.gbflashplayer.music.MusicPlayer
    val p by MP.state.collectAsStateWithLifecycle()
    val t = p.current ?: return
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val path = p.rom?.absolutePath
    val entry = remember(games, path) { games.firstOrNull { it.rom.absolutePath == path } }
    val shape = RoundedCornerShape(10.dp)
    val orange = MaterialTheme.colorScheme.primary
    Row(
        modifier.height(42.dp).background(glassColor(), shape)
            .border(androidx.compose.foundation.BorderStroke(1.dp, orange.copy(alpha = 0.45f)), shape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.weight(1f).tvFocusGlow(6.dp).clip(RoundedCornerShape(6.dp)).clickable { onOpen(path) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(5.dp))) { GameCoverBox(entry, p.gameTitle, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f).padding(end = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(t.name, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                val frac = (p.positionSec.toFloat() / p.durationSec.coerceAtLeast(1)).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(orange))
                }
            }
        }
        Box(
            Modifier.size(30.dp).tvFocusGlow(CircleShape).clip(CircleShape).background(orange).clickable { MP.toggle() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (p.playing) IconPause else IconPlayLine,
                contentDescription = if (p.playing) tr(R.string.player_pause) else tr(R.string.player_play),
                tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
        }
        val stopLabel = tr(R.string.player_stop)
        Box(
            Modifier.size(30.dp).tvFocusGlow(8.dp).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                .clickable(onClickLabel = stopLabel) {
                    // le bouton va disparaître : la sélection descend d'abord sur l'écran, sinon elle serait perdue
                    focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down)
                    MP.stop(keepQueue = false)
                },
            contentAlignment = Alignment.Center
        ) { Box(Modifier.size(11.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.onSurface)) }
    }
}

/** Mini lecteur au-dessus de la barre du bas (maquette téléphone : 64 de haut ; télé : 54, avec plus de commandes). */
@Composable
private fun MiniPlayer(p: fr.alanpradet.gbflashplayer.music.PlayerState, entry: GameEntry?, landscape: Boolean, modifier: Modifier,
                       onOpen: (() -> Unit)? = null) {
    // Barre affichée hors de la page du jeu : la jaquette et le titre ouvrent la bande-son en cours
    val openable = if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier
    val MP = fr.alanpradet.gbflashplayer.music.MusicPlayer
    val ctx = LocalContext.current
    val showOutput = remember { fr.alanpradet.gbflashplayer.music.AudioOutput.available(ctx) }
    val t = p.current ?: return
    val shape = RoundedCornerShape(if (landscape) 9.dp else 10.dp)
    val dur = p.durationSec.coerceAtLeast(1)
    val frac = (p.positionSec.toFloat() / dur).coerceIn(0f, 1f)
    val progressBar: @Composable (Modifier) -> Unit = { m ->
        Box(m.height(4.dp).clip(RoundedCornerShape(1.dp)).background(Color.White.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(1.dp)).background(MaterialTheme.colorScheme.primary))
        }
    }
    val iconBtn: @Composable (ImageVector, String, androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp, androidx.compose.ui.unit.Dp, Color, () -> Unit) -> Unit =
        { icon, desc, w, h, iconSize, tint, onClick ->
            Box(
                Modifier.size(w, h).tvFocusGlow(5.dp).clip(RoundedCornerShape(5.dp)).clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(iconSize)) }
        }
    val playPause: @Composable () -> Unit = {
        Box(
            // aux couleurs du thème (comme le bandeau Reprendre du Jukebox)
            Modifier.size(40.dp).tvFocusGlow(CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { MP.toggle() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (p.playing) IconPause else IconPlayLine, contentDescription = if (p.playing) tr(R.string.player_pause) else tr(R.string.player_play),
                tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
        }
    }
    val dim = Color(0xFFB9B6C6)
    val on = MaterialTheme.colorScheme.onSurface
    if (landscape) {
        Row(
            modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp).fillMaxWidth().height(54.dp)
                .background(glassColor(), shape).border(glassBorder(), shape).padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(5.dp)).then(openable)) { GameCoverBox(entry, p.gameTitle, Modifier.fillMaxSize()) }
            // Hauteurs de ligne fixées : par défaut (24) les 2 lignes ne tenaient pas dans les 40 de haut (titre du jeu rogné)
            Column(Modifier.width(170.dp).then(openable), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t.name, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.gameTitle, fontSize = 12.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            iconBtn(IconShuffle, tr(R.string.shuffle), 34.dp, 34.dp, 17.dp, if (p.shuffle) MaterialTheme.colorScheme.primary else dim) { MP.toggleShuffle() }
            iconBtn(IconPrev, tr(R.string.player_previous), 34.dp, 34.dp, 18.dp, on) { MP.previous() }
            playPause()
            iconBtn(IconNext, tr(R.string.player_next), 34.dp, 34.dp, 18.dp, on) { MP.next() }
            Box {
                iconBtn(IconRepeat, tr(R.string.player_repeat), 34.dp, 34.dp, 17.dp,
                    if (p.repeat == fr.alanpradet.gbflashplayer.music.RepeatMode.OFF) dim else MaterialTheme.colorScheme.primary) { MP.cycleRepeat() }
                if (p.repeat == fr.alanpradet.gbflashplayer.music.RepeatMode.ONE) Text("1", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp))
            }
            Text(fmtTime(p.positionSec), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            progressBar(Modifier.weight(1f))
            Text(if (t.jingle || p.repeat != fr.alanpradet.gbflashplayer.music.RepeatMode.ONE) fmtTime(dur) else "↻",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (showOutput) iconBtn(IconOutput, tr(R.string.player_output), 30.dp, 34.dp, 18.dp, dim) {
                fr.alanpradet.gbflashplayer.music.AudioOutput.show(ctx)
            }
            iconBtn(IconVolume, tr(R.string.player_volume), 30.dp, 34.dp, 18.dp, dim) {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_SAME, android.media.AudioManager.FLAG_SHOW_UI)
            }
        }
    } else {
        Row(
            modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp).fillMaxWidth().height(64.dp)
                .background(glassColor(), shape).border(glassBorder(), shape).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(6.dp)).then(openable)) { GameCoverBox(entry, p.gameTitle, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f).then(openable), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(t.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                progressBar(Modifier.fillMaxWidth())
            }
            iconBtn(IconPrev, tr(R.string.player_previous), 32.dp, 40.dp, 18.dp, on) { MP.previous() }
            playPause()
            iconBtn(IconNext, tr(R.string.player_next), 32.dp, 40.dp, 18.dp, on) { MP.next() }
            if (showOutput) iconBtn(IconOutput, tr(R.string.player_output), 32.dp, 40.dp, 18.dp, dim) {
                fr.alanpradet.gbflashplayer.music.AudioOutput.show(ctx)
            }
        }
    }
}

// ============================================================ Refonte V1 : icônes et tuiles d'actions
/** Icône au trait (style de la maquette V1) à partir de tracés SVG 24×24. */
private fun strokeIcon(name: String, vararg paths: String): ImageVector {
    val b = ImageVector.Builder(
        name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
    )
    paths.forEach {
        b.addPath(
            pathData = androidx.compose.ui.graphics.vector.addPathNodes(it),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
        )
    }
    return b.build()
}

private val IconBackupRom by lazy { strokeIcon("BackupRom", "M12 3v12", "M7 10l5 5 5-5", "M4 20h16") }
private val IconBackupSave by lazy { strokeIcon("BackupSave", "M5 3h11l3 3v15H5z", "M8 3v5h7V3", "M8 21v-7h8v7") }
private val IconFlashSave by lazy { strokeIcon("FlashSave", "M12 21V9", "M7 14l5-5 5 5", "M4 4h16") }
private val IconFlashRom by lazy {
    strokeIcon(
        "FlashRom",
        "M8 6h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z",
        "M9 2v4M15 2v4M9 18v4M15 18v4M2 9h4M2 15h4M18 9h4M18 15h4"
    )
}
private val IconMemTest by lazy { strokeIcon("MemTest", "M3 12h4l3-7 4 14 3-7h4") }
private val IconRegion by lazy {
    strokeIcon("Region", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M3 12h18", "M12 3a14 14 0 0 1 0 18a14 14 0 0 1 0-18z")
}
private val IconCheck by lazy { strokeIcon("Check", "M5 12l5 5 9-10") }
private val IconWarning by lazy {
    strokeIcon("Warning", "M10.3 3.9L2.4 18a2 2 0 0 0 1.7 3h15.8a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z", "M12 9v4", "M12 17h0.01")
}
private val IconEject by lazy { strokeIcon("Eject", "M12 5l7 8H5z", "M5 18h14") }
private val IconPlug by lazy { strokeIcon("Plug", "M9 2v6M15 2v6", "M6 8h12v4a6 6 0 0 1-12 0z", "M12 18v4") }
// Icônes de la barre du bas (maquette V1)
private val TabHomeIcon by lazy {
    strokeIcon(
        "TabHome",
        "M7 2h10a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z",
        "M9 5h6a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z",
        "M9 15v3M7.5 16.5h3", "M15.5 15h0.01", "M14 17.5h0.01"
    )
}
private val TabLibraryIcon by lazy {
    strokeIcon(
        "TabLibrary", "M5 3h11l3 3v15H5z",
        "M9 9h6a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z", "M8 3v3M11 3v3M14 3v3"
    )
}
private val TabMusicIcon by lazy {
    strokeIcon("TabMusic", "M9 18V5l11-2v13", "M6 21a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "M17 19a3 3 0 1 0 0-6 3 3 0 0 0 0 6z")
}
private val TabSettingsIcon by lazy {
    strokeIcon(
        "TabSettings", "M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12",
        "M16 8a2 2 0 1 0 0-4 2 2 0 0 0 0 4z", "M10 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4z", "M18 20a2 2 0 1 0 0-4 2 2 0 0 0 0 4z"
    )
}

/** Pastille d'information avec icône (carte de la cartouche). */
@Composable
private fun IconChip(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(
        Modifier
            .clip(RoundedCornerShape(3.5.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(text, fontSize = 11.sp, color = color, maxLines = 1)
    }
}

/**
 * [GB Flash Player] Place pour le halo de sélection (télécommande) dans les zones qui défilent.
 * Une zone qui défile coupe tout ce qui dépasse de ses bords : le halo (16 autour du bouton) et le contour blanc
 * étaient coupés (pastille du lecteur en haut, journal en bas, filtres, vignettes…). On agrandit la zone de [h] / [v]
 * de chaque côté SANS déplacer la mise en page : le contenu doit remettre la même marge à l'intérieur
 * (ex. `.haloRoom().verticalScroll(s).padding(16.dp)`).
 */
private fun Modifier.haloRoom(h: androidx.compose.ui.unit.Dp = 16.dp, v: androidx.compose.ui.unit.Dp = 16.dp): Modifier =
    this.then(Modifier.layout { measurable, c ->
        val hp = h.roundToPx(); val vp = v.roundToPx()
        val nc = androidx.compose.ui.unit.Constraints(
            minWidth = c.minWidth + 2 * hp,
            maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * hp else androidx.compose.ui.unit.Constraints.Infinity,
            minHeight = c.minHeight + 2 * vp,
            maxHeight = if (c.hasBoundedHeight) c.maxHeight + 2 * vp else androidx.compose.ui.unit.Constraints.Infinity
        )
        val p = measurable.measure(nc)
        layout((p.width - 2 * hp).coerceAtLeast(0), (p.height - 2 * vp).coerceAtLeast(0)) { p.place(-hp, -vp) }
    })

/**
 * Tuile d'action « verre » — valeurs EXACTES de la maquette validée.
 * horizontal (télé / paysage, maquette Fond 1) : marge 16, pastille 44 (rayon 14, icône 22), titre 16, aide 13.
 * vertical (téléphone, maquette Main) : marge 14, pastille 36 (rayon 12, icône 20), titre 14, aide 12.
 */
@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    hint: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    hintLines: Int = 2,
) {
    val shape = RoundedCornerShape(9.dp)
    val a = if (enabled) 1f else 0.45f
    val base = modifier
        .tvFocusGlow(9.dp)
        .clip(shape)
        .background(glassColor())
        .border(glassBorder(), shape)
        .clickable(enabled = enabled, onClick = onClick)
    val badge: @Composable () -> Unit = {
        Box(
            Modifier.size(if (horizontal) 44.dp else 36.dp).clip(RoundedCornerShape(if (horizontal) 7.dp else 6.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f * a)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = a),
                modifier = Modifier.size(if (horizontal) 22.dp else 20.dp))
        }
    }
    val texts: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(if (horizontal) 3.dp else 2.dp)) {
            Text(
                title, fontSize = if (horizontal) 16.sp else 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface.copy(alpha = a)
            )
            Text(
                hint, fontSize = if (horizontal) 13.sp else 12.sp, lineHeight = if (horizontal) 17.sp else 16.sp,
                maxLines = 2, minLines = hintLines, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = a)
            )
        }
    }
    if (horizontal) {
        Row(
            base.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) { badge(); texts() }
    } else {
        Column(base.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { badge(); texts() }
    }
}

/**
 * En-tête de l'accueil (maquette) : logo + nom de l'appli + pastille du lecteur.
 * Télé / paysage (Fond 1) : logo 40, titre 17, pastille 13 (marges 12 × 7). Téléphone (Main) : logo 38, titre 15, pastille 12 (10 × 6).
 * Sans lecteur : point rouge « Connecter un lecteur » (prise) = connecter. Avec lecteur : nom, firmware en petit, ⏏ = déconnecter.
 */
@Composable
private fun PanelHeader(connected: Boolean, deviceLabel: String, busy: Boolean, onEject: () -> Unit, onConnect: () -> Unit, wide: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(fr.alanpradet.gbflashplayer.R.drawable.logo_appli),
            contentDescription = null,
            modifier = Modifier.size(if (wide) 40.dp else 38.dp)
        )
        val tvPlayer = if (wide) LocalTvPlayer.current else null
        // Titre sur 2 lignes quand la pastille (ou le lecteur télé) prend la place : sur une ligne, « Player » était coupé
        val compactTitle = !wide || tvPlayer != null
        Text(
            if (compactTitle) "GB Flash\nPlayer" else "GB Flash Player",
            fontFamily = PixelFont,
            fontSize = if (compactTitle) 12.sp else 17.sp,
            lineHeight = if (compactTitle) 15.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
            maxLines = if (compactTitle) 2 else 1,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f)
        )
        val shape = RoundedCornerShape(6.dp)
        val name = if (connected) deviceLabel.substringBefore(" —") else tr(R.string.connect_reader)
        val detail = if (connected && deviceLabel.contains(" — ")) deviceLabel.substringAfter(" — ") else ""
        Row(
            Modifier
                .widthIn(max = 280.dp)
                .tvFocusGlow(6.dp)
                .clip(shape)
                .background(glassColor())
                .border(glassBorder(), shape)
                .clickable(enabled = !busy, onClick = if (connected) onEject else onConnect)
                .padding(horizontal = if (wide) 12.dp else 10.dp, vertical = if (wide) 7.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 6.dp)
        ) {
            Box(
                Modifier.size(8.dp).clip(CircleShape)
                    .background(if (connected) Color(0xFF7BD88F) else MaterialTheme.colorScheme.error)
            )
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    name, fontSize = if (wide) 13.sp else 12.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface
                )
                if (detail.isNotBlank()) Text(
                    detail, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (connected) IconEject else IconPlug,
                contentDescription = if (connected) tr(R.string.disconnect_reader) else tr(R.string.connect_reader),
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)
            )
        }
        tvPlayer?.invoke(Modifier.width(if (connected) 240.dp else 220.dp))
    }
}

/** Pastille de la carte cartouche (maquette) : fond blanc 8 %, texte clair ; « Officielle » en vert avec ✓. */
@Composable
private fun MockChip(text: String, wide: Boolean, color: Color? = null, icon: ImageVector? = null) {
    val fg = color ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    val bg = if (color != null) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Row(
        Modifier.clip(RoundedCornerShape(if (wide) 3.5.dp else 4.dp)).background(bg)
            .padding(horizontal = if (wide) 7.dp else 8.dp, vertical = if (wide) 3.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
        Text(text, fontSize = 11.sp, lineHeight = 14.sp, color = fg, maxLines = 1)
    }
}

/** Petit badge d'information (ex. « Cartouche officielle »). */
@Composable
private fun InfoChip(text: String, color: Color) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

// ============================================================ Refonte V1 : bibliothèque
private val IconSearch by lazy { strokeIcon("Search", "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14z", "M20 20l-4-4") }
private val IconGrid by lazy {
    strokeIcon("Grid", "M5 4h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
        "M14 4h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
        "M5 13h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
        "M14 13h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z")
}
private val IconList by lazy { strokeIcon("List", "M9 6h11M9 12h11M9 18h11", "M4 6h0.01M4 12h0.01M4 18h0.01") }
private val IconMore by lazy { strokeIcon("More", "M12 5h0.01", "M12 12h0.01", "M12 19h0.01") }

/** Filtre de la bibliothèque (Tous / GB / GBC / GBA). */
@Composable
private fun FilterPill(label: String, selected: Boolean, small: Boolean = false, onClick: () -> Unit) {
    // Maquette : téléphone 32 de haut / texte 13 / marge 14 ; paysage 30 / 12 / 12
    val shape = RoundedCornerShape(if (small) 7.5.dp else 8.dp)
    Box(
        Modifier
            .height(if (small) 30.dp else 32.dp)
            .tvFocusGlow(8.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else glassColor())
            .border(if (selected) androidx.compose.foundation.BorderStroke(0.dp, Color.Transparent) else glassBorder(), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (small) 12.dp else 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, fontSize = if (small) 12.sp else 13.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Badge de console sur la jaquette (GB / GBC / GBA). */
@Composable
private fun ConsoleBadge(ext: String, modifier: Modifier = Modifier) {
    val (label, color) = when (ext.lowercase()) {
        "gba" -> "GBA" to Color(0xFF7FB3FF)
        "gbc" -> "GBC" to Color(0xFFC792EA)
        else -> "GB" to Color(0xFFD0CCDC)
    }
    Text(
        label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color,
        modifier = modifier.clip(RoundedCornerShape(3.dp)).background(Color(0xB30B0B0E)).padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/**
 * Menu ⋮ d'un jeu — le même en grille et en liste : Save (fenêtre des sauvegardes), ROM (fenêtre Exporter /
 * Partager), Personnaliser (jeux hors base), Supprimer.
 */
@Composable
private fun GameMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    unofficial: Boolean,
    onOpenSaves: () -> Unit,
    onExportRom: () -> Unit,
    onShareRom: () -> Unit,
    onCustomize: () -> Unit,
    onDelete: () -> Unit,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
) {
    var romDialog by remember { mutableStateOf(false) }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (favorite != null) DropdownMenuItem(
            text = { Text(if (favorite) tr(R.string.fav_remove) else tr(R.string.fav_add)) },
            onClick = { onDismiss(); onToggleFavorite() }
        )
        DropdownMenuItem(text = { Text("Save") }, onClick = { onDismiss(); onOpenSaves() })
        DropdownMenuItem(text = { Text("ROM") }, onClick = { onDismiss(); romDialog = true })
        if (unofficial) DropdownMenuItem(text = { Text(tr(R.string.customize_menu)) }, onClick = { onDismiss(); onCustomize() })
        DropdownMenuItem(
            text = { Text(tr(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onDelete() }
        )
    }
    if (romDialog) {
        val first = remember { FocusRequester() }
        AlertDialog(
            onDismissRequest = { romDialog = false },
            title = { Text("ROM", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { romDialog = false; onExportRom() },
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth().focusRequester(first).tvFocusGlow(7.dp)
                    ) { Text(tr(R.string.rom_export)) }
                    OutlinedButton(
                        onClick = { romDialog = false; onShareRom() },
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)
                    ) { Text(tr(R.string.rom_share)) }
                }
            },
            confirmButton = { TextButton(onClick = { romDialog = false }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_close)) } }
        )
        LaunchedEffect(Unit) { try { first.requestFocus() } catch (_: Exception) {} }
    }
}

/** Bouton ⋮ (ouvre [GameMenu]). */
@Composable
private fun MoreButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.size(36.dp).tvFocusGlow(6.dp).clip(shape).background(glassColor()).border(glassBorder(), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(IconMore, contentDescription = tr(R.string.more_options), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

// ============================================================ Panneau
@Composable
private fun PanelScreen(vm: AppViewModel, s: UiState) {
    val ctx = LocalContext.current
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val ready = s.connected && !s.busy
    var showRomPicker by remember { mutableStateOf(false) }
    var askMemTest by remember { mutableStateOf(false) }
    if (askMemTest) {
        AlertDialog(
            onDismissRequest = { askMemTest = false },
            title = { Text(tr(R.string.memtest_title)) },
            text = {
                Text(
                    tr(R.string.memtest_text)
                )
            },
            confirmButton = {
                TextButton(onClick = { askMemTest = false; vm.testSaveMemory() }) { Text(tr(R.string.memtest_start)) }
            },
            dismissButton = { TextButton(onClick = { askMemTest = false }) { Text(tr(R.string.common_cancel)) } }
        )
    }
    s.memTestResult?.let { res ->
        AlertDialog(
            onDismissRequest = vm::dismissMemTestResult,
            title = { Text(tr(R.string.memtest_result)) },
            text = { Text(res) },
            confirmButton = { TextButton(onClick = vm::dismissMemTestResult) { Text("OK") } }
        )
    }
    var romToFlash by remember { mutableStateOf<GameEntry?>(null) }


    // --- Blocs de l'écran (réutilisés par la disposition verticale et la disposition paysage)
    // Refonte V1 : sans lecteur -> carte « Connecter votre flasher » ; avec lecteur -> simple rappel
    // (la déconnexion et le firmware sont dans l'en-tête, en haut à droite : bouton ⏏).
    // Refonte V1 : la connexion et la déconnexion se font avec la pastille en haut à droite (prise / ⏏).
    val connection: @Composable () -> Unit = {
        Text(
            if (!s.connected)
                tr(R.string.connect_help)
            else
                tr(R.string.change_cart_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    // Bouton orange DANS la carte (maquette) : télé 50 / texte 17 ; téléphone 54 / texte 16 ; rayon 16.
    val playButton: @Composable () -> Unit = {
        Button(
            onClick = vm::playFromCartridge,
            enabled = ready,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.fillMaxWidth().height(if (landscape) 44.dp else 54.dp).tvFocusGlow(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(tr(R.string.play_from_cart), fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }

    val cartInfo: @Composable (Modifier) -> Unit = { m ->
        CartridgeCard(
            cart = s.cart,
            games = s.games,
            busy = s.busy,
            busyLabel = s.busyLabel,
            progress = s.progress,
            onCancel = vm::cancel,
            origin = s.cartOrigin,
            wide = landscape,
            connected = s.connected,
            play = playButton,
            modifier = m
        )
    }

    val actions: @Composable () -> Unit = {
        val gap = if (landscape) 12.dp else 10.dp
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            // Mêmes actions et mêmes conditions qu'avant, en tuiles 2 × 2 (textes de la maquette)
            val romFlashable = s.cartOrigin != CartOrigin.OFFICIAL && s.cartOrigin != CartOrigin.MAYBE_OFFICIAL
            val romHint = when {
                s.isGbOperator -> tr(R.string.rom_hint_gbo)
                s.cartOrigin == CartOrigin.OFFICIAL -> tr(R.string.rom_hint_official)
                s.cartOrigin == CartOrigin.MAYBE_OFFICIAL -> tr(R.string.rom_hint_not_rewritable)
                else -> tr(R.string.rom_hint_rewritable)
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                ActionTile(IconBackupRom, tr(R.string.action_backup_rom), if (landscape) tr(R.string.action_backup_rom_hint_long) else tr(R.string.action_backup_rom_hint), ready, vm::dumpRom, Modifier.weight(1f).fillMaxHeight(), landscape)
                ActionTile(IconBackupSave, tr(R.string.action_backup_save), tr(R.string.action_backup_save_hint), ready, vm::backupSave, Modifier.weight(1f).fillMaxHeight(), landscape)
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                ActionTile(IconFlashSave, tr(R.string.action_flash_save), if (landscape) tr(R.string.action_flash_save_hint_long) else tr(R.string.action_flash_save_hint), ready, { vm.restoreSave() }, Modifier.weight(1f).fillMaxHeight(), landscape)
                ActionTile(
                    IconFlashRom, tr(R.string.action_flash_rom), romHint,
                    ready && romFlashable && !s.isGbOperator, { showRomPicker = true }, Modifier.weight(1f).fillMaxHeight(), landscape
                )
            }
            if (s.advancedTools) {
                ActionTile(
                    IconMemTest, tr(R.string.memtest_title), tr(R.string.action_memtest_hint),
                    ready, { askMemTest = true }, Modifier.fillMaxWidth(), horizontal = true, hintLines = 1
                )
            }
        }
    }
    val actionsLabel: @Composable () -> Unit = {
        Text(tr(R.string.actions_title), fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp))
    }

    // Refonte V1 : journal en une ligne (dernier message) ; le journal complet s'ouvre dans une fenêtre.
    // La ligne est toujours sélectionnable à la télécommande, même quand les tuiles sont grisées.
    var showJournal by remember { mutableStateOf(false) }
    val journal: @Composable () -> Unit = {
        val shape = RoundedCornerShape(8.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .tvFocusGlow(8.dp)
                .clip(shape)
                .background(glassColor())
                .border(glassBorder(), shape)
                .clickable { showJournal = true }
                .padding(horizontal = if (landscape) 16.dp else 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (landscape) 12.dp else 10.dp)
        ) {
            Box(
                Modifier.size(8.dp).clip(CircleShape).background(
                    if (s.log.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF7BD88F)
                )
            )
            Text(
                s.log.lastOrNull() ?: tr(R.string.log_empty),
                fontSize = if (landscape) 13.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f)
            )
            Text(tr(R.string.log_title), fontSize = if (landscape) 13.sp else 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (showJournal) {
        val closeFocus = remember { FocusRequester() }
        AlertDialog(
            onDismissRequest = { showJournal = false },
            title = { Text(tr(R.string.log_title)) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 360.dp)
                        .verticalScroll(rememberScrollState(), reverseScrolling = true)
                ) {
                    if (s.log.isEmpty()) Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.log.forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showJournal = false },
                    modifier = Modifier.focusRequester(closeFocus).tvFocusPill()
                ) { Text(tr(R.string.common_close)) }
            },
            dismissButton = {
                if (s.log.isNotEmpty()) Row {
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("GB Flash Player Journal", s.log.joinToString("\n")))
                        Toast.makeText(ctx, tr(R.string.log_copied), Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_copy)) }
                    TextButton(onClick = { vm.shareLog() }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_share)) }
                    TextButton(onClick = vm::clearLog, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_clear)) }
                }
            }
        )
        LaunchedEffect(Unit) { try { closeFocus.requestFocus() } catch (_: Exception) {} }
    }

    if (landscape) {
        // Télé / paysage = maquette « Fond 1 » (960 × 540) À LA LETTRE : marges 26 / 32, écart 24 ;
        // à gauche une carte de 300 de large (option 2 validée : grande jaquette carrée, infos condensées, Jouer) ; à droite en-tête,
        // « Actions », tuiles 2 × 2 (écart 12) et journal. Sur un écran moins haut que la télé, tout est réduit
        // à l'échelle (polices comprises), jusqu'à 72 %, pour garder exactement les mêmes proportions.
        // Télécommande : quand la sélection revient à gauche, la colonne de droite remonte tout en haut.
        val rightScroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val k = ((maxHeight.value - 38f) / 442f).coerceIn(0.72f, 1f)
            val d = androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density * k, d.fontScale)
            ) {
                Row(
                    Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 26.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Box(
                        Modifier.width(300.dp).fillMaxHeight()
                            .onFocusChanged { if (it.hasFocus) scope.launch { rightScroll.animateScrollTo(0) } }
                    ) { cartInfo(if (s.connected || s.cart != null) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) }
                    // Télé : panneau de droite FIXE (pas de défilement), tout tient dans l'écran, rien ne bouge avec les flèches.
                    // Téléphone en paysage : même réduit à 72 %, l'ensemble (avec « Tester la mémoire ») est plus haut que
                    // l'écran ; la dernière tuile était écrasée et le journal invisible → la colonne défile au doigt.
                    val tvPanel = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctx) }
                    Column(
                        if (tvPanel) Modifier.weight(1f).fillMaxHeight()
                        else Modifier.weight(1f).fillMaxHeight().haloRoom(16.dp, 0.dp)
                            .softEdges(rightScroll.canScrollBackward, rightScroll.canScrollForward)
                            .verticalScroll(rightScroll).padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PanelHeader(s.connected, s.deviceLabel, s.busy, vm::disconnect, vm::requestConnect, wide = true)
                        actionsLabel(); actions(); journal()
                    }
                }
            }
        }
    } else {
        // Téléphone = maquette « Main » (390 × 844) : marges 20 / 16, écart 14.
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PanelHeader(s.connected, s.deviceLabel, s.busy, vm::disconnect, vm::requestConnect)
            cartInfo(Modifier.fillMaxWidth())
            actionsLabel(); actions(); journal()
        }
    }

    // --- Dialogues
    // Choix OBLIGATOIRE du type de cartouche avant chaque connexion (protège les cartouches : tension, protocole)
    if (s.askCartType) {
        AlertDialog(
            onDismissRequest = vm::cancelConnect,
            title = { Text(tr(R.string.which_cart_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr(R.string.which_cart_text),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    CartMode.entries.forEach { m ->
                        Button(
                            onClick = { vm.connectAs(m) },
                            modifier = Modifier.fillMaxWidth().tvFocusPill()
                        ) { Text(m.uiLabel + if (m == CartMode.AGB) tr(R.string.volt_33) else "") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = vm::cancelConnect, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_cancel)) }
            }
        )
    }
    if (showRomPicker) {
        RomPickerDialog(
            games = s.games,
            gba = s.mode == CartMode.AGB,
            onPick = { romToFlash = it; showRomPicker = false },
            onDismiss = { showRomPicker = false }
        )
    }
    romToFlash?.let { g ->
        AlertDialog(
            onDismissRequest = { romToFlash = null },
            title = { Text(tr(R.string.flash_rom_title)) },
            text = {
                Text(
                    tr(R.string.flash_rom_text, g.rom.name)
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.flashRom(g); romToFlash = null }) { Text(tr(R.string.flash_confirm)) }
            },
            dismissButton = { TextButton(onClick = { romToFlash = null }) { Text(tr(R.string.common_cancel)) } }
        )
    }
    s.saveConflict?.let { c ->
        AlertDialog(
            onDismissRequest = vm::dismissConflict,
            title = { Text(tr(R.string.conflict_title)) },
            text = {
                Text(
                    tr(R.string.conflict_text, c.romName, c.localSize, c.localDate, c.cartSize)
                )
            },
            confirmButton = {
                TextButton(onClick = vm::resolveConflictUseCart) { Text(tr(R.string.conflict_use_cart)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = vm::resolveConflictKeepLocal) { Text(tr(R.string.conflict_keep_local)) }
                    TextButton(onClick = vm::dismissConflict) { Text(tr(R.string.common_cancel)) }
                }
            }
        )
    }
}

/** Recherche dans la bibliothèque et choix de la ROM à flasher. */
@Composable
private fun RomPickerDialog(
    games: List<GameEntry>,
    gba: Boolean,
    onPick: (GameEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    // Seules les ROM du type de cartouche sélectionné (GB/GBC ou GBA)
    val names = remember(games, gba) {
        games.filter { it.rom.extension.equals("gba", true) == gba }
            .map { it to BoxArt.displayName(ctx, it.rom, it.name) }
    }
    val shown = names.filter {
        query.isBlank() ||
                it.second.contains(query, ignoreCase = true) ||
                it.first.rom.name.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.pick_rom_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(tr(R.string.search_library)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())
                ) {
                    if (shown.isEmpty()) {
                        Text(
                            if (names.isEmpty()) tr(R.string.pick_rom_none_type) else tr(R.string.no_result),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    shown.forEach { (g, title) ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onPick(g) }.padding(vertical = 8.dp)
                        ) {
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${g.rom.name} • " + tr(R.string.size_kb, g.rom.length() / 1024),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GbaSavePicker(current: GbaSave, enabled: Boolean, onSelect: (GbaSave) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { if (enabled) open = it }) {
        OutlinedTextField(
            value = current.uiLabel + if (!current.readable) tr(R.string.soon) else "",
            onValueChange = {},
            readOnly = true,
            label = { Text(tr(R.string.gba_save_type)) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            GbaSave.entries.filter { it != GbaSave.NONE }.forEach {
                DropdownMenuItem(
                    text = { Text(it.uiLabel + if (!it.readable) tr(R.string.soon) else "") },
                    onClick = { onSelect(it); open = false }
                )
            }
        }
    }
}

/**
 * Opération en cours (copie, écriture, flash…) : fenêtre impossible à fermer par erreur (ni Retour, ni toucher
 * à côté), avec la barre de progression et l'avertissement. Apparaît après 0,5 s pour ne pas clignoter sur les
 * opérations très courtes. L'écran reste allumé tant qu'elle est ouverte (la veille peut couper l'USB).
 */
@Composable
private fun BusyDialog(busy: Boolean, label: String, progress: Float, onCancel: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (busy) { kotlinx.coroutines.delay(500); visible = true } else visible = false
    }
    if (!busy || !visible) return
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    AlertDialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = { Text(label.ifBlank { tr(R.string.op_in_progress) }, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (progress < 0f) {
                    // durée inconnue (ex. effacement de la puce) : barre indéterminée
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text("${(progress.coerceIn(0f, 1f) * 100).toInt()} %", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    tr(R.string.op_warning),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(10.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_cancel)) }
        }
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CartridgeCard(
    cart: CartInfo?,
    games: List<GameEntry> = emptyList(),
    busy: Boolean = false,
    busyLabel: String = "",
    progress: Float = 0f,
    onCancel: () -> Unit = {},
    origin: CartOrigin = CartOrigin.UNKNOWN,
    wide: Boolean = false,
    connected: Boolean = false,
    play: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val sha1 = cart?.headerSha1.orEmpty()
    val isGba = cart?.mode == CartMode.AGB
    val dbEntry = remember(sha1, isGba) {
        if (sha1.isBlank()) null else BoxArt.lookupBySha1(ctx, sha1, isGba)
    }
    var customTick by remember { mutableStateOf(0) }
    val custom = remember(sha1, customTick) {
        if (sha1.isBlank()) null else CustomMeta.get(ctx, sha1)
    }
    var cover by remember(sha1, customTick) {
        mutableStateOf(
            CustomMeta.imageFile(ctx, sha1)
                ?: if (sha1.isBlank()) null else BoxArt.cachedPathBySha1(ctx, sha1)
        )
    }
    val niceName = remember(dbEntry, custom, cart?.title) {
        custom?.name?.takeIf { it.isNotBlank() }
            ?: dbEntry?.displayName?.takeIf { it.isNotBlank() }
            ?: cart?.title?.ifBlank { null }
            ?: tr(R.string.untitled)
    }
    val region = dbEntry?.region?.takeIf { it.isNotBlank() }
    val unofficial = dbEntry == null && sha1.isNotBlank()
    var showEdit by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var editRegion by remember { mutableStateOf("") }
    val pickImage = rememberCoverPicker { uri ->
        if (sha1.isNotBlank()) {
            if (CustomMeta.setImage(ctx, sha1, uri) == null)
                Toast.makeText(ctx, tr(R.string.image_unreadable), Toast.LENGTH_LONG).show()
            customTick++
        }
    }
    LaunchedEffect(sha1, customTick) {
        if (cover == null && sha1.isNotBlank() && custom?.imageFile == null) {
            cover = BoxArt.getOrFetchBySha1(ctx, sha1, isGba)
        }
    }

    // Maquette validée À LA LETTRE.
    // Télé / paysage (maquette « Accueil option 2 » validée) : carte 300 de large, rayon 26, marge 14, écart 10 ;
    //   jaquette CARRÉE sur toute la largeur (rayon 18) ; titre 20 sur une ligne + « Insérée » 9 ; type 12 ;
    //   pastilles 11 sur une ligne ; bouton Jouer 44.
    // Téléphone (Main) : rayon 24, marge 16, écart 14 ; jaquette carrée 96 (rayon 18) à gauche du texte
    //   (10 / 21 / 12, pastilles 11) ; bouton Jouer en dessous.
    val coverShape = RoundedCornerShape(9.dp)
    val coverBox: @Composable (Modifier) -> Unit = { m ->
        Box(
            m.clip(coverShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                .border(androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)), coverShape),
            contentAlignment = Alignment.Center
        ) {
            val file = cover
            if (cart != null && file != null) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(file).crossfade(true).build(),
                    contentDescription = niceName,
                    // Jaquette carrée qui remplit exactement l'encart carré
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                NoCoverArt(if (cart != null) niceName else null, Modifier.fillMaxSize(), gba = isGba)
            }
        }
    }
    val cardShape = RoundedCornerShape(if (wide) 13.dp else 12.dp)
    Column(
        // Pas de .clip() : il coupait le halo du bouton Jouer
        modifier.background(glassColor(), cardShape).border(glassBorder(), cardShape)
            .padding(if (wide) 14.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (wide) 10.dp else 14.dp)
    ) {
        if (cart == null) {
            // Pas de cartouche : même carte, même place ; le texte explique quoi faire
            val hint = if (!connected)
                tr(R.string.connect_help)
            else tr(R.string.no_cart_identified)
            val texts: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!wide) Text(tr(R.string.cartridge), fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text(if (connected) tr(R.string.no_cartridge) else tr(R.string.no_reader), fontSize = if (wide) 20.sp else 21.sp,
                        lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(hint, fontSize = if (wide) 11.sp else 12.sp, lineHeight = if (wide) 14.sp else 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // Aucun lecteur branché : pas d'encart de jaquette ni de bouton Jouer, juste « Aucun lecteur » et l'aide ;
            // la carte se réduit à son texte. La jaquette s'affiche dès que le lecteur est connecté.
            if (!connected) texts()
            else {
                if (wide) { coverBox(Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(1f)); texts() }
                else Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    coverBox(Modifier.size(96.dp)); Box(Modifier.weight(1f)) { texts() }
                }
                play()
            }
        } else {
            val typeLabel = when {
                cart.mode == CartMode.AGB -> "Game Boy Advance"
                cart.cgb -> "Game Boy Color"
                else -> "Game Boy"
            }
            val editMod = if (unofficial) Modifier.clickable {
                editName = niceName
                editRegion = custom?.region.orEmpty()
                showEdit = true
            } else Modifier
            val titleBlock: @Composable () -> Unit = {
                if (wide) {
                    // Option 2 : titre 20 sur une ligne, « Insérée » à côté ; type 12 en dessous
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(niceName, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).then(editMod))
                            Text(tr(R.string.cart_inserted_short), fontFamily = PixelFont, fontSize = 9.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        }
                        Text("$typeLabel · ${mapperLabel(cart.mapperName)}", fontSize = 12.sp, lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr(R.string.cart_inserted), fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text(niceName, fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = editMod)
                    Text("$typeLabel · ${mapperLabel(cart.mapperName)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            val saveLabel = when {
                cart.mode == CartMode.AGB && cart.gbaSave != GbaSave.NONE -> cart.gbaSave.uiLabel
                cart.saveSize >= 1024 -> tr(R.string.size_kb, cart.saveSize / 1024)
                cart.saveSize > 0 -> tr(R.string.size_bytes, cart.saveSize)
                else -> tr(R.string.no_save)
            }
            val cartRomLabel = if (cart.romSize <= 0) "?" else sizeLabel(cart.romSize.toLong())
            val shownRegion = region ?: custom?.region?.takeIf { it.isNotBlank() }
            val chips: @Composable () -> Unit = {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(if (wide) 5.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(if (wide) 5.dp else 6.dp),
                    modifier = if (wide) Modifier.padding(horizontal = 2.dp) else Modifier
                ) {
                    MockChip("ROM $cartRomLabel", wide)
                    // « Pas de save » : même condition que la dernière branche du when de saveLabel ci-dessus
                    val noSave = !(cart.mode == CartMode.AGB && cart.gbaSave != GbaSave.NONE) && cart.saveSize <= 0
                    MockChip(if (noSave) saveLabel else "Save $saveLabel", wide)
                    if (shownRegion != null) MockChip(shownRegion, wide)
                    when (origin) {
                        CartOrigin.OFFICIAL -> MockChip(tr(R.string.origin_official), wide, Color(0xFF7BD88F), IconCheck)
                        CartOrigin.MAYBE_OFFICIAL -> MockChip(tr(R.string.origin_maybe), wide)
                        CartOrigin.FLASH -> MockChip(tr(R.string.origin_unofficial), wide, MaterialTheme.colorScheme.primary, IconWarning)
                        CartOrigin.UNKNOWN -> {}
                    }
                    if (!cart.headerOk) MockChip(tr(R.string.header_invalid), wide, MaterialTheme.colorScheme.error, IconWarning)
                }
            }
            if (wide) {
                // weight(fill = false) : sur un écran bas, la jaquette rétrécit (toujours carrée) au lieu de pousser Jouer dehors
                Box(Modifier.fillMaxWidth().weight(1f, fill = false), contentAlignment = Alignment.TopCenter) {
                    coverBox(Modifier.aspectRatio(1f))
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { titleBlock(); chips() }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    coverBox(Modifier.size(96.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { titleBlock(); chips() }
                }
            }
            play()
        }
    }
    if (showEdit && sha1.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text(tr(R.string.customize_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr(R.string.customize_hint_long),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        singleLine = true,
                        label = { Text(tr(R.string.display_name)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editRegion,
                        onValueChange = { editRegion = it },
                        singleLine = true,
                        label = { Text(tr(R.string.region)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { pickImage() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr(R.string.choose_cover)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    CustomMeta.setNameAndRegion(ctx, sha1, editName, editRegion)
                    customTick++
                    showEdit = false
                }) { Text(tr(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEdit = false }) { Text(tr(R.string.common_cancel)) }
            }
        )
    }
}

// ============================================================ Bibliothèque
@Composable
private fun LibraryScreen(vm: AppViewModel, games: List<GameEntry>, onPlay: (File) -> Unit, onOpenMusic: (GameEntry) -> Unit = {}) {
    val ctx = LocalContext.current
    // Save sans jeu évident (nom ne correspondant à aucune ROM) : on demande à quel jeu l'attribuer
    var pendingSave by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    // Jeu dont on gère les sauvegardes (dialogue) / jeu ciblé par « Importer une save »
    var savesFor by remember { mutableStateOf<String?>(null) }
    var importTarget by remember { mutableStateOf<GameEntry?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val name = displayNameOf(ctx, uri, "import.gb")
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in Library.SAVE_EXTS) {
            // Une save : rattachée automatiquement au jeu qui porte le même nom
            val match = vm.library.matchGameForSave(name, games)
            if (match != null) vm.importSaveFor(match, uri, name) else pendingSave = uri to name
        } else {
            vm.importRom(uri, name)
        }
    }
    val saveImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val g = importTarget; importTarget = null
        if (uri != null && g != null) vm.importSaveFor(g, uri, displayNameOf(ctx, uri, "save.sav"))
    }
    var pendingExport by remember { mutableStateOf<File?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = pendingExport; pendingExport = null
        if (uri != null && f != null) vm.export(f, uri)
    }
    var toDelete by remember { mutableStateOf<GameEntry?>(null) }
    // Affichage de la bibliothèque : grille de jaquettes (défaut) ou liste compacte — mémorisé
    val viewPrefs = remember { ctx.getSharedPreferences("library_view", Context.MODE_PRIVATE) }
    // 3 affichages : 0 = grille, 1 = liste, 2 = bande (style Switch) ; le bouton passe de l'un à l'autre
    var viewMode by remember { mutableStateOf(viewPrefs.getInt("mode", if (viewPrefs.getBoolean("list", false)) 1 else 0)) }
    val listMode = viewMode == 1
    fun toggleView() { viewMode = (viewMode + 1) % 3; viewPrefs.edit().putInt("mode", viewMode).apply() }
    // Fiche d'un jeu ouverte depuis la bande
    var sheetFor by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSheet by rememberSaveable { mutableStateOf<String?>(null) }
    // Favoris (filtre « Favoris » de la maquette) : noms des jeux, mémorisés sur l'appareil
    var favorites by remember { mutableStateOf(viewPrefs.getStringSet("favoris", emptySet())!!.toSet()) }
    fun toggleFavorite(name: String) {
        favorites = if (name in favorites) favorites - name else favorites + name
        viewPrefs.edit().putStringSet("favoris", favorites).apply()
    }

    // Refonte V1 (maquette) : recherche + filtres par console ; mêmes fonctions qu'avant (Importer, grille / liste)
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Tous") }
    var libSearching by rememberSaveable { mutableStateOf(false) }
    // Noms affichés calculés EN ARRIÈRE-PLAN (lecture de la base : sinon l'écran se fige)
    val names by produceState(initialValue = emptyMap<String, String>(), games) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            games.associate { it.name to BoxArt.displayName(ctx, it.rom, it.name) }
        }
    }
    val shown = remember(games, names, query, filter, favorites) {
        games.filter { g ->
            val ext = g.rom.extension.lowercase()
            val okFilter = when (filter) {
                "GB" -> ext == "gb"; "GBC" -> ext == "gbc"; "GBA" -> ext == "gba"; "Favoris" -> g.name in favorites; else -> true
            }
            okFilter && (query.isBlank() || (names[g.name] ?: g.name).contains(query, ignoreCase = true) ||
                g.name.contains(query, ignoreCase = true))
        }
    }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // Valeurs EXACTES des maquettes : téléphone « Bibliothèque » (390 × 844), paysage « Paysage_Bibliotheque » (844 × 390)
    // Le clavier ne s'ouvre qu'en appuyant sur OK / en touchant le champ (pas en passant dessus)
    val searchField: @Composable (Modifier) -> Unit = { m -> SearchBox(query, { query = it }, isLandscape, m) }
    val filters: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Tous", "GB", "GBC", "GBA", "Favoris").forEach { f -> FilterPill(filterLabel(f), filter == f, small = isLandscape) { filter = f } }
        }
    }
    // Carré « verre » de la maquette (affichage grille / liste) ; le même pour « Importer » (+), qui n'est pas sur la
    // maquette mais doit rester accessible.
    val viewFocus = remember { FocusRequester() }
    var refocusView by remember { mutableStateOf(false) }
    LaunchedEffect(viewMode) {
        if (refocusView) { refocusView = false; kotlinx.coroutines.delay(60); try { viewFocus.requestFocus() } catch (_: Exception) {} }
    }
    val squareButton: @Composable (Modifier, ImageVector?, String, String?, () -> Unit) -> Unit = { mod, icon, desc, label, onClick ->
        val shape = RoundedCornerShape(6.dp)
        val size = if (isLandscape) 38.dp else 44.dp
        Box(
            mod.size(size).tvFocusGlow(6.dp).clip(shape).background(glassColor()).border(glassBorder(), shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) Icon(icon, contentDescription = desc, tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(if (isLandscape) 18.dp else 20.dp))
            else Text(label ?: "", fontSize = 22.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    val viewButton: @Composable () -> Unit = {
        // L'icône montre l'affichage SUIVANT (grille → liste → bande → grille)
        when (viewMode) {
            0 -> squareButton(Modifier.focusRequester(viewFocus), IconList, tr(R.string.view_list), null) { refocusView = true; toggleView() }
            1 -> squareButton(Modifier.focusRequester(viewFocus), IconBand, tr(R.string.view_shelf), null) { refocusView = true; toggleView() }
            else -> squareButton(Modifier.focusRequester(viewFocus), IconGrid, tr(R.string.view_grid), null) { refocusView = true; toggleView() }
        }
    }
    val importButton: @Composable () -> Unit = {
        squareButton(Modifier, null, tr(R.string.import_action), "+") { importer.launch(arrayOf("*/*")) }
    }

    val sheetGame = games.firstOrNull { it.name == sheetFor }
    if (sheetGame != null) {
        GameSheet(
            entry = sheetGame,
            favorite = sheetGame.name in favorites,
            onPlay = { onPlay(sheetGame.rom) },
            onSaves = { savesFor = sheetGame.name },
            onMusic = if (fr.alanpradet.gbflashplayer.music.MusicLibrary.supported(sheetGame)) ({ onOpenMusic(sheetGame) }) else null,
            onExportRom = { pendingExport = sheetGame.rom; exporter.launch(sheetGame.rom.name) },
            onShareRom = { vm.share(sheetGame.rom) },
            onToggleFavorite = { toggleFavorite(sheetGame.name) },
            onDelete = { toDelete = sheetGame },
            onBack = { lastSheet = sheetFor; sheetFor = null }
        )
    } else if (viewMode == 2 && games.isNotEmpty()) {
        // Bande (maquette) : en-tête simple (titre, nombre de jeux, bouton d'affichage), jeu sélectionné en grand
        GameBand(
            games = shown.ifEmpty { games },
            header = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(tr(R.string.tab_library), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(tr(R.string.games_count, games.size), fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    val shape = RoundedCornerShape(6.dp)
                    // même bouton carré à icône que les autres affichages (icône = affichage suivant : grille)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.size(if (isLandscape) 38.dp else 40.dp).focusRequester(viewFocus).tvFocusGlow(shape).clip(shape)
                            .background(glassColor()).border(glassBorder(), shape).clickable { refocusView = true; toggleView() },
                        contentAlignment = Alignment.Center
                    ) { Icon(IconGrid, contentDescription = tr(R.string.view_grid), tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(if (isLandscape) 18.dp else 20.dp)) }
                    // « + » Importer, comme dans la grille et la liste
                    importButton()
                    }
                    LocalTvPlayer.current?.invoke(Modifier.width(290.dp))
                }
            },
            info = { g ->
                val ctx2 = LocalContext.current
                remember(g.rom.absolutePath) {
                    val rom = sizeLabel(g.rom.length())
                    val save = if (g.save.exists()) tr(R.string.save_kb, maxOf(1, ((g.save.length() + 1023) / 1024).toInt())) else tr(R.string.no_save)
                    val sha = BoxArt.headerSha1(g.rom).orEmpty()
                    val reg = if (sha.isBlank()) null else BoxArt.lookupBySha1(ctx2, sha, g.rom.extension.equals("gba", true))?.region?.takeIf { it.isNotBlank() }
                    listOfNotNull("ROM $rom", save, reg).joinToString(" · ")
                }
            },
            focusName = lastSheet,
            onFocused = { lastSheet = null },
            onOpen = { sheetFor = it.name }
        )
    } else
    Column(
        // Pas de marge en bas : la liste défile jusqu'à la barre du bas (sinon une bande noire masque le dernier jeu)
        Modifier.fillMaxSize().padding(
            start = if (isLandscape) 24.dp else 16.dp, end = if (isLandscape) 24.dp else 16.dp,
            top = if (isLandscape) 12.dp else 20.dp
        )
    ) {
        val landscape = isLandscape
        val tvLib = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctx) }
        // maquette V3 : même espace au-dessus et au-dessous des filtres (télé 18, téléphone paysage 10, portrait 14)
        val libGap = if (!landscape) 14.dp else if (tvLib) 18.dp else 10.dp
        if (landscape) {
            // Paysage / télé (maquette) : titre 20, « N jeux » 10, recherche, affichage ; filtres en dessous ; écarts 10
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(tr(R.string.tab_library), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(tr(R.string.games_count, games.size), fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                searchField(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { viewButton(); importButton() }
                LocalTvPlayer.current?.invoke(Modifier.width(290.dp))
            }
            Spacer(Modifier.height(libGap))
            Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp)) { filters() }
        } else {
            // Téléphone (maquette V3) : titre 22 et « N jeux » dessous ; loupe 44 (ouvre le champ), affichage, « + » ;
            // filtres ; écarts 14
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr(R.string.tab_library), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(tr(R.string.games_count, games.size), fontFamily = PixelFont, fontSize = 10.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
                squareButton(Modifier, IconSearch, tr(R.string.search_game), null) { libSearching = !libSearching || query.isNotEmpty(); if (!libSearching) query = "" }
                viewButton()
                importButton()
            }
            if (libSearching || query.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SearchBox(query, { query = it }, false, Modifier.fillMaxWidth(), autoEdit = query.isEmpty())
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp)) { filters() }
        }
        if (games.isEmpty()) {
            Text(
                tr(R.string.library_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (shown.isEmpty()) {
            Text(tr(R.string.search_no_match), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (listMode) {
            // Maquette « liste V3 » : 2 colonnes en télé et en paysage, 1 en portrait
            val libList = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            LazyVerticalGrid(
                state = libList,
                columns = GridCells.Fixed(if (landscape) 2 else 1),
                verticalArrangement = Arrangement.spacedBy(if (tvLib) 12.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(if (tvLib) 12.dp else 10.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = libGap, bottom = 8.dp),
                modifier = Modifier.fillMaxSize().haloRoom(16.dp, 0.dp).softEdges(libList.canScrollBackward, libList.canScrollForward)
            ) {
                items(shown.size, key = { shown[it].name }) { i ->
                    val g = shown[i]
                    GameListRow(
                        entry = g,
                        onPlay = { onPlay(g.rom) },
                        onOpenSaves = { savesFor = g.name },
                        onExportRom = { pendingExport = g.rom; exporter.launch(g.rom.name) },
                        onShareRom = { vm.share(g.rom) },
                        onDelete = { toDelete = g },
                        favorite = g.name in favorites,
                        onToggleFavorite = { toggleFavorite(g.name) }
                    )
                }
            }
        } else {
            // Maquette « Bibliothèque V3 » : plus que les jaquettes ; OK / toucher ouvre la fiche du jeu (comme la bande).
            // Télé 6 par ligne (écart 18), téléphone paysage 7 (écart 12), portrait 3 (écart 12).
            val wLib = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
            val libGrid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            val gridFocus = remember { FocusRequester() }
            val back = shown.indexOfFirst { it.name == lastSheet }
            LaunchedEffect(lastSheet) {
                if (back >= 0) {
                    libGrid.scrollToItem(back)
                    kotlinx.coroutines.delay(80)
                    try { gridFocus.requestFocus() } catch (_: Exception) {}
                    lastSheet = null
                }
            }
            LazyVerticalGrid(
                state = libGrid,
                columns = if (landscape) { if (tvLib) GridCells.Fixed(6) else GridCells.Fixed(7) }
                    else if (wLib < 600) GridCells.Fixed(3) else GridCells.Adaptive(minSize = 130.dp),
                verticalArrangement = Arrangement.spacedBy(if (tvLib) 18.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(if (tvLib) 18.dp else 12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = libGap, bottom = 8.dp),
                modifier = Modifier.fillMaxSize().haloRoom(16.dp, 0.dp).softEdges(libGrid.canScrollBackward, libGrid.canScrollForward)
            ) {
                items(shown.size, key = { shown[it].name }) { i ->
                    val g = shown[i]
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        Modifier.aspectRatio(1f).then(if (i == back) Modifier.focusRequester(gridFocus) else Modifier)
                            .tvFocusGlow(shape).clip(shape).clickable { sheetFor = g.name }
                    ) { GameCoverBox(g, rememberGameTitle(g), Modifier.fillMaxSize()) }
                }
            }
        }
    }
    savesFor?.let { gameName ->
        val g = games.firstOrNull { it.name == gameName }
        LaunchedEffect(g == null) { if (g == null) savesFor = null }
        if (g != null) {
            SavesDialog(
                vm = vm,
                entry = g,
                onClose = { savesFor = null },
                onImport = { importTarget = g; saveImporter.launch(arrayOf("*/*")) },
                onExport = { slot -> pendingExport = slot.file; exporter.launch("${g.name} - ${slot.name}.srm") },
                onShare = { slot -> vm.share(slot.file, "${g.name} - ${slot.name}.srm") }
            )
        }
    }
    pendingSave?.let { (uri, name) ->
        AlertDialog(
            onDismissRequest = { pendingSave = null },
            title = { Text(tr(R.string.which_game_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        tr(R.string.which_game_text, name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    if (games.isEmpty()) Text(tr(R.string.library_no_rom))
                    games.forEach { g ->
                        TextButton(
                            onClick = { vm.importSaveFor(g, uri, name); pendingSave = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(g.name, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingSave = null }) { Text(tr(R.string.common_cancel)) } }
        )
    }
    toDelete?.let { g ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr(R.string.delete_q)) },
            text = { Text(tr(R.string.delete_game_text, g.name)) },
            confirmButton = {
                TextButton(onClick = { vm.delete(g); toDelete = null }) { Text(tr(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text(tr(R.string.common_cancel)) }
            }
        )
    }
}

private fun displayNameOf(ctx: Context, uri: Uri, fallback: String): String =
    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (c.moveToFirst() && i >= 0) c.getString(i) else null
    } ?: fallback

private fun saveInfo(slot: SaveSlot): String {
    if (!slot.exists) return tr(R.string.slot_empty)
    val ko = (slot.file.length() + 1023) / 1024
    val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(slot.file.lastModified()))
    return tr(R.string.slot_info, ko, date)
}

/** Liste des sauvegardes d'un jeu : choisir, importer, nouvelle partie, renommer, exporter, supprimer. */
@Composable
private fun SavesDialog(
    vm: AppViewModel,
    entry: GameEntry,
    onClose: () -> Unit,
    onImport: () -> Unit,
    onExport: (SaveSlot) -> Unit,
    onShare: (SaveSlot) -> Unit
) {
    var tick by remember { mutableStateOf(0) }
    val slots = remember(entry, tick) { vm.library.saveSlots(entry.rom) }
    var renaming by remember { mutableStateOf<SaveSlot?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<SaveSlot?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr(R.string.saves_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tr(R.string.saves_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                slots.forEach { slot ->
                    var menu by remember(slot.name) { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .weight(1f)
                            .tvFocusGlow(5.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .clickable { vm.selectSave(entry, slot.name); tick++ },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = slot.active, onClick = null)
                        Column(Modifier.weight(1f)) {
                            Text(
                                slot.name,
                                fontWeight = if (slot.active) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                saveInfo(slot),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                        if (slot.exists) {
                            Box(Modifier.padding(start = 6.dp)) {
                                MoreButton { menu = true }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text(tr(R.string.common_rename)) }, onClick = {
                                        menu = false; renameText = slot.name; renaming = slot
                                    })
                                    DropdownMenuItem(text = { Text(tr(R.string.common_export)) }, onClick = {
                                        menu = false; onExport(slot)
                                    })
                                    DropdownMenuItem(text = { Text(tr(R.string.common_share)) }, onClick = {
                                        menu = false; onShare(slot)
                                    })
                                    DropdownMenuItem(
                                        text = { Text(tr(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
                                        onClick = { menu = false; deleting = slot }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onImport, shape = RoundedCornerShape(7.dp), modifier = Modifier.tvFocusGlow(7.dp).fillMaxWidth()) { Text(tr(R.string.import_save)) }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { vm.newSave(entry); tick++ },
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)
                ) { Text(tr(R.string.new_game_empty)) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr(R.string.common_close)) } }
    )

    renaming?.let { slot ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(tr(R.string.rename_save)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text(tr(R.string.name)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameSave(entry, slot.name, renameText); renaming = null; tick++
                }) { Text(tr(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr(R.string.common_cancel)) } }
        )
    }
    deleting?.let { slot ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr(R.string.delete_save_q)) },
            text = { Text(tr(R.string.delete_save_text, slot.name)) },
            confirmButton = {
                TextButton(onClick = { vm.deleteSave(entry, slot.name); deleting = null; tick++ }) { Text(tr(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr(R.string.common_cancel)) } }
        )
    }
}

@Composable
private fun SettingsScreen(vm: AppViewModel, theme: AppTheme) {
    val ctx = LocalContext.current
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        status = tr(R.string.export_running)
        Thread {
            val r = Backup.exportTo(ctx, uri)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = false
                status = r.fold(
                    onSuccess = { n -> tr(R.string.export_done, n) },
                    onFailure = { e -> tr(R.string.export_failed, e.message) }
                )
            }
        }.start()
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        status = tr(R.string.import_running)
        Thread {
            val r = Backup.importFrom(ctx, uri)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = false
                vm.refreshLibrary()
                status = r.fold(
                    onSuccess = { n -> tr(R.string.import_done, n) },
                    onFailure = { e -> tr(R.string.import_failed, e.message) }
                )
            }
        }.start()
    }

    // Refonte V1 : sections en cartes « verre » ; paysage / télé = 2 colonnes (réglages | à propos)
    val landscapeSettings = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val adv by vm.ui.collectAsStateWithLifecycle()
    val backupSection: @Composable () -> Unit = {
        SettingsCard(tr(R.string.settings_backup)) {
            Text(
                tr(R.string.settings_backup_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                            .format(java.util.Date())
                        exportLauncher.launch("GBFlashPlayer_backup_$stamp.zip")
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(7.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).tvFocusGlow(7.dp)
                ) { Text(tr(R.string.export_zip), textAlign = TextAlign.Center) }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    enabled = !busy,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).tvFocusGlow(7.dp)
                ) { Text(tr(R.string.restore_zip), textAlign = TextAlign.Center) }
            }
            status?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    // [GB Flash Player] Langue de l'interface (voir i18n/Lang.kt) : l'écran est recréé pour s'afficher dans la langue choisie
    var langChoice by remember { mutableStateOf(fr.alanpradet.gbflashplayer.i18n.Lang.choice(ctx)) }
    val languageSection: @Composable () -> Unit = {
        SettingsCard(tr(R.string.settings_language)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    fr.alanpradet.gbflashplayer.i18n.Lang.AUTO to tr(R.string.language_auto),
                    fr.alanpradet.gbflashplayer.i18n.Lang.FRENCH to "Français",
                    fr.alanpradet.gbflashplayer.i18n.Lang.ENGLISH to "English",
                ).forEach { (choice, label) ->
                    val sel = langChoice == choice
                    val shape = RoundedCornerShape(7.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .tvFocusGlow(7.dp)
                            .clip(shape)
                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                androidx.compose.foundation.BorderStroke(
                                    if (sel) 2.dp else 1.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ), shape
                            )
                            .clickable {
                                if (!sel) {
                                    langChoice = choice
                                    fr.alanpradet.gbflashplayer.i18n.Lang.setChoice(ctx, choice)
                                    (ctx as? android.app.Activity)?.recreate()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (if (sel) "✓ " else "") + label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Text(
                tr(R.string.language_auto_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    val themeSection: @Composable () -> Unit = {
        SettingsCard(tr(R.string.settings_theme)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val option: @Composable (AppTheme, Modifier) -> Unit = { t, modifier ->
                    val sel = theme == t
                    val shape = RoundedCornerShape(7.dp)
                    Box(
                        modifier
                            .heightIn(min = 46.dp)
                            .tvFocusGlow(7.dp)
                            .clip(shape)
                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                androidx.compose.foundation.BorderStroke(
                                    if (sel) 2.dp else 1.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ), shape
                            )
                            .clickable { vm.setTheme(t) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (if (sel) "✓ " else "") + t.label, textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (maxWidth < 360.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTheme.entries.forEach { option(it, Modifier.fillMaxWidth()) }
                    }
                } else {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppTheme.entries.forEach { option(it, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
        }
    }
    val wallpaperSel by vm.wallpaper.collectAsStateWithLifecycle()
    val wallpaperSection: @Composable () -> Unit = {
        SettingsCard(tr(R.string.settings_wallpaper)) {
            Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WALLPAPERS.forEachIndexed { i, (res, nameRes) ->
                    val name = tr(nameRes)
                    val sel = wallpaperSel == i
                    val shape = RoundedCornerShape(6.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        androidx.compose.foundation.Image(
                            wallpaperPainter(res), contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 120.dp, height = 68.dp)
                                .tvFocusGlow(6.dp)
                                .clip(shape)
                                .border(
                                    androidx.compose.foundation.BorderStroke(
                                        if (sel) 3.dp else 1.dp,
                                        if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    ), shape
                                )
                                .clickable { vm.setWallpaper(i) }
                        )
                        Text(
                            (if (sel) "✓ " else "") + name, fontSize = 11.sp, maxLines = 1,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 120.dp), overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
    val wallpaperBlurSel by vm.wallpaperBlur.collectAsStateWithLifecycle()
    val wallpaperBlurSection: @Composable () -> Unit = {
        SettingsCard(tr(R.string.settings_wallpaper_blur)) {
            Text(
                tr(R.string.settings_wallpaper_blur_text), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.haloRoom().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.blur_none, R.string.blur_light, R.string.blur_strong).forEachIndexed { i, nameRes ->
                    val sel = wallpaperBlurSel == i
                    val shape = RoundedCornerShape(7.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .tvFocusGlow(7.dp)
                            .clip(shape)
                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                androidx.compose.foundation.BorderStroke(
                                    if (sel) 2.dp else 1.dp,
                                    if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ), shape
                            )
                            .clickable { vm.setWallpaperBlur(i) }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (if (sel) "✓ " else "") + tr(nameRes), textAlign = TextAlign.Center, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
    val advancedSection: @Composable () -> Unit = {
        // [GB Flash Player] Outils avancés (suggestion testeur) : le test mémoire n'encombre pas l'écran principal
        SettingsCard(tr(R.string.settings_advanced)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .tvFocusGlow(RoundedCornerShape(3.dp))
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { vm.setAdvancedTools(!adv.advancedTools) }
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tr(R.string.settings_advanced_show), fontWeight = FontWeight.Medium)
                    Text(
                        tr(R.string.settings_advanced_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = adv.advancedTools, onCheckedChange = null)
            }
        }
    }
    // Télécommande : en remontant dans « À propos », le titre (sélectionnable) ramène la colonne tout en haut.
    val aboutScroll = rememberScrollState()
    val settingsScope = rememberCoroutineScope()
    val aboutSection: @Composable () -> Unit = {
        SettingsCard(tr(R.string.settings_about)) {
        // Version lue dans l'APK (versionName de app/build.gradle.kts) : jamais désynchronisée
        val ctxAbout = LocalContext.current
        val appVersion = remember {
            try { ctxAbout.packageManager.getPackageInfo(ctxAbout.packageName, 0).versionName ?: "?" }
            catch (_: Exception) { "?" }
        }
        Text(
            "GB Flash Player $appVersion", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { if (it.isFocused) settingsScope.launch { aboutScroll.animateScrollTo(0) } }
                .tvFocusGlow(RoundedCornerShape(2.dp)).focusable()
        )
        Text(tr(R.string.about_version))
        Text(tr(R.string.about_discord))
        // [GB Flash Player] Développement (développeur principal et participants), puis testeurs
        listOf(R.string.about_developers, R.string.about_testers).forEach { res ->
            Text(
                tr(res),
                modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable()
            )
        }
        // [GB Flash Player] Télécommande : chaque paragraphe est sélectionnable, sinon la page ne défile pas
        // jusqu'en bas (le défilement suit le focus, et un simple texte n'en reçoit pas).
        val aboutText = (
            tr(R.string.about_credits))
        aboutText.split("\n\n").forEach { para ->
            Text(para, modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable())
        }
        // [GB Flash Player] Mentions obligatoires (conditions supplémentaires, article 7 de la GPL v3)
        Text(tr(R.string.about_legal), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable())
        // [GB Flash Player] Licences : où trouver le code source (GPL v3) et textes des licences des composants repris
        Text(tr(R.string.about_source),
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable())
        var showLicences by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { showLicences = true }, modifier = Modifier.tvFocusPill()) {
            Text(tr(R.string.about_licences_button))
        }
        if (showLicences) LicencesDialog { showLicences = false }
        Text(
            tr(R.string.about_official_test),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable()
        )
        Text(
            tr(R.string.about_trademarks),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable()
        )
        }
    }

    if (landscapeSettings) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier.weight(1f).fillMaxHeight().haloRoom().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(tr(R.string.tab_settings), fontFamily = PixelFont, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                languageSection(); RomFoldersSection(vm); backupSection(); themeSection(); wallpaperSection(); wallpaperBlurSection(); advancedSection()
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                LocalTvPlayer.current?.let { player ->
                    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.CenterEnd) { player(Modifier.width(290.dp)) }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().haloRoom().verticalScroll(aboutScroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) { aboutSection() }
            }
        }
    } else {
        val portraitScroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().verticalScroll(portraitScroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            languageSection(); RomFoldersSection(vm); backupSection(); themeSection(); wallpaperSection(); wallpaperBlurSection(); advancedSection(); aboutSection()
        }
    }
}

/**
 * [GB Flash Player] Paramètres → Dossiers des ROM : un dossier par console (GB / GBC / GBA), par défaut celui de
 * l'appli. Choisir un autre dossier (ex. ceux de RetroArch) ne déplace aucun fichier : l'appli lit simplement ce
 * dossier ; « Réinitialiser » revient au dossier de l'appli. Les saves restent toujours dans l'appli.
 */
@Composable
private fun RomFoldersSection(vm: AppViewModel) {
    // Version Google Play : pas d'« Accès à tous les fichiers » (refusé par Google) → dossiers de ROM choisis
    // impossibles à lire à partir d'Android 11 : la rubrique n'y est pas proposée.
    if (fr.alanpradet.gbflashplayer.BuildConfig.PLAY && android.os.Build.VERSION.SDK_INT >= 30) return
    val ctx = LocalContext.current
    val prefs = remember { fr.alanpradet.gbflashplayer.data.Prefs(ctx) }
    val SA = fr.alanpradet.gbflashplayer.data.StorageAccess
    var version by remember { mutableStateOf(0) }          // relit les chemins après un changement
    var pendingExt by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var askAccess by remember { mutableStateOf(false) }
    var typePath by remember { mutableStateOf<String?>(null) }   // pas de sélecteur de dossiers (TV) : chemin à taper

    fun setDir(ext: String, path: String) {
        val dir = File(path.trim())
        if (!dir.isDirectory || !dir.canRead()) { message = tr(R.string.romdir_unreadable, dir.absolutePath); return }
        prefs.setRomDir(ext, dir.absolutePath)
        vm.refreshLibrary()
        // Dossier GB ou GBC : on compte les .gb ET les .gbc (même console) ; dossier GBA : les .gba
        val readExts = fr.alanpradet.gbflashplayer.data.Library.readExtsFor(ext)
        val n = (dir.listFiles() ?: emptyArray()).count { it.isFile && it.extension.lowercase() in readExts }
        message = tr(R.string.romdir_set, n, readExts.joinToString(" / ") { it.uppercase() })
        version++
    }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val ext = pendingExt ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        val path = SA.treeUriToPath(uri)
        if (path == null) message = tr(R.string.romdir_not_local) else setDir(ext, path)
    }
    fun openPicker() {
        try { pickTree.launch(null) }
        catch (_: Exception) { typePath = pendingExt?.let { prefs.romDir(it) } ?: "/storage/emulated/0/RetroArch/roms" }
    }
    val legacyPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (SA.hasAccess(ctx)) openPicker() else message = tr(R.string.romdir_access_denied)
    }
    val accessSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (SA.hasAccess(ctx)) openPicker() else message = tr(R.string.romdir_access_denied)
    }
    fun change(ext: String) {
        pendingExt = ext
        message = null
        if (SA.hasAccess(ctx)) openPicker() else askAccess = true
    }

    if (askAccess) AlertDialog(
        onDismissRequest = { askAccess = false },
        title = { Text(tr(R.string.romdir_access_title)) },
        text = { Text(tr(R.string.romdir_access_text)) },
        confirmButton = {
            TextButton(onClick = {
                askAccess = false
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val ok = SA.settingsIntents(ctx).any { i -> try { accessSettings.launch(i); true } catch (_: Exception) { false } }
                    if (!ok) message = tr(R.string.romdir_access_denied)
                } else legacyPerm.launch(SA.legacyPermissions)
            }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.romdir_access_allow)) }
        },
        dismissButton = { TextButton(onClick = { askAccess = false }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_cancel)) } }
    )
    typePath?.let { current ->
        var text by remember { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { typePath = null },
            title = { Text(tr(R.string.romdir_type_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr(R.string.romdir_type_text), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = { typePath = null; pendingExt?.let { setDir(it, text) } }, modifier = Modifier.tvFocusPill()) {
                    Text(tr(R.string.common_ok))
                }
            },
            dismissButton = { TextButton(onClick = { typePath = null }, modifier = Modifier.tvFocusPill()) { Text(tr(R.string.common_cancel)) } }
        )
    }

    SettingsCard(tr(R.string.settings_romdirs)) {
        Text(tr(R.string.settings_romdirs_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        listOf("gb" to "Game Boy", "gbc" to "Game Boy Color", "gba" to "Game Boy Advance").forEach { (ext, label) ->
            val custom = remember(version) { prefs.romDir(ext) }
            val missing = custom != null && !File(custom).let { it.isDirectory && it.canRead() }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    when {
                        custom == null -> tr(R.string.romdir_default)
                        missing -> tr(R.string.romdir_missing, custom)
                        else -> custom
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { change(ext) }, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 42.dp).tvFocusGlow(7.dp)) { Text(tr(R.string.romdir_change)) }
                    OutlinedButton(onClick = {
                        prefs.setRomDir(ext, null); vm.refreshLibrary(); message = null; version++
                    }, enabled = custom != null, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 42.dp).tvFocusGlow(7.dp)) { Text(tr(R.string.common_reset)) }
                }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
    }
}

/** Section des paramètres : carte « verre » avec un petit titre en police pixel. */
@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        // Pas de .clip() : il coupait le halo des boutons proches du bord de la carte
        Modifier.fillMaxWidth().background(glassColor(), shape).border(glassBorder(), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

/**
 * [GB Flash Player] Sélecteur d'image pour la jaquette. Sur beaucoup de box Android TV, aucune appli ne répond
 * au sélecteur classique (pas de galerie) : on essaie alors le sélecteur de documents, puis on explique quoi faire.
 */
@Composable
private fun rememberCoverPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(onPicked) }
    val getContent = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(onPicked) }
    return {
        try {
            getContent.launch("image/*")
        } catch (_: android.content.ActivityNotFoundException) {
            try {
                openDoc.launch(arrayOf("image/*"))
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(
                    ctx,
                    tr(R.string.no_image_picker),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}

/**
 * [GB Flash Player] Ligne de la bibliothèque en mode liste : petite jaquette, nom, Jouer, Sauvegardes et un menu
 * « ⋯ » (exporter, partager, supprimer). La personnalisation du nom / de la jaquette reste dans la vue grille.
 */
@Composable
private fun GameListRow(
    entry: GameEntry,
    onPlay: () -> Unit,
    onOpenSaves: () -> Unit,
    onExportRom: () -> Unit,
    onShareRom: () -> Unit,
    onDelete: () -> Unit,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val sha1 = remember(entry.rom.absolutePath) { BoxArt.headerSha1(entry.rom).orEmpty() }
    val isGba = entry.rom.extension.equals("gba", true)
    var tick by remember { mutableStateOf(0) }   // incrémenté après personnalisation -> nom / jaquette relus
    val title = remember(sha1, entry.name, tick) {
        val custom = if (sha1.isBlank()) null else CustomMeta.get(ctx, sha1)
        val db = if (sha1.isBlank()) null else BoxArt.lookupBySha1(ctx, sha1, isGba)
        custom?.name?.takeIf { it.isNotBlank() }
            ?: db?.displayName?.takeIf { it.isNotBlank() }
            ?: BoxArt.displayName(ctx, entry.rom, entry.name)
    }
    val cover = remember(sha1, tick) { CustomMeta.imageFile(ctx, sha1) ?: BoxArt.cachedPath(ctx, entry.rom) }
    var menu by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    val unofficial = remember(sha1) { sha1.isNotBlank() && BoxArt.lookupBySha1(ctx, sha1, isGba) == null }
    // Maquette « liste V3 » : jaquette agrandie dans le rectangle (télé 76, paysage 64, portrait 72), 3 lignes
    // (titre, console, ROM / save), boutons à droite centrés : « Jouer » + ⋮ (télé), ▶ rond + ⋮ (téléphone)
    val tvRow = remember { fr.alanpradet.gbflashplayer.data.Prefs.isTelevision(ctx) }
    val landRow = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val coverSize = if (tvRow) 76.dp else if (landRow) 64.dp else 72.dp
    val sizes = remember(entry.rom.absolutePath, entry.save.exists()) {
        val save = if (entry.save.exists()) tr(R.string.save_kb, maxOf(1, ((entry.save.length() + 1023) / 1024).toInt())) else tr(R.string.no_save)
        "ROM ${sizeLabel(entry.rom.length())} · $save"
    }
    val buttons: @Composable () -> Unit = {
        if (tvRow) Row(
            Modifier.height(38.dp).tvFocusGlow(8.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onPlay).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            Text(tr(R.string.common_play), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
        } else Box(
            Modifier.size(40.dp).tvFocusGlow(CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.PlayArrow, contentDescription = tr(R.string.common_play), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp)) }
        Box {
            MoreButton { menu = true }
            GameMenu(
                expanded = menu, onDismiss = { menu = false }, unofficial = unofficial,
                onOpenSaves = onOpenSaves, onExportRom = onExportRom, onShareRom = onShareRom,
                onCustomize = { showEdit = true }, onDelete = onDelete,
                favorite = favorite, onToggleFavorite = onToggleFavorite
            )
        }
    }
    val texts: @Composable () -> Unit = {
        Text(title, fontWeight = FontWeight.Bold, fontSize = if (landRow && !tvRow) 14.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            when (entry.rom.extension.lowercase()) { "gba" -> "Game Boy Advance"; "gbc" -> "Game Boy Color"; else -> "Game Boy" },
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
        )
        Text(sizes, fontSize = 11.sp, color = Color(0xFF8E8A9E), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    // Pas de Card (elle découpe son contenu et coupait le halo des boutons) : fond « verre » dessiné sans découpe
    val rowShape = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().background(glassColor(), rowShape).border(glassBorder(), rowShape)) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(coverSize).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) AsyncImage(
                    model = cover, contentDescription = title,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                ) else NoCoverArt(title, Modifier.fillMaxSize(), gba = isGba)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { texts() }
            buttons()
        }
    }
    if (showEdit && sha1.isNotBlank()) {
        var editName by remember { mutableStateOf(title) }
        var editRegion by remember { mutableStateOf(CustomMeta.get(ctx, sha1)?.region.orEmpty()) }
        val pickImage = rememberCoverPicker { uri ->
            if (CustomMeta.setImage(ctx, sha1, uri) == null)
                Toast.makeText(ctx, tr(R.string.image_unreadable), Toast.LENGTH_LONG).show()
            tick++
        }
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text(tr(R.string.customize_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName, onValueChange = { editName = it }, singleLine = true,
                        label = { Text(tr(R.string.display_name)) }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editRegion, onValueChange = { editRegion = it }, singleLine = true,
                        label = { Text(tr(R.string.region)) }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { pickImage() }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr(R.string.choose_cover))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    CustomMeta.setNameAndRegion(ctx, sha1, editName, editRegion)
                    tick++
                    showEdit = false
                }) { Text(tr(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text(tr(R.string.common_cancel)) } }
        )
    }
}

/**
 * [GB Flash Player] Liste des applis de partage, dessinée par l'appli : se pilote à la télécommande (la fenêtre de
 * partage d'Android ne le permet pas sur certaines box TV). Sans appli compatible : fenêtre d'Android en secours.
 */
@Composable
private fun ShareTargetsDialog(req: ShareRequest, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    val targets = remember(req) {
        try {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(req.intent, 0)
                .filter { it.activityInfo.packageName != ctx.packageName }
                .sortedBy { it.loadLabel(pm).toString().lowercase() }
        } catch (_: Exception) { emptyList() }
    }
    LaunchedEffect(req) {
        if (targets.isEmpty()) {
            try {
                ctx.startActivity(Intent.createChooser(req.intent, req.title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(ctx, tr(R.string.no_share_app), Toast.LENGTH_LONG).show()
            }
            onDismiss()
        }
    }
    if (targets.isEmpty()) return
    val first = remember { androidx.compose.ui.focus.FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(req.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(targets.size) { i ->
                    val r = targets[i]
                    val label = remember(r) { r.loadLabel(pm).toString() }
                    val icon = remember(r) {
                        try {
                            val d = r.loadIcon(pm)
                            val b = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
                            val c = android.graphics.Canvas(b)
                            d.setBounds(0, 0, 64, 64); d.draw(c)
                            b.asImageBitmap()
                        } catch (_: Exception) { null }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .then(if (i == 0) Modifier.focusRequester(first) else Modifier)
                            .tvFocusGlow(RoundedCornerShape(2.5.dp))
                            .clip(RoundedCornerShape(5.dp))
                            .clickable {
                                val explicit = Intent(req.intent).apply {
                                    setClassName(r.activityInfo.packageName, r.activityInfo.name)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try { ctx.startActivity(explicit) } catch (e: Exception) {
                                    Toast.makeText(ctx, tr(R.string.share_failed, e.message), Toast.LENGTH_LONG).show()
                                }
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (icon != null) androidx.compose.foundation.Image(
                            icon, contentDescription = null, modifier = Modifier.size(32.dp)
                        ) else Spacer(Modifier.size(32.dp))
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            LaunchedEffect(Unit) { try { first.requestFocus() } catch (_: Exception) {} }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) } }
    )
}
