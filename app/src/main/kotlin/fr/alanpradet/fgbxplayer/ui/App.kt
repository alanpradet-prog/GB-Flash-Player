package fr.alanpradet.fgbxplayer.ui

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import fr.alanpradet.fgbxplayer.AppViewModel
import fr.alanpradet.fgbxplayer.UiState
import fr.alanpradet.fgbxplayer.CartOrigin
import fr.alanpradet.fgbxplayer.ShareRequest
import fr.alanpradet.fgbxplayer.data.AppTheme
import fr.alanpradet.fgbxplayer.data.BoxArt
import fr.alanpradet.fgbxplayer.data.Backup
import fr.alanpradet.fgbxplayer.data.CustomMeta
import fr.alanpradet.fgbxplayer.data.GameEntry
import fr.alanpradet.fgbxplayer.data.Library
import fr.alanpradet.fgbxplayer.data.SaveSlot
import fr.alanpradet.fgbxplayer.hw.CartInfo
import fr.alanpradet.fgbxplayer.hw.CartMode
import fr.alanpradet.fgbxplayer.hw.GbaSave
import java.io.File
import kotlinx.coroutines.launch

private enum class Tab(val label: String) { PANEL("Accueil"), LIBRARY("Bibliothèque"), MUSIC("Musique"), SETTINGS("Paramètres") }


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
            title = { Text("Quitter GB Flash Player ?") },
            text = { Text("Tu vas revenir à l'écran d'accueil de l'appareil.") },
            confirmButton = {
                TextButton(onClick = { askQuit = false; activity?.finish() }, modifier = Modifier.tvFocusPill()) {
                    Text("Quitter")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { askQuit = false },
                    modifier = Modifier.focusRequester(stayFocus).tvFocusPill()
                ) { Text("Rester") }
            }
        )
        LaunchedEffect(Unit) { try { stayFocus.requestFocus() } catch (_: Exception) {} }
    }

    // Barre du bas réduite en paysage (l'écran est bas, on garde la place pour le contenu)
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    // TV : grand écran vu de loin -> barre et icônes nettement plus grandes (suggestion testeur)
    val ctxBar = LocalContext.current
    val tv = remember { fr.alanpradet.fgbxplayer.data.Prefs.isTelevision(ctxBar) }
    // Refonte V1 : télé plus fine qu'avant (60 -> 46), téléphone portrait inchangé (icône + texte).
    val barHeight = when { tv -> 46.dp; landscape -> 42.dp; else -> 64.dp }
    val barIcon = when { tv -> 20.dp; landscape -> 22.dp; else -> 24.dp }

    val wallpaper by vm.wallpaper.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
    AppBackground(wallpaper = wallpaper)
    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            // Paysage + Bibliothèque : pas de titre d'appli (la bibliothèque a son propre en-tête)
            if (tab != Tab.PANEL && !landscape) TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(fr.alanpradet.fgbxplayer.R.drawable.logo_appli),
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
                    Tab.entries.forEach { t ->
                        val selected = tab == t
                        val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent
                        val fg = if (selected) MaterialTheme.colorScheme.primary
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
                                TabIcon(t, fg, barIcon)
                                Text(t.label, color = fg, fontSize = 13.sp, fontWeight = labelWeight, maxLines = 1)
                            }
                            landscape -> Box(item, contentAlignment = Alignment.Center) { TabIcon(t, fg, barIcon) }
                            else -> Column(
                                item,
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                            ) {
                                TabIcon(t, fg, barIcon)
                                Text(t.label, color = fg, fontSize = 10.sp, fontWeight = labelWeight, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.PANEL -> PanelScreen(vm, s)
                Tab.LIBRARY -> LibraryScreen(vm, s.games, onPlay, onOpenMusic = { musicOpen = it.rom.absolutePath; tab = Tab.MUSIC })
                Tab.MUSIC -> MusicScreen(s.games, musicOpen) { musicOpen = it }
                Tab.SETTINGS -> SettingsScreen(vm, theme)
            }
        }
    }
    }
}


/** Icône d'un onglet de la barre du bas (Game Boy et cartouche gardent leurs couleurs). */
@Composable
private fun TabIcon(t: Tab, fg: Color, size: androidx.compose.ui.unit.Dp) {
    val m = Modifier.size(size)
    when (t) {
        Tab.PANEL -> Icon(TabHomeIcon, contentDescription = t.label, tint = fg, modifier = m)
        Tab.LIBRARY -> Icon(TabLibraryIcon, contentDescription = t.label, tint = fg, modifier = m)
        Tab.MUSIC -> Icon(TabMusicIcon, contentDescription = t.label, tint = fg, modifier = m)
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
private fun consoleLabel(ext: String) = when (ext.lowercase()) { "gba" -> "Game Boy Advance"; "gbc" -> "Game Boy Color"; else -> "Game Boy" }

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
    Column(Modifier.fillMaxSize().padding(top = 22.dp, bottom = bottomSpace)) {
        Box(Modifier.padding(horizontal = 32.dp)) { header() }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)
        ) {
            if (current != null) {
                Text(consoleLabel(current.rom.extension), fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                Text(rememberGameTitle(current), fontSize = 34.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(info(current), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
        // Tactile (téléphone) : la jaquette sélectionnée suit le défilement (la première affichée, alignée à gauche)
        val ctxBand = LocalContext.current
        val tvBand = remember { fr.alanpradet.fgbxplayer.data.Prefs.isTelevision(ctxBand) }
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
            contentPadding = PaddingValues(start = 32.dp + 16.dp, end = if (tvBand) 32.dp + 16.dp else (screenW - 132.dp).coerceAtLeast(48.dp),
                top = 16.dp, bottom = 6.dp + 16.dp),
            flingBehavior = if (tvBand) androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior()
                else androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(rowState),
            modifier = Modifier.fillMaxWidth().haloRoom()
        ) {
            items(games.size, key = { games[it].name }) { i ->
                val g = games[i]
                val selected = i == sel
                val size by androidx.compose.animation.core.animateDpAsState(if (selected) 132.dp else 112.dp, label = "bande")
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
    val romMo = entry.rom.length() / (1024.0 * 1024.0)
    val romLabel = when {
        romMo < 0.1 -> "${entry.rom.length() / 1024} Ko"
        kotlin.math.abs(romMo - romMo.toInt()) < 0.05 -> "${romMo.toInt()} Mo"
        else -> String.format("%.1f Mo", romMo).replace('.', ',')
    }
    val saveLabel = if (entry.save.exists()) "Save ${maxOf(1, ((entry.save.length() + 1023) / 1024).toInt())} Ko" else "Pas de save"
    val tracks by produceState<Int?>(null, entry.rom.absolutePath) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val ML = fr.alanpradet.fgbxplayer.music.MusicLibrary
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
                "Fichier : ${entry.rom.name}\nAjouté le $added" + (tracks?.let { " · Bande-son : $it pistes" } ?: ""),
                fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
            )
            val gap = if (landscape) 12.dp else 8.dp
            // Télé / paysage : largeur naturelle (maquette) ; portrait : 3 boutons de même largeur par rangée
            Row((if (landscape) Modifier else Modifier.fillMaxWidth()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val w = if (landscape) Modifier else Modifier.weight(1f)
                sheetButton(Icons.Filled.PlayArrow, "Jouer", true, w.focusRequester(playFocus), onPlay)
                sheetButton(IconBackupSave, if (landscape) "Sauvegardes" else "Saves", false, w, onSaves)
                if (onMusic != null) sheetButton(TabMusicIcon, "Musique", false, w, onMusic)
            }
            Row(if (landscape) Modifier else Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                val w = if (landscape) Modifier else Modifier.weight(1f)
                sheetButton(IconFlashRom, "ROM", false, w) { romDialog = true }
                sheetButton(if (favorite) IconStarFull else IconStar, "Favori", false, w, onToggleFavorite)
                sheetButton(IconTrash, "Supprimer", false, w, onDelete)
            }
            Text("Retour : revenir à la bande", fontSize = 12.sp, color = Color(0xFF8E8A9E))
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
                        modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)) { Text("Exporter la ROM") }
                    OutlinedButton(onClick = { romDialog = false; onShareRom() }, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)) { Text("Partager la ROM") }
                }
            },
            confirmButton = { TextButton(onClick = { romDialog = false }, modifier = Modifier.tvFocusPill()) { Text("Fermer") } }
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
private val IconBack by lazy { strokeIcon("Back", "M15 5l-7 7 7 7") }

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
    val musicGames = remember(games) { games.filter { fr.alanpradet.fgbxplayer.music.MusicLibrary.supported(it) } }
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
    val content: @Composable () -> Unit = {
        if (open != null) MusicAlbum(open, landscape, onBack = close)
        else MusicGamesPicker(musicGames, games.size - musicGames.size, landscape, mode, ::toggleMode,
            focusPath = lastOpened, onFocused = { lastOpened = null }) { onOpenChange(it.rom.absolutePath) }
    }
    if (landscape) {
        // Télé (960 × 540) : même rapport que la maquette ; réduit à l'échelle sur un écran moins haut
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val k = (maxHeight.value / 480f).coerceIn(0.72f, 1f)
            val d = androidx.compose.ui.platform.LocalDensity.current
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
    val ML = fr.alanpradet.fgbxplayer.music.MusicLibrary
    val key by produceState<String?>(null, g.rom.absolutePath) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.keyCached(g.rom) }
    }
    val scans by ML.scans.collectAsStateWithLifecycle()
    val changes by ML.changes.collectAsStateWithLifecycle()
    val scanning = key != null && scans.containsKey(key)
    val info by produceState<fr.alanpradet.fgbxplayer.music.GameMusic?>(null, key, scanning, changes) {
        val k = key ?: return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.load(ctx, k) }
    }
    val m = info
    return when {
        scanning -> if (short) "…" else "Recherche…"
        m == null -> if (short) "" else "À découvrir"
        !m.found -> if (short) "—" else "Pas de musique trouvée"
        else -> if (short) "${m.tracks.size} ♪" else "${m.tracks.size} pistes"
    }
}

