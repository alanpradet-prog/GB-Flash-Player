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

/** Placeholder jaquette : mini cartouche Game Boy. */
@Composable
private fun CartPlaceholder(modifier: Modifier = Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // pastille label haut
            Box(
                Modifier
                    .padding(bottom = 6.dp)
                    .size(width = 36.dp, height = 10.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
            // corps cartouche
            Box(
                Modifier
                    .size(width = 48.dp, height = 40.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(width = 32.dp, height = 18.dp)
                        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GbFlashPlayerApp(vm: AppViewModel, onPlay: (File) -> Unit) {
    val s by vm.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.PANEL) }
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

    // [GB Flash Player] Fond du jeu : écran titre (Libretro Thumbnails) de la cartouche identifiée, flouté ;
    // change avec la cartouche, revient au fond de base sans cartouche / à la déconnexion.
    val bgCtx = LocalContext.current
    val cartSha = s.cart?.headerSha1.orEmpty()
    val cartIsGba = s.cart?.mode == CartMode.AGB
    var gameBackdrop by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(cartSha) {
        gameBackdrop = if (cartSha.isBlank()) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            fr.alanpradet.fgbxplayer.data.TitleArt.getOrFetchBySha1(bgCtx, cartSha, cartIsGba)?.let { loadBlurredBackdrop(it) }
        }
    }
    Box(Modifier.fillMaxSize()) {
    AppBackground(gameBackdrop = gameBackdrop)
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
            val barShape = RoundedCornerShape(barHeight / 2)
            val itemShape = RoundedCornerShape((barHeight - 10.dp) / 2)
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
                            .tvFocusGlow(18.dp)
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
                Tab.LIBRARY -> LibraryScreen(vm, s.games, onPlay)
                Tab.MUSIC -> MusicScreen()
                Tab.SETTINGS -> SettingsScreen(vm, theme)
            }
        }
    }
    }
}

/** Note de musique (onglet Musique). */
private val MusicNoteIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MusicNote", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
    ).addPath(
        pathData = androidx.compose.ui.graphics.vector.addPathNodes(
            "M12 3v10.55c-0.59-0.34-1.27-0.55-2-0.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z"
        ),
        fill = SolidColor(Color.Black)
    ).build()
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

// ============================================================ Musique (à venir)
/** [GB Flash Player] Onglet Musique : emplacement prévu pour le lecteur de musiques des jeux copiés (à venir). */
@Composable
private fun MusicScreen() {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(glassColor())
                .border(glassBorder(), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(TabMusicIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            Text("Musique", fontFamily = PixelFont, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            Text(
                "Bientôt : écoute les musiques de tes jeux copiés depuis tes cartouches et crée tes playlists.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(text, fontSize = 11.sp, color = color, maxLines = 1)
    }
}

/** Tuile d'action « verre » (maquette V1) : icône dans une pastille orange, titre, explication sur 2 lignes. */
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
    val shape = RoundedCornerShape(18.dp)
    val a = if (enabled) 1f else 0.45f
    val base = modifier
        .tvFocusGlow(18.dp)
        .clip(shape)
        .background(glassColor())
        .border(glassBorder(), shape)
        .clickable(enabled = enabled, onClick = onClick)
    val badge: @Composable () -> Unit = {
        Box(
            Modifier.size(if (horizontal) 40.dp else 36.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f * a)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = a), modifier = Modifier.size(20.dp))
        }
    }
    val texts: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = a)
            )
            Text(
                hint, fontSize = 12.sp, maxLines = 2, minLines = hintLines, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = a)
            )
        }
    }
    if (horizontal) {
        // Paysage / télé / tuile large : texte à droite de l'icône (maquette télé)
        Row(
            base.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) { badge(); texts() }
    } else {
        Column(base.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { badge(); texts() }
    }
}

/**
 * En-tête de l'accueil (maquette) : logo + nom de l'appli + pastille du lecteur.
 * Sans lecteur : point rouge « Connecter un lecteur » (prise) = connecter. Avec lecteur : nom, firmware en petit, ⏏ = déconnecter.
 */
@Composable
private fun PanelHeader(connected: Boolean, deviceLabel: String, busy: Boolean, onEject: () -> Unit, onConnect: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(fr.alanpradet.fgbxplayer.R.drawable.logo_appli),
            contentDescription = null,
            modifier = Modifier.size(34.dp)
        )
        Text(
            "GB Flash Player", fontFamily = PixelFont, fontSize = 16.sp, maxLines = 1,
            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f)
        )
        val shape = RoundedCornerShape(14.dp)
        val name = if (connected) deviceLabel.substringBefore(" —") else "Connecter un lecteur"
        val detail = if (connected && deviceLabel.contains(" — ")) deviceLabel.substringAfter(" — ") else ""
        Row(
            Modifier
                .widthIn(max = 280.dp)
                .tvFocusGlow(14.dp)
                .clip(shape)
                .background(glassColor())
                .border(glassBorder(), shape)
                .clickable(enabled = !busy, onClick = if (connected) onEject else onConnect)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(8.dp).clip(CircleShape)
                    .background(if (connected) Color(0xFF7BD88F) else MaterialTheme.colorScheme.error)
            )
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    name, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (detail.isNotBlank()) Text(
                    detail, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (connected) IconEject else IconPlug,
                contentDescription = if (connected) "Déconnecter le lecteur" else "Connecter un lecteur",
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)
            )
        }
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
            .clip(RoundedCornerShape(8.dp))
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
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .height(34.dp)
            .tvFocusGlow(16.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else glassColor())
            .border(if (selected) androidx.compose.foundation.BorderStroke(0.dp, Color.Transparent) else glassBorder(), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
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
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xB30B0B0E)).padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/**
 * Menu ⋮ d'un jeu — le même en grille et en liste : sauvegardes (choisir, importer, exporter, partager),
 * exporter / partager la ROM, personnaliser (jeux hors base), supprimer.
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
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Sauvegardes (choisir, importer, exporter, partager)") }, onClick = { onDismiss(); onOpenSaves() })
        DropdownMenuItem(text = { Text("Exporter la ROM") }, onClick = { onDismiss(); onExportRom() })
        DropdownMenuItem(text = { Text("Partager la ROM") }, onClick = { onDismiss(); onShareRom() })
        if (unofficial) DropdownMenuItem(text = { Text("Personnaliser (nom, jaquette)") }, onClick = { onDismiss(); onCustomize() })
        DropdownMenuItem(
            text = { Text("Supprimer", color = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onDelete() }
        )
    }
}

/** Bouton ⋮ (ouvre [GameMenu]). */
@Composable
private fun MoreButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.size(36.dp).tvFocusGlow(12.dp).clip(shape).background(glassColor()).border(glassBorder(), shape)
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

    val playButton: @Composable () -> Unit = {
        // Refonte V1 : gros bouton orange, comme la maquette
        Button(
            onClick = vm::playFromCartridge,
            enabled = ready,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).tvFocusGlow(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Jouer depuis la cartouche", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }

    val cartInfo: @Composable () -> Unit = {
        CartridgeCard(
            cart = s.cart,
            games = s.games,
            busy = s.busy,
            busyLabel = s.busyLabel,
            progress = s.progress,
            onCancel = vm::cancel,
            origin = s.cartOrigin
        )
    }

    val actions: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Actions", fontFamily = PixelFont, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp))
            // Mêmes actions et mêmes conditions qu'avant, en tuiles 2 × 2
            val romFlashable = s.cartOrigin != CartOrigin.OFFICIAL && s.cartOrigin != CartOrigin.MAYBE_OFFICIAL
            val romHint = when {
                s.isGbOperator -> "Pas encore dispo avec le GB Operator"
                s.cartOrigin == CartOrigin.OFFICIAL -> "Cartouche officielle : non réinscriptible"
                s.cartOrigin == CartOrigin.MAYBE_OFFICIAL -> "Cartouche non réinscriptible"
                else -> "Cartouches réinscriptibles"
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(IconBackupRom, "Backup ROM", "Copier le jeu dans la bibliothèque", ready, vm::dumpRom, Modifier.weight(1f).fillMaxHeight(), landscape)
                ActionTile(IconBackupSave, "Backup save", "Copier la sauvegarde", ready, vm::backupSave, Modifier.weight(1f).fillMaxHeight(), landscape)
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(IconFlashSave, "Flasher la save", "Écrire une save sur la cartouche", ready, { vm.restoreSave() }, Modifier.weight(1f).fillMaxHeight(), landscape)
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

    // Refonte V1 : journal en une ligne (dernier message) ; le journal complet s'ouvre dans une fenêtre.
    // La ligne est toujours sélectionnable à la télécommande, même quand les tuiles sont grisées.
    var showJournal by remember { mutableStateOf(false) }
    val journal: @Composable () -> Unit = {
        val shape = RoundedCornerShape(16.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .tvFocusGlow(16.dp)
                .clip(shape)
                .background(glassColor())
                .border(glassBorder(), shape)
                .clickable { showJournal = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(8.dp).clip(CircleShape).background(
                    if (s.log.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF7BD88F)
                )
            )
            Text(
                s.log.lastOrNull() ?: "Journal vide",
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text("Journal", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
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
        // Paysage : deux colonnes. Gauche = lecteur / jouer / infos ; droite = en-tête, actions, journal.
        // Télécommande : quand la sélection revient à gauche, la colonne de droite remonte tout en haut.
        val rightScroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .onFocusChanged { if (it.hasFocus) scope.launch { rightScroll.animateScrollTo(0) } }
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sans lecteur : « Connecter » d'abord ; avec lecteur : la cartouche d'abord (maquette)
                cartInfo(); playButton(); connection()
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rightScroll),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PanelHeader(s.connected, s.deviceLabel, s.busy, vm::disconnect, vm::requestConnect)
                actions(); journal()
            }
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PanelHeader(s.connected, s.deviceLabel, s.busy, vm::disconnect, vm::requestConnect)
            cartInfo(); playButton(); connection()
            actions(); journal()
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
                        .clip(RoundedCornerShape(8.dp))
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

    // Refonte V1 (maquette) : jaquette, « Cartouche insérée », titre, type · mapper, puis pastilles avec icônes
    // (ROM, save, région, officielle / non officielle).
    Card(
        colors = CardDefaults.cardColors(containerColor = glassColor(), contentColor = MaterialTheme.colorScheme.onSurface), border = glassBorder(), shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (cart == null) {
                Text("Cartouche", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                Text("Aucune cartouche identifiée.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Elle apparaîtra ici (jaquette, titre, ROM, save) dès que le lecteur sera connecté.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val wide = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                    android.content.res.Configuration.ORIENTATION_LANDSCAPE
                val coverBox: @Composable (Modifier) -> Unit = { m ->
                    Box(
                        m.clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val file = cover
                        if (file != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(ctx).data(file).crossfade(true).build(),
                                contentDescription = niceName,
                                // Jaquette entière (pas rognée) quand elle est grande
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CartPlaceholder(Modifier.fillMaxSize())
                        }
                    }
                }
                val typeLabel = when {
                    cart.mode == CartMode.AGB -> "Game Boy Advance"
                    cart.cgb -> "Game Boy Color"
                    else -> "Game Boy"
                }
                val titleBlock: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Cartouche insérée", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        Text(
                            niceName,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 24.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (unofficial) Modifier.clickable {
                                editName = niceName
                                editRegion = custom?.region.orEmpty()
                                showEdit = true
                            } else Modifier
                        )
                        Text(
                            "$typeLabel · ${cart.mapperName}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Jaquette CARRÉE (les jaquettes Game Boy sont au format 1:1) : grande en télé / paysage
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    coverBox(Modifier.size(if (wide) 176.dp else 110.dp))
                    Box(Modifier.weight(1f)) { titleBlock() }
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
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    IconChip(IconFlashRom, "ROM $cartRomLabel")
                    IconChip(IconBackupSave, if (saveLabel == "Pas de save") saveLabel else "Save $saveLabel")
                    if (shownRegion != null) IconChip(IconRegion, shownRegion)
                    when (origin) {
                        CartOrigin.OFFICIAL -> IconChip(IconCheck, "Officielle", Color(0xFF9BE3AB))
                        CartOrigin.MAYBE_OFFICIAL -> IconChip(IconCheck, "Peut-être officielle", MaterialTheme.colorScheme.onSurfaceVariant)
                        CartOrigin.FLASH -> IconChip(IconWarning, "Non officielle", MaterialTheme.colorScheme.primary)
                        CartOrigin.UNKNOWN -> {}
                    }
                    if (!cart.headerOk) IconChip(IconWarning, "En-tête invalide", MaterialTheme.colorScheme.error)
                }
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
private fun LibraryScreen(vm: AppViewModel, games: List<GameEntry>, onPlay: (File) -> Unit) {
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
    var listMode by remember { mutableStateOf(viewPrefs.getBoolean("list", false)) }
    fun toggleView() { listMode = !listMode; viewPrefs.edit().putBoolean("list", listMode).apply() }

    // Refonte V1 (maquette) : recherche + filtres par console ; mêmes fonctions qu'avant (Importer, grille / liste)
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Tous") }
    val names = remember(games) { games.associate { it.name to BoxArt.displayName(ctx, it.rom, it.name) } }
    val shown = games.filter { g ->
        val ext = g.rom.extension.lowercase()
        val okFilter = when (filter) { "GB" -> ext == "gb"; "GBC" -> ext == "gbc"; "GBA" -> ext == "gba"; else -> true }
        okFilter && (query.isBlank() || (names[g.name] ?: g.name).contains(query, ignoreCase = true) ||
            g.name.contains(query, ignoreCase = true))
    }
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val searchField: @Composable (Modifier) -> Unit = { m ->
        val shape = RoundedCornerShape(14.dp)
        Row(
            m.height(42.dp).tvFocusGlow(14.dp).clip(shape).background(glassColor()).border(glassBorder(), shape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(IconSearch, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Rechercher un jeu", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) Text(
                "✕", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape).clickable { query = "" }.padding(4.dp)
            )
        }
    }
    val filters: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Tous", "GB", "GBC", "GBA").forEach { f -> FilterPill(f, filter == f) { filter = f } }
        }
    }
    val viewButton: @Composable () -> Unit = {
        val shape = RoundedCornerShape(12.dp)
        Box(
            Modifier.size(42.dp).tvFocusGlow(12.dp).clip(shape).background(glassColor()).border(glassBorder(), shape)
                .clickable { toggleView() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (listMode) IconGrid else IconList, contentDescription = if (listMode) "Affichage en grille" else "Affichage en liste",
                tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
    }
    val importButton: @Composable () -> Unit = {
        Button(
            onClick = { importer.launch(arrayOf("*/*")) },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier.height(42.dp).tvFocusGlow(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        ) { Text("+ Importer", fontWeight = FontWeight.SemiBold) }
    }

    Column(
        // Pas de marge en bas : la liste défile jusqu'à la barre du bas (sinon une bande noire masque le dernier jeu)
        Modifier.fillMaxSize().padding(
            start = 12.dp, end = 12.dp,
            top = if (isLandscape) 8.dp else 12.dp
        )
    ) {
        val landscape = isLandscape
        if (landscape) {
            // Paysage / télé : tout sur une ligne (titre, recherche, filtres, affichage, importer)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Bibliothèque", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                searchField(Modifier.weight(1f))
                filters()
                viewButton()
                importButton()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("${games.size} jeux", fontFamily = PixelFont, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Bibliothèque", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                viewButton()
                importButton()
            }
            Spacer(Modifier.height(10.dp))
            searchField(Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState())) { filters() }
        }
        Spacer(Modifier.height(10.dp))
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
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(shown.size, key = { shown[it].name }) { i ->
                    val g = shown[i]
                    GameListRow(
                        entry = g,
                        onPlay = { onPlay(g.rom) },
                        onOpenSaves = { savesFor = g.name },
                        onExportRom = { pendingExport = g.rom; exporter.launch(g.rom.name) },
                        onShareRom = { vm.share(g.rom) },
                        onDelete = { toDelete = g }
                    )
                }
            }
        } else {
            // Grille scrollable de cartes (jaquette + infos)
            LazyVerticalGrid(
                // Écrans larges : 5 colonnes ; écrans « atypiques » (Retroid, quasi carrés, petits) :
                // colonnes adaptatives pour que les fiches restent lisibles.
                columns = if (landscape) {
                    if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 760) GridCells.Fixed(5)
                    else GridCells.Adaptive(minSize = 120.dp)
                } else GridCells.Adaptive(minSize = 150.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(shown, key = { it.name }) { g ->
                    GameCard(
                        entry = g,
                        compact = landscape,
                        onPlay = { onPlay(g.rom) },
                        onExportRom = { pendingExport = g.rom; exporter.launch(g.rom.name) },
                        onShareRom = { vm.share(g.rom) },
                        onOpenSaves = { savesFor = g.name },
                        onDelete = { toDelete = g }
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
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.selectSave(entry, slot.name); tick++ },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = slot.active, onClick = { vm.selectSave(entry, slot.name); tick++ })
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
                        if (slot.exists) {
                            Box {
                                TextButton(onClick = { menu = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("⋮", fontSize = 20.sp)
                                }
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
                OutlinedButton(onClick = onImport, modifier = Modifier.tvFocusPill().fillMaxWidth()) { Text("Importer une save") }
                OutlinedButton(
                    onClick = { vm.newSave(entry); tick++ },
                    modifier = Modifier.fillMaxWidth().tvFocusPill()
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
    onDelete: () -> Unit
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
        .tvFocusGlow(RoundedCornerShape(12.dp))
        .focusRequester(cardFocus)
        .focusProperties { canFocus = !entered }
        .focusable()

    Card(
        colors = CardDefaults.cardColors(containerColor = glassColor(), contentColor = MaterialTheme.colorScheme.onSurface), border = glassBorder(),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().then(cardNav)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Jaquette : toujours = jouer
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .focusRequester(firstInner)
                    .then(inner)
                    .tvFocusGlow(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                val file = cover
                if (file != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(ctx)
                            .data(file)
                            .crossfade(true)
                            .build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CartPlaceholder(Modifier.fillMaxSize())
                }
                ConsoleBadge(entry.rom.extension, Modifier.align(Alignment.TopStart).padding(6.dp))
                // [GB Flash Player] Petit crayon discret dans le coin (jeux hors base uniquement) : personnaliser
                // le nom et la jaquette. Le reste de la jaquette lance toujours le jeu.
                if (unofficial) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(26.dp)
                            .then(inner)
                            .tvFocusGlow(13.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable {
                                editName = title
                                editRegion = custom?.region.orEmpty()
                                showEdit = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Personnaliser", tint = Color.White,
                            modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Titre : 2 lignes fixes ; clic = perso si hors base
            Text(
                title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
                modifier = if (unofficial) inner.tvFocusGlow(6.dp).clip(RoundedCornerShape(6.dp)).clickable {
                    editName = title
                    editRegion = custom?.region.orEmpty()
                    showEdit = true
                } else Modifier
            )
            // Infos détaillées : masquées en paysage (carte épurée : jaquette, titre, Jouer, corbeille)
            if (!compact) {
                // Région (base ou perso)
                val libRegion = dbEntry?.region?.takeIf { it.isNotBlank() }
                    ?: custom?.region?.takeIf { it.isNotBlank() }
                if (libRegion != null) {
                    Text(
                        libRegion,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    // réserve la même hauteur que les cartes avec région
                    Text(" ", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                // Nom du fichier ROM en petit
                Text(
                    entry.rom.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Tailles : ROM en Mo, save en Ko
                val saveKo = if (entry.save.exists()) {
                    val ko = (entry.save.length() + 1023) / 1024
                    if (ko < 1) "1 Ko" else "$ko Ko"
                } else "—"
                val romMo = entry.rom.length() / (1024.0 * 1024.0)
                val romLabel = when {
                    romMo < 0.1 -> "${entry.rom.length() / 1024} Ko"
                    kotlin.math.abs(romMo - romMo.toInt()) < 0.05 -> "${romMo.toInt()} Mo"
                    else -> String.format("%.1f Mo", romMo).replace('.', ',')
                }
                // Tailles en petit (les actions sont dans le menu ⋮ : sauvegardes, exporter, partager, supprimer)
                Text(
                    "ROM $romLabel · Save $saveKo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // Actions : Jouer + menu ⋮ (sauvegardes, exporter, partager, personnaliser, supprimer) — aussi en paysage
            var menu by remember { mutableStateOf(false) }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Fiche étroite : le bouton ne garde que le triangle ▶ (le texte « Jouer » disparaîtrait)
                val narrow = maxWidth < 135.dp
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (narrow) 4.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = if (narrow) PaddingValues(0.dp) else PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.weight(1f).height(36.dp).tvFocusGlow(12.dp).then(inner)
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Jouer",
                            modifier = Modifier.size(22.dp)
                        )
                        if (!narrow) {
                            Spacer(Modifier.width(4.dp))
                            Text("Jouer", fontSize = 13.sp)
                        }
                    }
                    Box {
                        MoreButton(inner) { menu = true }
                        GameMenu(
                            expanded = menu, onDismiss = { menu = false }, unofficial = unofficial,
                            onOpenSaves = onOpenSaves, onExportRom = onExportRom, onShareRom = onShareRom,
                            onCustomize = {
                                editName = title
                                editRegion = custom?.region.orEmpty()
                                showEdit = true
                            },
                            onDelete = onDelete
                        )
                    }
                }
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
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).tvFocusGlow(14.dp)
                ) { Text("Exporter (ZIP)", textAlign = TextAlign.Center) }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).tvFocusGlow(14.dp)
                ) { Text("Récupérer (ZIP)", textAlign = TextAlign.Center) }
            }
            status?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    val themeSection: @Composable () -> Unit = {
        SettingsCard("Thème") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTheme.entries.forEach { t ->
                    val sel = theme == t
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .tvFocusGlow(14.dp)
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
                            (if (sel) "✓ " else "") + t.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
                    .tvFocusGlow(RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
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
    val aboutSection: @Composable () -> Unit = {
        SettingsCard("À propos") {
        // Version lue dans l'APK (versionName de app/build.gradle.kts) : jamais désynchronisée
        val ctxAbout = LocalContext.current
        val appVersion = remember {
            try { ctxAbout.packageManager.getPackageInfo(ctxAbout.packageName, 0).versionName ?: "?" }
            catch (_: Exception) { "?" }
        }
        Text("GB Flash Player $appVersion", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Version Android — Éditeur : AlanPradet")
        Text("Ce programme vous est proposé et distribué par l'équipe du Discord : Game Boy - Jeux, Homebrews, Mods.")
        // [GB Flash Player] Remerciements aux testeurs
        Text(
            "Remerciements\n" +
                "Un grand merci à Binc, Mister Chocos, GBrew (Smalink) et Mugen pour leurs tests et leurs idées : " +
                "ils ont permis d'améliorer grandement les fonctionnalités et d'aider à développer l'application. 💛",
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(8.dp)).focusable()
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
                    "Bases de données et images\n" +
                    "• Jeux : projet No-Intro (no-intro.org), intégré via les bases FlashGBX.\n" +
                    "• Jaquettes et écrans titre (fond du jeu) : Libretro Thumbnails (thumbnails.libretro.com / libretro-thumbnails).\n\n" +
                    "Interface\n" +
                    "• Jetpack Compose / AndroidX © Google et Kotlin © JetBrains (Apache 2.0).\n" +
                    "• Coil © Coil Contributors (Apache 2.0).\n" +
                    "• Police Silkscreen © The Silkscreen Project Authors (SIL Open Font License 1.1).\n" +
                    "• Fond : logo du Discord « Game Boy - Jeux, Homebrews, Mods ».")
        aboutText.split("\n\n").forEach { para ->
            Text(para, modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(8.dp)).focusable())
        }
        Text(
            "Test « Cartouche officielle » : il est fait électriquement (aucune puce flash réinscriptible) et sur " +
                    "l'en-tête du jeu (logo Nintendo, sommes de contrôle). Comme pour les autres lecteurs du marché, " +
                    "il est indicatif et non garanti : une contrefaçon sans puce flash, avec un en-tête copié à " +
                    "l'identique, ne peut pas être distinguée par logiciel. Seul l'examen du circuit imprimé de la " +
                    "cartouche permet une certitude.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(8.dp)).focusable()
        )
        Text(
            "Game Boy, Game Boy Color et Game Boy Advance sont des marques de Nintendo. Ce logiciel n'est pas affilié à Nintendo. N'utilise que des ROM issues de tes propres cartouches.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().tvFocusGlow(RoundedCornerShape(8.dp)).focusable()
        )
        }
    }

    if (landscapeSettings) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Paramètres", fontFamily = PixelFont, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                backupSection(); themeSection(); advancedSection()
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) { aboutSection() }
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            backupSection(); themeSection(); advancedSection(); aboutSection()
        }
    }
}

/** Section des paramètres : carte « verre » avec un petit titre en police pixel. */
@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(glassColor()).border(glassBorder(), shape).padding(16.dp),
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
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.height(36.dp).tvFocusGlow(12.dp)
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
                onCustomize = { showEdit = true }, onDelete = onDelete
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
    Card(colors = CardDefaults.cardColors(containerColor = glassColor(), contentColor = MaterialTheme.colorScheme.onSurface), border = glassBorder(), shape = RoundedCornerShape(20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(if (narrow) 56.dp else 48.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) AsyncImage(
                    model = cover, contentDescription = title,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                ) else CartPlaceholder(Modifier.fillMaxSize())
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
                            .tvFocusGlow(RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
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