/**
 * [GB Flash Player] Champ de recherche : la sélection (télécommande) NE fait PAS apparaître le clavier ; il faut
 * appuyer sur OK (ou toucher le champ) pour écrire. Valeurs de la maquette (téléphone 44 / paysage 38).
 */
@Composable
private fun SearchBox(query: String, onQuery: (String) -> Unit, landscape: Boolean, modifier: Modifier = Modifier) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var editing by remember { mutableStateOf(false) }
    val fieldFocus = remember { FocusRequester() }
    val boxFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(if (landscape) 6.dp else 7.dp)
    LaunchedEffect(editing) {
        if (editing) { try { fieldFocus.requestFocus() } catch (_: Exception) {}; keyboard?.show() }
    }
    Row(
        modifier.height(if (landscape) 38.dp else 44.dp).focusRequester(boxFocus).tvFocusGlow(shape).clip(shape)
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
            if (query.isEmpty()) Text(if (editing) "" else "Rechercher un jeu", fontSize = fs, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    focusPath: String?, onFocused: () -> Unit, onOpen: (GameEntry) -> Unit,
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
    // Appui long sur la jaquette : réinitialiser la bande-son du jeu (elle sera recherchée de nouveau)
    var resetGame by remember { mutableStateOf<GameEntry?>(null) }
    resetGame?.let { g -> ResetSoundtrackDialog(g) { resetGame = null } }
    // Le bouton d'affichage garde la sélection quand on change d'affichage
    val viewFocus = remember { FocusRequester() }
    var refocus by remember { mutableStateOf(false) }
    val toggle = { refocus = true; onToggle() }
    LaunchedEffect(mode) { if (refocus) { refocus = false; kotlinx.coroutines.delay(60); try { viewFocus.requestFocus() } catch (_: Exception) {} } }

    if (mode == 2 && games.isNotEmpty()) {
        GameBand(
            games = shown.ifEmpty { games },
            header = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Musique", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    val shape = RoundedCornerShape(6.dp)
                    Box(
                        Modifier.size(if (landscape) 38.dp else 40.dp).focusRequester(viewFocus).tvFocusGlow(shape).clip(shape)
                            .background(glassColor()).border(glassBorder(), shape).clickable(onClick = toggle),
                        contentAlignment = Alignment.Center
                    ) { Icon(IconGrid, contentDescription = "Affichage en grille", tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(if (landscape) 18.dp else 20.dp)) }
                }
            },
            info = { g -> rememberMusicInfo(g) },
            focusName = games.firstOrNull { it.rom.absolutePath == focusPath }?.name,
            onFocused = onFocused,
            onLongPress = { resetGame = it },
            onOpen = onOpen
        )
        return
    }
    val viewBtn: @Composable () -> Unit = {
        val shape = RoundedCornerShape(6.dp)
        Box(
            Modifier.size(if (landscape) 38.dp else 40.dp).focusRequester(viewFocus).tvFocusGlow(shape).clip(shape)
                .background(glassColor()).border(glassBorder(), shape).clickable(onClick = toggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (mode == 0) IconList else IconBand, contentDescription = if (mode == 0) "Affichage en liste" else "Affichage en bande",
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(if (landscape) 18.dp else 20.dp))
        }
    }
    val filters: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Tous", "GB", "GBC", "GBA", "Favoris").forEach { f -> FilterPill(f, filter == f, small = landscape) { filter = f } }
        }
    }
    // Retour depuis la bande-son : la sélection revient sur le jeu qu'on vient de quitter
    val target = shown.indexOfFirst { it.rom.absolutePath == focusPath }
    val itemFocus = remember { FocusRequester() }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(focusPath, mode) {
        if (target >= 0) {
            if (mode == 1) listState.scrollToItem(target) else gridState.scrollToItem(target)
            kotlinx.coroutines.delay(80)
            try { itemFocus.requestFocus() } catch (_: Exception) {}
            onFocused()
        }
    }
    Column(
        Modifier.fillMaxSize().padding(
            start = if (landscape) 24.dp else 16.dp, end = if (landscape) 24.dp else 16.dp,
            top = if (landscape) 12.dp else 20.dp
        )
    ) {
        // En-tête comme la bibliothèque : titre, nombre de jeux, recherche, affichage ; filtres en dessous
        if (landscape) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Musique", fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            SearchBox(query, { query = it }, true, Modifier.weight(1f))
            viewBtn()
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Musique", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                }
                viewBtn()
            }
            Spacer(Modifier.height(14.dp))
            SearchBox(query, { query = it }, false, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(if (landscape) 10.dp else 14.dp))
        Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp)) { filters() }
        if (games.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Aucun jeu dans la bibliothèque. Copie une cartouche ou importe une ROM.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }
        if (shown.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Aucun jeu ne correspond à ta recherche.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        val compact = landscape
        if (mode == 1) {
            // Liste qui défile vers le bas (même ligne que la liste de la bibliothèque)
            androidx.compose.foundation.lazy.LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (landscape) 10.dp else 14.dp, bottom = 12.dp),
                modifier = Modifier.fillMaxSize().haloRoom(16.dp, 0.dp)
            ) {
                items(shown.size, key = { shown[it].name }) { i ->
                    val g = shown[i]
                    val title = rememberGameTitle(g)
                    val shape = RoundedCornerShape(10.dp)
                    Row(
                        Modifier.fillMaxWidth().then(if (i == target) Modifier.focusRequester(itemFocus) else Modifier)
                            .tvFocusGlow(shape).clip(shape).background(glassColor()).border(glassBorder(), shape)
                            .tvOkLongPress({ onOpen(g) }, { resetGame = g })
                            .combinedClickable(onClick = { onOpen(g) }, onLongClick = { resetGame = g })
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
        // Grille : vignettes EXACTEMENT de la taille de la bibliothèque ; le nombre de pistes est à droite du titre
        LazyVerticalGrid(
            state = gridState,
            columns = if (landscape) {
                if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 760) GridCells.Fixed(6)
                else GridCells.Adaptive(minSize = 120.dp)
            } else if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) GridCells.Fixed(2)
            else GridCells.Adaptive(minSize = 170.dp),
            verticalArrangement = Arrangement.spacedBy(if (landscape) 14.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(if (landscape) 14.dp else 10.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (landscape) 10.dp else 14.dp, bottom = 8.dp),
            modifier = Modifier.fillMaxSize().haloRoom(16.dp, 0.dp)
        ) {
            items(shown.size, key = { shown[it].name }) { i ->
                val g = shown[i]
                val title = rememberGameTitle(g)
                val info = rememberMusicInfo(g, short = true)
                val cardShape = RoundedCornerShape(if (compact) 8.dp else 9.dp)
                val coverShape = RoundedCornerShape(if (compact) 5.dp else 6.dp)
                Column(
                    Modifier.fillMaxWidth().then(if (i == target) Modifier.focusRequester(itemFocus) else Modifier)
                        .tvFocusGlow(cardShape).clip(cardShape)
                        .background(glassColor()).border(glassBorder(), cardShape)
                        .tvOkLongPress({ onOpen(g) }, { resetGame = g })
                            .combinedClickable(onClick = { onOpen(g) }, onLongClick = { resetGame = g })
                        .padding(if (compact) 8.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(coverShape)) {
                        GameCoverBox(g, title, Modifier.fillMaxSize())
                        ConsoleBadge(g.rom.extension, Modifier.align(Alignment.TopStart).padding(if (compact) 6.dp else 8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 12.sp else 13.sp,
                            lineHeight = if (compact) 15.sp else 16.sp, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f))
                        Text(info, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Réinitialiser la bande-son d'un jeu : efface ce qui a été trouvé (pistes, titres, noms donnés) ; la recherche
 * recommence à la prochaine ouverture du jeu dans Musique.
 */
@Composable
private fun ResetSoundtrackDialog(g: GameEntry, onDone: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.fgbxplayer.music.MusicLibrary
    val title = rememberGameTitle(g)
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { onDone(false) },
        title = { Text("Réinitialiser la bande-son") },
        text = {
            Text("$title : les pistes trouvées, leurs titres et les noms que tu as donnés seront effacés. " +
                "La recherche des musiques recommencera à la prochaine ouverture du jeu.")
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val k = ML.keyCached(g.rom)
                        ML.cancel(k)
                        ML.forget(ctx, k)
                    }
                    onDone(true)
                }
            }, modifier = Modifier.tvFocusPill()) { Text("Réinitialiser") }
        },
        dismissButton = { TextButton(onClick = { onDone(false) }, modifier = Modifier.tvFocusPill()) { Text("Annuler") } }
    )
}

/** Bande-son d'un jeu (maquette) : en-tête, Tout lire / Aléatoire, onglets, liste des pistes. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MusicAlbum(entry: GameEntry, landscape: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val ML = fr.alanpradet.fgbxplayer.music.MusicLibrary
    val MP = fr.alanpradet.fgbxplayer.music.MusicPlayer
    val title = rememberGameTitle(entry)
    val key by produceState<String?>(null, entry.rom.absolutePath) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ML.keyCached(entry.rom) }
    }
    var music by remember(entry.rom.absolutePath) { mutableStateOf<fr.alanpradet.fgbxplayer.music.GameMusic?>(null) }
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
            val t = fr.alanpradet.fgbxplayer.music.MusicTitles.fetch(ctx, title, mm.tracks, entry.rom)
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
    var renameTrack by remember { mutableStateOf<fr.alanpradet.fgbxplayer.music.MusicTrack?>(null) }
    // Appui long sur la jaquette : réinitialiser puis relancer la recherche tout de suite
    var askReset by remember { mutableStateOf(false) }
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
    fun playFrom(list: List<fr.alanpradet.fgbxplayer.music.MusicTrack>, i: Int, shuffle: Boolean = false) {
        val k = key ?: return
        if (m == null || list.isEmpty()) return
        MP.play(ctx, k, title, entry.rom, m, list, i, shuffle)
    }

    // --- valeurs de la maquette : téléphone / télé
    val pad = if (landscape) PaddingValues(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 0.dp)
              else PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp)
    // Le lecteur n'existe QUE dans la page du jeu : quitter la page (retour, autre onglet) coupe la musique.
    DisposableEffect(entry.rom.absolutePath) { onDispose { MP.stop(keepQueue = false) } }
    val playingHere = player.current != null && player.gameKey == key
    val miniSpace = if (playingHere) (if (landscape) 62.dp else 72.dp) else 0.dp
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(if (landscape) 12.dp else 14.dp)) {
        // En-tête : (retour) jaquette, « Bande-son », titre, « Jouée depuis ta copie de la cartouche »
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (landscape) 18.dp else 14.dp)) {
            val bs = RoundedCornerShape(6.dp)
            Box(
                Modifier.size(36.dp).tvFocusGlow(6.dp).clip(bs).background(glassColor()).border(glassBorder(), bs).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) { Icon(IconBack, contentDescription = "Retour aux jeux", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp)) }
            val cs = RoundedCornerShape(9.dp)
            Box(Modifier.size(if (landscape) 96.dp else 92.dp).tvFocusGlow(cs).clip(cs)
                .border(androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)), cs)
                .tvOkLongPress({}, { askReset = true })
                .combinedClickable(onClick = {}, onLongClick = { askReset = true })) {
                GameCoverBox(entry, title, Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Bande-son", fontFamily = PixelFont, fontSize = if (landscape) 11.sp else 10.sp, color = MaterialTheme.colorScheme.primary)
                Text(title, fontSize = if (landscape) 30.sp else 22.sp, lineHeight = if (landscape) 33.sp else 25.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Jouée depuis ta copie de la cartouche", fontSize = if (landscape) 13.sp else 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (landscape && m?.found == true) {
                // Télé : Aléatoire (carré verre 46) + Tout lire (pilule orange 46)
                val ss = RoundedCornerShape(7.dp)
                Box(
                    Modifier.size(46.dp).tvFocusGlow(7.dp).clip(ss).background(glassColor()).border(glassBorder(), ss)
                        .clickable { playFrom(shown, 0, shuffle = true) },
                    contentAlignment = Alignment.Center
                ) { Icon(IconShuffle, contentDescription = "Aléatoire", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) }
                Row(
                    Modifier.height(46.dp).tvFocusGlow(12.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary)
                        .clickable { playFrom(shown, 0) }.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(IconPlayLine, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    Text("Tout lire", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                }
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
                    Text(scan?.phase ?: "Préparation…", fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(progress = { (scan?.percent ?: 0) / 100f }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "L'appli fait tourner le jeu pour trouver ses morceaux. Cela se fait une seule fois par jeu " +
                            "(une à quelques minutes selon le jeu et l'appareil).",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { k?.let { ML.cancel(it) } }, shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.tvFocusGlow(7.dp)) { Text("Annuler") }
                }
            }
            m == null || !m.found -> {
                val shape = RoundedCornerShape(9.dp)
                Column(
                    Modifier.fillMaxWidth().background(glassColor(), shape).border(glassBorder(), shape).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(if (m == null) "Recherche annulée." else "Aucune musique trouvée automatiquement pour ce jeu.", fontWeight = FontWeight.SemiBold)
                    if (m != null) Text(
                        "Son moteur son n'a pas été reconnu. Ça arrive avec certains jeux : la recherche sera améliorée.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { k?.let { ML.forget(ctx, it) }; music = null; startScan() },
                        shape = RoundedCornerShape(7.dp), modifier = Modifier.tvFocusGlow(7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                    ) { Text("Réessayer") }
                }
            }
            else -> {
                if (!landscape) {
                    // Téléphone : Tout lire (orange) + Aléatoire (verre), 44 de haut, rayon 14
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val s14 = RoundedCornerShape(7.dp)
                        Row(
                            Modifier.weight(1f).height(44.dp).tvFocusGlow(7.dp).clip(s14).background(MaterialTheme.colorScheme.primary)
                                .clickable { playFrom(shown, 0) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(IconPlayLine, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                            Text("Tout lire", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                        }
                        Row(
                            Modifier.weight(1f).height(44.dp).tvFocusGlow(7.dp).clip(s14).background(glassColor()).border(glassBorder(), s14)
                                .clickable { playFrom(shown, 0, shuffle = true) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            Icon(IconShuffle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                            Text("Aléatoire", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                // Onglets Musiques / Jingles / Tout (trait orange sous l'onglet choisi, ligne fine dessous)
                Box {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)))
                    Row(horizontalArrangement = Arrangement.spacedBy(if (landscape) 26.dp else 22.dp)) {
                        listOf("Musiques", "Jingles", "Tout").forEachIndexed { i, label ->
                            val sel = tab == i
                            Column(
                                Modifier.width(IntrinsicSize.Max).tvFocusGlow(3.dp).clip(RoundedCornerShape(3.dp)).clickable { tab = i }
                            ) {
                                Text(
                                    label, fontSize = if (landscape) 15.sp else 14.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sel) MaterialTheme.colorScheme.onSurface else Color(0xFF8E8A9E)
                                )
                                Spacer(Modifier.height(if (landscape) 7.dp else 8.dp))
                                Box(Modifier.fillMaxWidth().height(2.dp).background(if (sel) MaterialTheme.colorScheme.primary else Color.Transparent))
                            }
                        }
                    }
                }
                // Liste des pistes dans une carte « verre »
                val listShape = RoundedCornerShape(if (landscape) 8.dp else 9.dp)
                Box(Modifier.fillMaxWidth().weight(1f, fill = false).padding(bottom = if (landscape) 8.dp + miniSpace else 8.dp + miniSpace)) {
                    Box(Modifier.matchParentSize().background(glassColor(), listShape).border(glassBorder(), listShape))
                    if (shown.isEmpty()) Text(
                        if (tab == 1) "Aucun jingle." else "Aucune piste.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)
                    ) else androidx.compose.foundation.lazy.LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        // la liste reste DANS son cadre (rien ne dépasse en haut ni en bas) ; marge pour le halo
                        contentPadding = PaddingValues(horizontal = 16.dp + if (landscape) 5.dp else 6.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxWidth().haloRoom(16.dp, 0.dp).clip(RoundedCornerShape(if (landscape) 8.dp else 9.dp))
                    ) {
                        items(shown.size, key = { shown[it].value }) { i ->
                            val t = shown[i]
                            val playing = player.gameKey == key && player.current?.value == t.value
                            val rs = RoundedCornerShape(if (landscape) 5.dp else 6.dp)
                            Row(
                                Modifier.fillMaxWidth().height(if (landscape) 38.dp else 46.dp)
                                    .then(if (i == 0) Modifier.focusRequester(firstTrack) else Modifier)
                                    .tvFocusGlow(rs).clip(rs)
                                    .background(if (playing) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                                    .combinedClickable(onClick = { playFrom(shown, i) }, onLongClick = { renameTrack = t })
                                    .padding(horizontal = if (landscape) 14.dp else 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (landscape) 14.dp else 12.dp)
                            ) {
                                Box(Modifier.width(if (landscape) 28.dp else 22.dp)) {
                                    if (playing) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(14.dp)) {
                                        val bars = if (isGBrewTheme()) MaterialTheme.colorScheme.secondary else Color(0xFFFFB74D)
                                        listOf(8, 14, 5).forEach { h ->
                                            Box(Modifier.width(3.dp).height(h.dp).background(bars))
                                        }
                                    } else Text("%02d".format(t.number), fontSize = if (landscape) 13.sp else 12.sp, color = Color(0xFF8E8A9E))
                                }
                                Text(
                                    t.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontSize = if (landscape) 15.sp else 14.sp,
                                    fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Medium,
                                    color = when {
                                        !playing -> MaterialTheme.colorScheme.onSurface
                                        isGBrewTheme() -> MaterialTheme.colorScheme.secondary
                                        else -> Color(0xFFFFCC80)
                                    }
                                )
                                Text(
                                    if (t.jingle) fmtTime(maxOf(1, t.seconds)) else "↻",
                                    fontSize = if (landscape) 13.sp else 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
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
            title = { Text("Renommer la piste ${"%02d".format(t.number)}") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("Nom (vide = « Piste ${"%02d".format(t.number)} »)") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    key?.let { ML.rename(ctx, it, t.value, name) }
                    renameTrack = null; reload++
                }, modifier = Modifier.tvFocusPill()) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { renameTrack = null }, modifier = Modifier.tvFocusPill()) { Text("Annuler") } }
        )
    }
}

/** Mini lecteur au-dessus de la barre du bas (maquette téléphone : 64 de haut ; télé : 54, avec plus de commandes). */
@Composable
private fun MiniPlayer(p: fr.alanpradet.fgbxplayer.music.PlayerState, entry: GameEntry?, landscape: Boolean, modifier: Modifier) {
    val MP = fr.alanpradet.fgbxplayer.music.MusicPlayer
    val ctx = LocalContext.current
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
            Modifier.size(40.dp).tvFocusGlow(CircleShape).clip(CircleShape).background(Color(0xFFF2F1F6)).clickable { MP.toggle() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (p.playing) IconPause else IconPlayLine, contentDescription = if (p.playing) "Pause" else "Lecture",
                tint = Color(0xFF0B0B0E), modifier = Modifier.size(18.dp))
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
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(5.dp))) { GameCoverBox(entry, p.gameTitle, Modifier.fillMaxSize()) }
            // Hauteurs de ligne fixées : par défaut (24) les 2 lignes ne tenaient pas dans les 40 de haut (titre du jeu rogné)
            Column(Modifier.width(170.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t.name, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.gameTitle, fontSize = 12.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            iconBtn(IconShuffle, "Aléatoire", 34.dp, 34.dp, 17.dp, if (p.shuffle) MaterialTheme.colorScheme.primary else dim) { MP.toggleShuffle() }
            iconBtn(IconPrev, "Précédent", 34.dp, 34.dp, 18.dp, on) { MP.previous() }
            playPause()
            iconBtn(IconNext, "Suivant", 34.dp, 34.dp, 18.dp, on) { MP.next() }
            Box {
                iconBtn(IconRepeat, "Répéter", 34.dp, 34.dp, 17.dp,
                    if (p.repeat == fr.alanpradet.fgbxplayer.music.RepeatMode.OFF) dim else MaterialTheme.colorScheme.primary) { MP.cycleRepeat() }
                if (p.repeat == fr.alanpradet.fgbxplayer.music.RepeatMode.ONE) Text("1", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp))
            }
            Text(fmtTime(p.positionSec), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            progressBar(Modifier.weight(1f))
            Text(if (t.jingle || p.repeat != fr.alanpradet.fgbxplayer.music.RepeatMode.ONE) fmtTime(dur) else "↻",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            iconBtn(IconVolume, "Volume", 30.dp, 34.dp, 18.dp, dim) {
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
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(6.dp))) { GameCoverBox(entry, p.gameTitle, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(t.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                progressBar(Modifier.fillMaxWidth())
            }
            iconBtn(IconPrev, "Précédent", 32.dp, 40.dp, 18.dp, on) { MP.previous() }
            playPause()
            iconBtn(IconNext, "Suivant", 32.dp, 40.dp, 18.dp, on) { MP.next() }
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
            androidx.compose.ui.res.painterResource(fr.alanpradet.fgbxplayer.R.drawable.logo_appli),
            contentDescription = null,
            modifier = Modifier.size(if (wide) 40.dp else 38.dp)
        )
        val compactTitle = !wide && isGBrewTheme()
        Text(
            if (compactTitle) "GB Flash\nPlayer" else "GB Flash Player",
            fontFamily = PixelFont,
            fontSize = if (wide) 17.sp else if (compactTitle) 12.sp else 15.sp,
            lineHeight = if (compactTitle) 15.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
            maxLines = if (compactTitle) 2 else 1,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f)
        )
        val shape = RoundedCornerShape(6.dp)
        val name = if (connected) deviceLabel.substringBefore(" —") else "Connecter un lecteur"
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
                contentDescription = if (connected) "Déconnecter le lecteur" else "Connecter un lecteur",
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)
            )
        }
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
            text = { Text(if (favorite) "Retirer des favoris" else "Ajouter aux favoris") },
            onClick = { onDismiss(); onToggleFavorite() }
        )
        DropdownMenuItem(text = { Text("Save") }, onClick = { onDismiss(); onOpenSaves() })
        DropdownMenuItem(text = { Text("ROM") }, onClick = { onDismiss(); romDialog = true })
        if (unofficial) DropdownMenuItem(text = { Text("Personnaliser (nom, jaquette)") }, onClick = { onDismiss(); onCustomize() })
        DropdownMenuItem(
            text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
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
                    ) { Text("Exporter la ROM") }
                    OutlinedButton(
                        onClick = { romDialog = false; onShareRom() },
                        shape = RoundedCornerShape(7.dp),
                        modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)
                    ) { Text("Partager la ROM") }
                }
            },
            confirmButton = { TextButton(onClick = { romDialog = false }, modifier = Modifier.tvFocusPill()) { Text("Fermer") } }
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
        Icon(IconMore, contentDescription = "Plus d'options", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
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
            title = { Text("Tester la mémoire de sauvegarde") },
            text = {
                Text(
                    "Le test vérifie la puce de sauvegarde (SRAM ou FRAM) de la cartouche :\n\n" +
                        "1. ta sauvegarde actuelle est d'abord copiée dans un fichier (dossier saves/anciennes) ;\n" +
                        "2. des motifs de test sont écrits puis relus sur toute la mémoire ;\n" +
                        "3. ta sauvegarde est remise en place et vérifiée.\n\n" +
                        "Ne débranche rien pendant le test. Les saves de type Flash ou EEPROM (GBA) ne sont pas testées."
                )
            },
            confirmButton = {
                TextButton(onClick = { askMemTest = false; vm.testSaveMemory() }) { Text("Lancer le test") }
            },
            dismissButton = { TextButton(onClick = { askMemTest = false }) { Text("Annuler") } }
        )
    }
    s.memTestResult?.let { res ->
        AlertDialog(
            onDismissRequest = vm::dismissMemTestResult,
            title = { Text("Résultat du test mémoire") },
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
                "Branche ton lecteur (GBxCart RW, Joey Jr, Epilogue GB Operator, ChisFlash Burner), puis « Connecter un lecteur » " +
                    "en haut à droite. ⚠ Lecteur déconnecté pour insérer ou retirer une cartouche. GBA = 3,3 V."
            else
                "⚠ Pour changer de cartouche ou de type : ⏏ (en haut à droite), change la cartouche, puis reconnecte. GBA = 3,3 V.",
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
            Text("Jouer depuis la cartouche", fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                s.isGbOperator -> "Pas encore dispo avec le GB Operator"
                s.cartOrigin == CartOrigin.OFFICIAL -> "Cartouche officielle : non réinscriptible"
                s.cartOrigin == CartOrigin.MAYBE_OFFICIAL -> "Cartouche non réinscriptible"
                else -> "Cartouches réinscriptibles"
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                ActionTile(IconBackupRom, "Backup ROM", if (landscape) "Copier le jeu dans la bibliothèque" else "Copier le jeu", ready, vm::dumpRom, Modifier.weight(1f).fillMaxHeight(), landscape)
                ActionTile(IconBackupSave, "Backup save", "Copier la sauvegarde", ready, vm::backupSave, Modifier.weight(1f).fillMaxHeight(), landscape)
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                ActionTile(IconFlashSave, "Flasher la save", if (landscape) "Écrire une save sur la cartouche" else "Écrire sur la cartouche", ready, { vm.restoreSave() }, Modifier.weight(1f).fillMaxHeight(), landscape)
                ActionTile(
                    IconFlashRom, "Flasher la ROM", romHint,
                    ready && romFlashable && !s.isGbOperator, { showRomPicker = true }, Modifier.weight(1f).fillMaxHeight(), landscape
                )
            }
            if (s.advancedTools) {
                ActionTile(
                    IconMemTest, "Tester la mémoire de sauvegarde", "SRAM / FRAM : ta save est copiée puis remise en place",
                    ready, { askMemTest = true }, Modifier.fillMaxWidth(), horizontal = true, hintLines = 1
                )
            }
        }
    }
    val actionsLabel: @Composable () -> Unit = {
        Text("Actions", fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                s.log.lastOrNull() ?: "Journal vide",
                fontSize = if (landscape) 13.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f)
            )
            Text("Journal", fontSize = if (landscape) 13.sp else 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (showJournal) {
        val closeFocus = remember { FocusRequester() }
        AlertDialog(
            onDismissRequest = { showJournal = false },
            title = { Text("Journal") },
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
                ) { Text("Fermer") }
            },
            dismissButton = {
                if (s.log.isNotEmpty()) Row {
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("GB Flash Player Journal", s.log.joinToString("\n")))
                        Toast.makeText(ctx, "Journal copié", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.tvFocusPill()) { Text("Copier") }
                    TextButton(onClick = { vm.shareLog() }, modifier = Modifier.tvFocusPill()) { Text("Partager") }
                    TextButton(onClick = vm::clearLog, modifier = Modifier.tvFocusPill()) { Text("Effacer") }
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
                    // Panneau de droite FIXE (pas de défilement) : tout tient dans l'écran, rien ne bouge avec les flèches
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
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
            title = { Text("Quelle cartouche est insérée ?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choisis le type de la cartouche présente dans le lecteur. Un mauvais choix peut abîmer la " +
                                "cartouche (une GBA ne supporte que 3,3 V).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    CartMode.entries.forEach { m ->
                        Button(
                            onClick = { vm.connectAs(m) },
                            modifier = Modifier.fillMaxWidth().tvFocusPill()
                        ) { Text(m.label + if (m == CartMode.AGB) "  (3,3 V)" else "") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = vm::cancelConnect, modifier = Modifier.tvFocusPill()) { Text("Annuler") }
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
            title = { Text("Flasher la ROM ?") },
            text = {
                Text(
                    "« ${g.rom.name} » va être écrite sur la cartouche. " +
                            "Le contenu actuel de la cartouche sera effacé.\n\n" +
                            "Ne débranche rien pendant l'opération. Cela ne marche qu'avec une cartouche flashable."
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.flashRom(g); romToFlash = null }) { Text("Flasher") }
            },
            dismissButton = { TextButton(onClick = { romToFlash = null }) { Text("Annuler") } }
        )
    }
    s.saveConflict?.let { c ->
        AlertDialog(
            onDismissRequest = vm::dismissConflict,
            title = { Text("Sauvegarde différente") },
            text = {
                Text(
                    "Une sauvegarde locale existe déjà pour « ${c.romName} » " +
                            "(${c.localSize} o, modifiée le ${c.localDate}).\n\n" +
                            "Tu as peut-être joué sur l'émulateur sans la cartouche.\n\n" +
                            "Save cartouche : ${c.cartSize} o.\n\n" +
                            "Laquelle utiliser pour cette partie ?"
                )
            },
            confirmButton = {
                TextButton(onClick = vm::resolveConflictUseCart) { Text("Cartouche (à jour)") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = vm::resolveConflictKeepLocal) { Text("Locale (émulateur)") }
                    TextButton(onClick = vm::dismissConflict) { Text("Annuler") }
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
        title = { Text("Choisir la ROM à flasher") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text("Rechercher dans la bibliothèque") },
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())
                ) {
                    if (shown.isEmpty()) {
                        Text(
                            if (names.isEmpty()) "Aucune ROM de ce type dans la bibliothèque." else "Aucun résultat.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    shown.forEach { (g, title) ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onPick(g) }.padding(vertical = 8.dp)
                        ) {
                            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${g.rom.name} • ${g.rom.length() / 1024} Ko",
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GbaSavePicker(current: GbaSave, enabled: Boolean, onSelect: (GbaSave) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { if (enabled) open = it }) {
        OutlinedTextField(
            value = current.label + if (!current.readable) " (bientôt)" else "",
            onValueChange = {},
            readOnly = true,
            label = { Text("Type de sauvegarde GBA") },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            GbaSave.entries.filter { it != GbaSave.NONE }.forEach {
                DropdownMenuItem(
                    text = { Text(it.label + if (!it.readable) " (bientôt)" else "") },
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
        title = { Text(label.ifBlank { "Opération en cours…" }, fontWeight = FontWeight.Bold) },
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
                    "⚠ Ne débranche ni le lecteur ni la cartouche. Selon la taille du jeu et le lecteur, " +
                            "l'opération peut prendre plusieurs minutes.",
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
            TextButton(onClick = onCancel, modifier = Modifier.tvFocusPill()) { Text("Annuler") }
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
            ?: "(sans titre)"
    }
    val region = dbEntry?.region?.takeIf { it.isNotBlank() }
    val unofficial = dbEntry == null && sha1.isNotBlank()
    var showEdit by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var editRegion by remember { mutableStateOf("") }
    val pickImage = rememberCoverPicker { uri ->
        if (sha1.isNotBlank()) {
            if (CustomMeta.setImage(ctx, sha1, uri) == null)
                Toast.makeText(ctx, "Image illisible : choisis un fichier PNG ou JPG.", Toast.LENGTH_LONG).show()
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
                "Branche ton lecteur (GBxCart RW, Joey Jr, Epilogue GB Operator, ChisFlash Burner), puis « Connecter un lecteur » " +
                    "en haut à droite. ⚠ Lecteur déconnecté pour insérer ou retirer une cartouche. GBA = 3,3 V."
            else "Aucune cartouche identifiée. ⚠ Pour changer de cartouche : ⏏ (en haut à droite), change la cartouche, puis reconnecte."
            val texts: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!wide) Text("Cartouche", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text(if (connected) "Aucune cartouche" else "Aucun lecteur", fontSize = if (wide) 20.sp else 21.sp,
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
                            Text("Insérée", fontFamily = PixelFont, fontSize = 9.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                        }
                        Text("$typeLabel · ${cart.mapperName}", fontSize = 12.sp, lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cartouche insérée", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text(niceName, fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = editMod)
                    Text("$typeLabel · ${cart.mapperName}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            val saveLabel = when {
                cart.mode == CartMode.AGB && cart.gbaSave != GbaSave.NONE -> cart.gbaSave.label
                cart.saveSize >= 1024 -> "${cart.saveSize / 1024} Ko"
                cart.saveSize > 0 -> "${cart.saveSize} o"
                else -> "Pas de save"
            }
            val cartRomMo = cart.romSize / (1024.0 * 1024.0)
            val cartRomLabel = when {
                cart.romSize <= 0 -> "?"
                cartRomMo < 0.1 -> "${cart.romSize / 1024} Ko"
                kotlin.math.abs(cartRomMo - cartRomMo.toInt()) < 0.05 -> "${cartRomMo.toInt()} Mo"
                else -> String.format("%.1f Mo", cartRomMo).replace('.', ',')
            }
            val shownRegion = region ?: custom?.region?.takeIf { it.isNotBlank() }
            val chips: @Composable () -> Unit = {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(if (wide) 5.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(if (wide) 5.dp else 6.dp),
                    modifier = if (wide) Modifier.padding(horizontal = 2.dp) else Modifier
                ) {
                    MockChip("ROM $cartRomLabel", wide)
                    MockChip(if (saveLabel == "Pas de save") saveLabel else "Save $saveLabel", wide)
                    if (shownRegion != null) MockChip(shownRegion, wide)
                    when (origin) {
                        CartOrigin.OFFICIAL -> MockChip("Officielle", wide, Color(0xFF7BD88F), IconCheck)
                        CartOrigin.MAYBE_OFFICIAL -> MockChip("Peut-être officielle", wide)
                        CartOrigin.FLASH -> MockChip("Non officielle", wide, MaterialTheme.colorScheme.primary, IconWarning)
                        CartOrigin.UNKNOWN -> {}
                    }
                    if (!cart.headerOk) MockChip("En-tête invalide", wide, MaterialTheme.colorScheme.error, IconWarning)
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
            title = { Text("Personnaliser le jeu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Jeu hors base — infos enregistrées sur cet appareil. Touche le titre pour modifier.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        singleLine = true,
                        label = { Text("Nom affiché") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editRegion,
                        onValueChange = { editRegion = it },
                        singleLine = true,
                        label = { Text("Région") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { pickImage() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Choisir une jaquette") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    CustomMeta.setNameAndRegion(ctx, sha1, editName, editRegion)
                    customTick++
                    showEdit = false
                }) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { showEdit = false }) { Text("Annuler") }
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
            listOf("Tous", "GB", "GBC", "GBA", "Favoris").forEach { f -> FilterPill(f, filter == f, small = isLandscape) { filter = f } }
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
        val size = if (isLandscape) 38.dp else 40.dp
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
            0 -> squareButton(Modifier.focusRequester(viewFocus), IconList, "Affichage en liste", null) { refocusView = true; toggleView() }
            1 -> squareButton(Modifier.focusRequester(viewFocus), IconBand, "Affichage en bande", null) { refocusView = true; toggleView() }
            else -> squareButton(Modifier.focusRequester(viewFocus), IconGrid, "Affichage en grille", null) { refocusView = true; toggleView() }
        }
    }
    val importButton: @Composable () -> Unit = {
        squareButton(Modifier, null, "Importer", "+") { importer.launch(arrayOf("*/*")) }
    }

    val sheetGame = games.firstOrNull { it.name == sheetFor }
    if (sheetGame != null) {
        GameSheet(
            entry = sheetGame,
            favorite = sheetGame.name in favorites,
            onPlay = { onPlay(sheetGame.rom) },
            onSaves = { savesFor = sheetGame.name },
            onMusic = if (fr.alanpradet.fgbxplayer.music.MusicLibrary.supported(sheetGame)) ({ onOpenMusic(sheetGame) }) else null,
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
                    Text("Bibliothèque", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    val shape = RoundedCornerShape(6.dp)
                    // même bouton carré à icône que les autres affichages (icône = affichage suivant : grille)
                    Box(
                        Modifier.size(if (isLandscape) 38.dp else 40.dp).focusRequester(viewFocus).tvFocusGlow(shape).clip(shape)
                            .background(glassColor()).border(glassBorder(), shape).clickable { refocusView = true; toggleView() },
                        contentAlignment = Alignment.Center
                    ) { Icon(IconGrid, contentDescription = "Affichage en grille", tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(if (isLandscape) 18.dp else 20.dp)) }
                }
            },
            info = { g ->
                val ctx2 = LocalContext.current
                remember(g.rom.absolutePath) {
                    val romMo = g.rom.length() / (1024.0 * 1024.0)
                    val rom = if (romMo < 0.1) "${g.rom.length() / 1024} Ko" else if (kotlin.math.abs(romMo - romMo.toInt()) < 0.05) "${romMo.toInt()} Mo"
                        else String.format("%.1f Mo", romMo).replace('.', ',')
                    val save = if (g.save.exists()) "Save ${maxOf(1, ((g.save.length() + 1023) / 1024).toInt())} Ko" else "Pas de save"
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
        if (landscape) {
            // Paysage / télé (maquette) : titre 20, « N jeux » 10, recherche, affichage ; filtres en dessous ; écarts 10
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Bibliothèque", fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                searchField(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { viewButton(); importButton() }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp)) { filters() }
        } else {
            // Téléphone (maquette) : « N jeux » 10 au-dessus du titre 26 ; recherche 44 ; filtres 32 ; écarts 14
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Bibliothèque", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                }
                viewButton()
                importButton()
            }
            Spacer(Modifier.height(14.dp))
            searchField(Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp)) { filters() }
        }
        if (games.isEmpty()) {
            Text(
                "Aucune ROM. Importe un fichier ou dump une cartouche.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (shown.isEmpty()) {
            Text("Aucun jeu ne correspond à ta recherche.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (listMode) {
            androidx.compose.foundation.lazy.LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (landscape) 10.dp else 14.dp, bottom = 8.dp),
                modifier = Modifier.fillMaxSize().haloRoom(16.dp, 0.dp)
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
            // Grille scrollable de cartes (jaquette + infos)
            LazyVerticalGrid(
                // Écrans larges : 5 colonnes ; écrans « atypiques » (Retroid, quasi carrés, petits) :
                // colonnes adaptatives pour que les fiches restent lisibles.
                // Maquette : 5 colonnes en paysage, 2 au téléphone ; écart 10
                // Maquette « 2 rangées complètes » (télé) : 6 vignettes, écart 14 ; téléphone : 2 colonnes, écart 10
                columns = if (landscape) {
                    if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 760) GridCells.Fixed(6)
                    else GridCells.Adaptive(minSize = 120.dp)
                } else if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) GridCells.Fixed(2)
                else GridCells.Adaptive(minSize = 170.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 14.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(if (landscape) 14.dp else 10.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (landscape) 10.dp else 14.dp, bottom = 8.dp),
                modifier = Modifier.fillMaxSize().haloRoom(16.dp, 0.dp)
            ) {
                items(shown, key = { it.name }) { g ->
                    GameCard(
                        entry = g,
                        compact = landscape,
                        onPlay = { onPlay(g.rom) },
                        onExportRom = { pendingExport = g.rom; exporter.launch(g.rom.name) },
                        onShareRom = { vm.share(g.rom) },
                        onOpenSaves = { savesFor = g.name },
                        onDelete = { toDelete = g },
                        favorite = g.name in favorites,
                        onToggleFavorite = { toggleFavorite(g.name) }
                    )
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
            title = { Text("À quel jeu appartient cette save ?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "« $name » ne correspond à aucune ROM par son nom. Choisis le jeu :",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    if (games.isEmpty()) Text("Aucune ROM dans la bibliothèque.")
                    games.forEach { g ->
                        TextButton(
                            onClick = { vm.importSaveFor(g, uri, name); pendingSave = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(g.name, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingSave = null }) { Text("Annuler") } }
        )
    }
    toDelete?.let { g ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Supprimer ?") },
            text = { Text("« ${g.name} » et sa sauvegarde seront supprimés de l'application.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(g); toDelete = null }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Annuler") }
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
    if (!slot.exists) return "vide — nouvelle partie"
    val ko = (slot.file.length() + 1023) / 1024
    val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(slot.file.lastModified()))
    return "$ko Ko  •  $date"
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
        title = { Text("Sauvegardes", fontWeight = FontWeight.Bold) },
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
                    "« Jouer » utilise la save cochée. Touche une save pour la choisir.",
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
                                    DropdownMenuItem(text = { Text("Renommer") }, onClick = {
                                        menu = false; renameText = slot.name; renaming = slot
                                    })
                                    DropdownMenuItem(text = { Text("Exporter") }, onClick = {
                                        menu = false; onExport(slot)
                                    })
                                    DropdownMenuItem(text = { Text("Partager") }, onClick = {
                                        menu = false; onShare(slot)
                                    })
                                    DropdownMenuItem(
                                        text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
                                        onClick = { menu = false; deleting = slot }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onImport, shape = RoundedCornerShape(7.dp), modifier = Modifier.tvFocusGlow(7.dp).fillMaxWidth()) { Text("Importer une save") }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { vm.newSave(entry); tick++ },
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.fillMaxWidth().tvFocusGlow(7.dp)
                ) { Text("Nouvelle partie (save vide)") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Fermer") } }
    )

    renaming?.let { slot ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Renommer la save") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Nom") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameSave(entry, slot.name, renameText); renaming = null; tick++
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Annuler") } }
        )
    }
    deleting?.let { slot ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer cette save ?") },
            text = { Text("« ${slot.name} » sera supprimée définitivement.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteSave(entry, slot.name); deleting = null; tick++ }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun GameCard(
    entry: GameEntry,
    compact: Boolean,
    onPlay: () -> Unit,
    onExportRom: () -> Unit,
    onShareRom: () -> Unit,
    onOpenSaves: () -> Unit,
    onDelete: () -> Unit,
    favorite: Boolean? = null,
    onToggleFavorite: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val sha1 = remember(entry.rom.absolutePath) { BoxArt.headerSha1(entry.rom).orEmpty() }
    val isGba = entry.rom.extension.equals("gba", true)
    val dbEntry = remember(sha1) {
        if (sha1.isBlank()) null else BoxArt.lookupBySha1(ctx, sha1, isGba)
    }
    var customTick by remember { mutableStateOf(0) }
    val custom = remember(sha1, customTick) {
        if (sha1.isBlank()) null else CustomMeta.get(ctx, sha1)
    }
    var cover by remember(entry.rom.absolutePath, customTick) {
        mutableStateOf(
            CustomMeta.imageFile(ctx, sha1)
                ?: BoxArt.cachedPath(ctx, entry.rom)
        )
    }
    val title = remember(sha1, customTick, dbEntry) {
        custom?.name?.takeIf { it.isNotBlank() }
            ?: dbEntry?.displayName?.takeIf { it.isNotBlank() }
            ?: BoxArt.displayName(ctx, entry.rom, entry.name)
    }
    val unofficial = dbEntry == null && sha1.isNotBlank()
    var showEdit by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var editRegion by remember { mutableStateOf("") }
    val pickImage = rememberCoverPicker { uri ->
        if (sha1.isNotBlank()) {
            if (CustomMeta.setImage(ctx, sha1, uri) == null)
                Toast.makeText(ctx, "Image illisible : choisis un fichier PNG ou JPG.", Toast.LENGTH_LONG).show()
            customTick++
        }
    }
    LaunchedEffect(entry.rom.absolutePath, customTick) {
        if (cover == null && custom?.imageFile == null) {
            cover = BoxArt.getOrFetch(ctx, entry.rom)
        }
    }

    // ── Navigation TV « bloc par bloc » ──
    // Les flèches passent de jeu en jeu (la carte entière est sélectionnée). OK entre dans la carte :
    // les flèches circulent alors entre jaquette, nom, Jouer et corbeille. Retour ressort au niveau carte.
    // Sur téléphone / tactile : comportement inchangé (tous les éléments directement accessibles).
    val tv = remember { fr.alanpradet.fgbxplayer.data.Prefs.isTelevision(ctx) }
    var entered by remember { mutableStateOf(!tv) }
    val cardFocus = remember { FocusRequester() }
    val firstInner = remember { FocusRequester() }
    // Les éléments internes ne sont sélectionnables que « dans » la carte (lu au moment du déplacement)
    val inner = Modifier.focusProperties { canFocus = entered }
    val cardNav = if (!tv) Modifier else Modifier
        .onFocusChanged { if (!it.hasFocus) entered = false }   // sortie de la carte (vers un autre jeu)
        .onPreviewKeyEvent { e ->
            when {
                !entered && e.key in listOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter) -> {
                    if (e.type == KeyEventType.KeyUp) {
                        entered = true
                        try { firstInner.requestFocus() } catch (_: Exception) { entered = false }
                    }
                    true
                }
                entered && e.key == Key.Back -> {
                    if (e.type == KeyEventType.KeyUp) {
                        entered = false
                        try { cardFocus.requestFocus() } catch (_: Exception) {}
                    }
                    true   // Retour ne quitte pas l'écran : il ressort seulement de la carte
                }
                else -> false
            }
        }
        .tvFocusGlow(RoundedCornerShape(if (compact) 4.dp else 4.5.dp))
        .focusRequester(cardFocus)
        .focusProperties { canFocus = !entered }
        .focusable()

    // Vignette = maquette « Bibliothèque … — jaquettes carrées » validée, À LA LETTRE.
    // Encart CARRÉ (la jaquette le remplit exactement), badge console en haut à gauche, rien d'autre sur l'image.
    // Sous l'image : titre (2 lignes) + bouton rond ▶ orange + ⋮ à côté.
    // Téléphone : rayon 18, marge 10, écart 8, titre 13, ▶ 30, image rayon 12.
    // Paysage / télé : rayon 16, marge 8, écart 6, titre 12, ▶ 26, image rayon 10.
    var menu by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(if (compact) 8.dp else 9.dp)
    val coverShape = RoundedCornerShape(if (compact) 5.dp else 6.dp)
    val playSize = if (compact) 24.dp else 30.dp
    Column(
        // Pas de .clip() : il coupait le halo des boutons
        Modifier.fillMaxWidth().then(cardNav).background(glassColor(), cardShape).border(glassBorder(), cardShape)
            .padding(if (compact) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(inner)
                .tvFocusGlow(coverShape)
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            val file = cover
            if (file != null) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(file).crossfade(true).build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                NoCoverArt(title, Modifier.fillMaxSize(), gba = isGba)
            }
            ConsoleBadge(entry.rom.extension, Modifier.align(Alignment.TopStart).padding(if (compact) 6.dp else 8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 12.sp else 13.sp,
                lineHeight = if (compact) 15.sp else 16.sp,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier.size(playSize).focusRequester(firstInner).then(inner).tvFocusGlow(CircleShape).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary).clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Jouer", tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(playSize / 2 + 2.dp))
            }
            Box {
                Box(
                    Modifier.width(20.dp).height(playSize).then(inner).tvFocusGlow(4.dp).clip(RoundedCornerShape(4.dp))
                        .clickable { menu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(IconMore, contentDescription = "Plus d'options", tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp))
                }
                GameMenu(
                    expanded = menu, onDismiss = { menu = false }, unofficial = unofficial,
                    onOpenSaves = onOpenSaves, onExportRom = onExportRom, onShareRom = onShareRom,
                    onCustomize = {
                        editName = title
                        editRegion = custom?.region.orEmpty()
                        showEdit = true
                    },
                    onDelete = onDelete,
                    favorite = favorite, onToggleFavorite = onToggleFavorite
                )
            }
        }
    }
    if (showEdit && sha1.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Personnaliser le jeu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Jeu hors base — touche le titre pour modifier.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        singleLine = true,
                        label = { Text("Nom affiché") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editRegion,
                        onValueChange = { editRegion = it },
                        singleLine = true,
                        label = { Text("Région") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { pickImage() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Choisir une jaquette") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    CustomMeta.setNameAndRegion(ctx, sha1, editName, editRegion)
                    customTick++
                    showEdit = false
                }) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { showEdit = false }) { Text("Annuler") }
            }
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
        status = "Export en cours…"
        Thread {
            val r = Backup.exportTo(ctx, uri)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = false
                status = r.fold(
                    onSuccess = { n -> "Export terminé ($n ROM + saves / jaquettes / noms)." },
                    onFailure = { e -> "Échec export : ${e.message}" }
                )
            }
        }.start()
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        status = "Import en cours…"
        Thread {
            val r = Backup.importFrom(ctx, uri)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = false
                vm.refreshLibrary()
                status = r.fold(
                    onSuccess = { n -> "Import terminé ($n ROM). Bibliothèque actualisée." },
                    onFailure = { e -> "Échec import : ${e.message}" }
                )
            }
        }.start()
    }

    // Refonte V1 : sections en cartes « verre » ; paysage / télé = 2 colonnes (réglages | à propos)
    val landscapeSettings = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val adv by vm.ui.collectAsStateWithLifecycle()
    val backupSection: @Composable () -> Unit = {
        SettingsCard("Sauvegarde de l'application") {
            Text(
                "Exporte ou restaure ROM, sauvegardes, jaquettes et noms personnalisés (fichier ZIP). Utile pour changer d'appareil.",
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
                ) { Text("Exporter (ZIP)", textAlign = TextAlign.Center) }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    enabled = !busy,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).tvFocusGlow(7.dp)
                ) { Text("Récupérer (ZIP)", textAlign = TextAlign.Center) }
            }
            status?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    val themeSection: @Composable () -> Unit = {
        SettingsCard("Thème") {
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
        SettingsCard("Fond d'écran") {
            Row(Modifier.haloRoom().horizontalScroll(rememberScrollState()).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WALLPAPERS.forEachIndexed { i, (res, name) ->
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
    val advancedSection: @Composable () -> Unit = {
        // [GB Flash Player] Outils avancés (suggestion testeur) : le test mémoire n'encombre pas l'écran principal
        SettingsCard("Outils avancés") {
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
                    Text("Afficher les outils avancés", fontWeight = FontWeight.Medium)
                    Text(
                        "Ajoute « Tester la mémoire de sauvegarde » dans l'accueil.",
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
        SettingsCard("À propos") {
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
        Text("Version Android — Éditeur : AlanPradet")
        Text("Ce programme vous est proposé et distribué par l'équipe du Discord : Game Boy - Jeux, Homebrews, Mods.")
        // [GB Flash Player] Remerciements aux testeurs
        Text(
            "Remerciements\n" +
                "Un grand merci à Binc, Mister Chocos, GBrew (Smalink) et Mugen pour leurs tests et leurs idées : " +
                "ils ont permis d'améliorer grandement les fonctionnalités et d'aider à développer l'application. 💛",
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable()
        )
        // [GB Flash Player] Télécommande : chaque paragraphe est sélectionnable, sinon la page ne défile pas
        // jusqu'en bas (le défilement suit le focus, et un simple texte n'en reçoit pas).
        val aboutText = (
            "Licence : GNU GPL v3.\n\n" +
                    "Lecteurs de cartouches\n" +
                    "• GBxCart RW : protocole porté de FlashGBX © Lesserkuma (GPL v3), y compris les définitions de " +
                    "cartouches flash (flashcarts).\n" +
                    "• ChisFlash Burner : protocole beggar_socket © tautcony.\n" +
                    "• Epilogue GB Operator : documentation officielle d'Epilogue (epilogue.co/developers : SDK et " +
                    "protocole USB), captures USB du logiciel Playback faites par Mister Chocos, et gbopyrator (N0ciple) " +
                    "pour l'ancien firmware 9.x.\n" +
                    "• USB série : usb-serial-for-android © mik3y (MIT).\n\n" +
                    "Émulation\n" +
                    "• LibretroDroid © Filippo Scognamiglio / Swordfish90 (GPL v3) — version modifiée pour " +
                    "GB Flash Player (corrections audio : cadence, filtre anti-repliement, limiteur, Super Game Boy).\n" +
                    "• Cœur Gambatte © sinamas et contributeurs libretro (GPL v2).\n" +
                    "• Cœur mGBA © Vicki Pfau et contributeurs (MPL 2.0).\n" +
                    "• Oboe © Google (Apache 2.0) et libretro-common © équipe RetroArch / libretro (MIT).\n\n" +
                    "Musique des jeux\n" +
                    "• gbsplay © Tobias Diedrich, Christian Garbs et contributeurs (GPL v1 ou ultérieure) — version " +
                    "modifiée pour GB Flash Player (jeu entier, recherche automatique des morceaux).\n" +
                    "• GB2MID © turboboy215 (GPL v3) — liste des jeux et de leurs moteurs son, méthode de lecture des " +
                    "tables de musiques Game Freak (Pokémon 1re génération).\n" +
                    "• agbplay © ipatix (LGPL v3) et fmt © Victor Zverovich (MIT) — musique des jeux GBA (moteur MP2K).\n" +
                    "• Smalink (GBrew.fr) — GBMusicTest : intégration d'agbplay (pont vers l'appli, retouches pour Android) " +
                    "reprise pour la musique des jeux GBA.\n\n" +
                    "Bases de données et images\n" +
                    "• Jeux : projet No-Intro (no-intro.org), intégré via les bases FlashGBX.\n" +
                    "• Jaquettes : Libretro Thumbnails (thumbnails.libretro.com / libretro-thumbnails).\n\n" +
                    "Interface\n" +
                    "• Jetpack Compose / AndroidX © Google et Kotlin © JetBrains (Apache 2.0).\n" +
                    "• Coil © Coil Contributors (Apache 2.0).\n" +
                    "• Police Silkscreen © The Silkscreen Project Authors (SIL Open Font License 1.1).\n" +
                    "• Logo : Discord « Game Boy - Jeux, Homebrews, Mods ». Fonds d'écran dessinés pour GB Flash Player.")
        aboutText.split("\n\n").forEach { para ->
            Text(para, modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable())
        }
        Text(
            "Test « Cartouche officielle » : il est fait électriquement (aucune puce flash réinscriptible) et sur " +
                    "l'en-tête du jeu (logo Nintendo, sommes de contrôle). Comme pour les autres lecteurs du marché, " +
                    "il est indicatif et non garanti : une contrefaçon sans puce flash, avec un en-tête copié à " +
                    "l'identique, ne peut pas être distinguée par logiciel. Seul l'examen du circuit imprimé de la " +
                    "cartouche permet une certitude.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(2.dp)).focusable()
        )
        Text(
            "Game Boy, Game Boy Color et Game Boy Advance sont des marques de Nintendo. Ce logiciel n'est pas affilié à Nintendo. N'utilise que des ROM issues de tes propres cartouches.",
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
                Text("Paramètres", fontFamily = PixelFont, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                backupSection(); themeSection(); wallpaperSection(); advancedSection()
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().haloRoom().verticalScroll(aboutScroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) { aboutSection() }
        }
    } else {
        val portraitScroll = rememberScrollState()
        Column(
            Modifier.fillMaxSize().verticalScroll(portraitScroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            backupSection(); themeSection(); wallpaperSection(); advancedSection(); aboutSection()
        }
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
                    "Aucune application pour choisir une image sur cet appareil. Installe un gestionnaire de fichiers " +
                        "(par ex. « X-plore » ou « Files » depuis le Play Store), puis réessaie.",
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
    // Écran étroit (téléphone en portrait) : boutons sous le titre, sinon le titre n'a plus de place
    val narrow = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    val buttons: @Composable () -> Unit = {
        Button(
            onClick = onPlay,
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.height(36.dp).tvFocusGlow(6.dp)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Jouer")
        }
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
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            when (entry.rom.extension.lowercase()) { "gba" -> "Game Boy Advance"; "gbc" -> "Game Boy Color"; else -> "Game Boy" },
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    // Pas de Card (elle découpe son contenu et coupait le halo des boutons) : fond « verre » dessiné sans découpe
    val rowShape = RoundedCornerShape(10.dp)
    Box(Modifier.fillMaxWidth().background(glassColor(), rowShape).border(glassBorder(), rowShape)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(if (narrow) 56.dp else 48.dp).clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) AsyncImage(
                    model = cover, contentDescription = title,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                ) else NoCoverArt(title, Modifier.fillMaxSize(), gba = isGba)
            }
            if (narrow) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    texts()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { buttons() }
                }
            } else {
                Column(Modifier.weight(1f)) { texts() }
                buttons()
            }
        }
    }
    if (showEdit && sha1.isNotBlank()) {
        var editName by remember { mutableStateOf(title) }
        var editRegion by remember { mutableStateOf(CustomMeta.get(ctx, sha1)?.region.orEmpty()) }
        val pickImage = rememberCoverPicker { uri ->
            if (CustomMeta.setImage(ctx, sha1, uri) == null)
                Toast.makeText(ctx, "Image illisible : choisis un fichier PNG ou JPG.", Toast.LENGTH_LONG).show()
            tick++
        }
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Personnaliser le jeu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName, onValueChange = { editName = it }, singleLine = true,
                        label = { Text("Nom affiché") }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editRegion, onValueChange = { editRegion = it }, singleLine = true,
                        label = { Text("Région") }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { pickImage() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Choisir une jaquette")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    CustomMeta.setNameAndRegion(ctx, sha1, editName, editRegion)
                    tick++
                    showEdit = false
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text("Annuler") } }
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
                Toast.makeText(ctx, "Aucune application pour partager ce fichier.", Toast.LENGTH_LONG).show()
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
                                    Toast.makeText(ctx, "Partage impossible : ${e.message}", Toast.LENGTH_LONG).show()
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
