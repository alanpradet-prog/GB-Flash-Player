package fr.alanpradet.gbflashplayer.emu

import fr.alanpradet.gbflashplayer.i18n.tr
import fr.alanpradet.gbflashplayer.R
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.os.Build
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import fr.alanpradet.gbflashplayer.AppViewModel
import fr.alanpradet.gbflashplayer.data.Library
import fr.alanpradet.gbflashplayer.data.Prefs
import fr.alanpradet.gbflashplayer.ui.GbFlashPlayerTheme
import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Émulateur : intro libre façon boot SameBoy, couleurs adoucies,
 * MENU sous l'écran, SELECT/START en bas avec les pads.
 */
class EmulatorActivity : ComponentActivity() {

    // [GB Flash Player] Langue de l'interface choisie dans les Paramètres (voir i18n/Lang.kt)
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(fr.alanpradet.gbflashplayer.i18n.Lang.wrap(newBase))
    }

    private var retro: GLRetroView? = null
    private var isGba = false
    private lateinit var saveFile: File
    private var lastLoadOk = false
    private lateinit var romFile: File
    private lateinit var lib: Library
    private var shuttingDown = false
    private var lastSramHash: String? = null
    private var fastForward by mutableStateOf(false)
    private var muted = false
    private var shaderMode by mutableStateOf(0)          // index dans SHADERS (mémorisé)
    private var gbPalette by mutableStateOf(0)           // index dans GB_PALETTES (mémorisé)
    private var gbcColorCorrection by mutableStateOf(true) // Gambatte : correction des couleurs GBC, mode « accurate » (mémorisé)
    private var integerScale by mutableStateOf(false)    // pixels entiers : l'image grandit d'un nombre entier de fois (mémorisé)
    private var useSgb = false                           // GB / GBC : Super Game Boy (mGBA + cadre SGB)
    private var sgbBorder = true                         // SGB : cadre affiché (false = plein écran, couleurs SGB)
    private var turboHeld = false
    private lateinit var prefs: Prefs
    private var showMenu by mutableStateOf(false)
    private var swapAB by mutableStateOf(false)
    private var showTurboBtn by mutableStateOf(true)
    private var turboPadKey by mutableStateOf(0)
    private var mappingTurbo by mutableStateOf(false)
    private var inputManager: InputManager? = null
    /** Console portable (Retroid…) : plein écran, boutons tactiles masqués, manette intégrée. */
    private var handheld by mutableStateOf(false)
    /** TV ou appareil sans écran tactile : la touche Retour ouvre toujours le menu. */
    private val noTouch by lazy {
        Prefs.isTelevision(this) || !packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    private var selectDown = false
    private var startDown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        swapAB = prefs.swapAB
        showTurboBtn = prefs.showTurbo
        turboPadKey = prefs.turboPadKey
        handheld = prefs.handheld()
        applyHandheldWindow()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Évite le ×1,5 sur écrans 90 Hz : un frame émulateur par vsync à 90 Hz = 150 % vitesse
        lockRefreshRate60()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val romPath = intent.getStringExtra(EXTRA_ROM) ?: run {
            Toast.makeText(this, tr(R.string.emu_no_rom), Toast.LENGTH_LONG).show()
            finish(); return
        }
        romFile = File(romPath)
        if (!romFile.isFile || romFile.length() == 0L) {
            Toast.makeText(this, tr(R.string.emu_rom_not_found), Toast.LENGTH_LONG).show()
            finish(); return
        }
        lib = Library(this)
        isGba = romFile.extension.equals("gba", true)
        saveFile = lib.saveFile(romFile)
        // Shader et pixels entiers : un réglage pour la Game Boy / Color, un autre pour la GBA
        shaderMode = (if (isGba) prefs.shaderModeGba else prefs.shaderMode).coerceIn(0, SHADERS.size - 1)
        integerScale = if (isGba) prefs.integerScaleGba else prefs.integerScale
        gbPalette = prefs.gbPalette.coerceIn(0, GB_PALETTES.size - 1)
        gbcColorCorrection = prefs.gbcColorCorrection
        // Super Game Boy (expérimental) : mGBA, uniquement si l'option est cochée et le cœur présent
        useSgb = !isGba && prefs.sgbMode && resolveCore(true) != null
        sgbBorder = prefs.sgbBorder

        val corePath = resolveCore(isGba || useSgb)
        if (corePath == null) {
            Toast.makeText(
                this,
                tr(R.string.emu_core_missing_toast, Build.SUPPORTED_ABIS.joinToString()),
                Toast.LENGTH_LONG
            ).show()
            // Remonté dans le journal de l'appli (onglet cartouche)
            setResult(RESULT_CANCELED, android.content.Intent().putExtra(
                EXTRA_ERROR,
                tr(R.string.emu_core_missing_log, if (isGba || useSgb) "mGBA" else "Gambatte", Build.SUPPORTED_ABIS.joinToString())
            ))
            finish(); return
        }

        val saveBytes: ByteArray? = if (saveFile.isFile && saveFile.length() > 0) {
            val b = saveFile.readBytes()
            Log.i(TAG, "Save chargée : ${saveFile.name} (${b.size} o)")
            b
        } else null

        val data = GLRetroViewData(this).apply {
            coreFilePath = corePath
            gameFilePath = romFile.absolutePath
            systemDirectory = lib.systemDir.absolutePath
            savesDirectory = lib.savesDir.absolutePath
            saveRAMState = saveBytes
            // Réglage de base : scanlines LCD uniquement (aucune colorimétrie forcée)
            shader = shaderFor(shaderMode)
            rumbleEventsEnabled = false
            preferLowLatencyAudio = false
            skipDuplicateFrames = false
            // Super Game Boy : mGBA avec le modèle SGB et ses cadres
            variables = when {
                useSgb -> arrayOf(
                    Variable("mgba_gb_model", "Super Game Boy"),
                    // Cadre SGB, ou plein écran : mGBA garde les couleurs SGB mais sort l'image 160×144 seule
                    Variable("mgba_sgb_borders", if (sgbBorder) "ON" else "OFF"),
                    // mGBA sort le son GB/SGB à 131072 Hz : petit filtre passe-bas (~10 kHz) pour adoucir
                    // les aigus avant la conversion en 48 kHz de LibretroDroid.
                    Variable("mgba_audio_low_pass_filter", "enabled"),
                    Variable("mgba_audio_low_pass_range", "60")
                )
                // Game Boy / Color via Gambatte : palette choisie dans le menu (gris, GBC, DMG…)
                !isGba -> paletteVariables(gbPalette) + colorCorrectionVariables(gbcColorCorrection)
                else -> emptyArray()
            }
        }

        // Son : filtre 11 kHz + limiteur doux pour Game Boy / Color (le SGB l'a toujours) ; pas pour la GBA,
        // dont le son est déjà propre et serait étouffé.
        try { LibretroDroid.gbFlashPlayerSetSoundFilter(!isGba) } catch (_: Throwable) {}
        val view = GLRetroView(this, data)
        retro = view
        // Pixels entiers : on recalcule la zone de l'image à chaque changement de taille de la vue
        view.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
            if (r - l != oldR - oldL || b - t != oldB - oldT) applyScreenScale()
        }
        lifecycle.addObserver(view)
        watchSramAndSync()
        setupGamepadNotifications()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (mappingTurbo) mappingTurbo = false
                // Console portable : pas de bouton MENU à l'écran -> Retour ouvre le menu (Quitter dedans).
                // [GB Flash Player] TV / appareil sans écran tactile : TOUJOURS le menu, même en « mode tactile »
                // (les boutons à l'écran ne se cliquent pas à la télécommande).
                else if ((handheld || noTouch) && !showMenu) showMenu = true
                else quitClean()
            }
        })

        setContent {
            var status by remember { mutableStateOf("") }
            var showStates by remember { mutableStateOf(false) }
            var stateTick by remember { mutableStateOf(0) }
            var editing by remember { mutableStateOf(false) }
            var showShaderDlg by remember { mutableStateOf(false) }
            var showPaletteDlg by remember { mutableStateOf(false) }
            // null = pas de message ; sinon = nouvel état du Super Game Boy (true = activé)
            var sgbAsked by remember { mutableStateOf<Boolean?>(null) }
            // null = pas de message ; sinon = nouvel affichage SGB (true = avec cadre, false = plein écran)
            var sgbBorderAsked by remember { mutableStateOf<Boolean?>(null) }

            GbFlashPlayerTheme(prefs.theme) {
                // Mode console : toujours la mise en page paysage (même hiérarchie => la vue GL n'est jamais
                // déplacée dans la composition, sinon écran noir) mais sans aucun bouton tactile.
                val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                // Coque : gris (GB / GBC) ou violet (GBA)
                val shell = if (isGba) GbaPurple else GbGray
                val titleColor = if (isGba) GbaTitle else GbBlue
                val gbaLand = isGba && landscape && !handheld
                val orient = if (landscape) "land" else "port"
                val ratio = if (isGba) 3f / 2f else if (useSgb && sgbBorder) 8f / 7f else 10f / 9f
                val screen: @Composable (Modifier) -> Unit = { m ->
                    AndroidView(
                        factory = {
                            // sécurité : jamais de double parent
                            (view.parent as? ViewGroup)?.removeView(view)
                            view
                        },
                        modifier = m
                    )
                }
                // Positions personnalisées des boutons (une disposition par orientation)
                val offsets = remember(orient) {
                    mutableStateMapOf<String, Offset>().apply {
                        prefs.loadLayout(orient).forEach { (k, v) -> put(k, Offset(v.first, v.second)) }
                    }
                }
                // Taille de chaque bouton (1 = taille d'origine), elle aussi par orientation
                val scales = remember(orient) {
                    mutableStateMapOf<String, Float>().apply { putAll(prefs.loadScales(orient)) }
                }
                // Bouton sélectionné (mode disposition), sa zone à l'écran, et le bloc A/B (séparé, angle)
                val layoutEdit = remember(orient) {
                    LayoutEdit(scales).apply { split = prefs.abSplit(orient); angle = prefs.abAngle(orient) }
                }
                val persist: () -> Unit = {
                    prefs.saveLayout(orient, offsets.mapValues { it.value.x to it.value.y })
                    prefs.saveScales(orient, scales.toMap())
                    prefs.saveAbBlock(orient, layoutEdit.split, layoutEdit.angle)
                }
                LaunchedEffect(editing) { if (!editing) layoutEdit.selected = null }
                // Zone occupée par l'image du jeu (position finale, décalage compris) :
                // les boutons déplacés au doigt ne peuvent pas y entrer.
                var screenRect by remember { mutableStateOf<Rect?>(null) }

                CompositionLocalProvider(LocalGameScreenRect provides { screenRect }, LocalLayoutEdit provides layoutEdit) {
                Box(Modifier.fillMaxSize().background(if (landscape) Color.Black else Color(0xFF0B0B0B))) {
                    // UNE seule hiérarchie pour les deux orientations : la vue GL garde le même
                    // emplacement dans la composition et ne change que de taille.
                    Column(
                        // Mode console : toute la fenêtre, fond noir, même orientation qu'en mode normal
                        if (handheld) Modifier.fillMaxSize().background(Color.Black)
                        // paysage : coque visible sur les côtés de l'écran ; portrait : coupe franche écran / façade
                        else if (landscape) Modifier.fillMaxSize().background(shell)
                        else Modifier.fillMaxSize().background(shell).statusBarsPadding().navigationBarsPadding()
                    ) {
                        BoxWithConstraints(
                            if (handheld || landscape) Modifier.weight(1f).fillMaxWidth()
                            // GB / GBC : écran sur toute la largeur, sans contour, coupe franche avec la façade
                            else Modifier.fillMaxWidth().aspectRatio(ratio)
                        ) {
                            // Largeur libre de chaque côté de l'écran de jeu (écran = toute la hauteur)
                            // GBA paysage : écran réduit + petit contour noir, pour que croix, A/B et L/R
                            // tiennent à côté sans le recouvrir.
                            val bez = 4.dp
                            // Largeur = exactement celle de l'écran GB / GBC en paysage (hauteur × 10/9) ;
                            // la GBA (3:2) est donc simplement moins haute.
                            val gbW = minOf(maxHeight * (10f / 9f), maxWidth)
                            val innerH = if (gbaLand) (gbW - bez * 2) / ratio else maxHeight
                            val screenW = if (gbaLand) gbW else maxHeight * ratio
                            // Écran remonté : il reprend la moitié de la marge située au-dessus de lui
                            val gbaTopGap = if (gbaLand) ((maxHeight - innerH - bez * 2) / 4f).coerceAtLeast(0.dp) else 0.dp
                            val sideW = ((maxWidth - screenW) / 2).coerceAtLeast(0.dp)
                            // Décalage de l'écran : gauche/droite en paysage, haut/bas en portrait
                            val dens = LocalDensity.current
                            val sidePx = with(dens) { sideW.toPx() }
                            val minY = -WindowInsets.statusBars.getTop(dens).toFloat()
                            val maxY = with(dens) { 100.dp.toPx() }
                            val so = if (handheld) Offset.Zero else (offsets["screen"] ?: Offset.Zero)
                            val sx = if (landscape && !handheld) so.x.coerceIn(-sidePx, sidePx) else 0f
                            val sy = if (!landscape && !handheld) so.y.coerceIn(minY, maxY) else 0f
                            val screenMod = if (handheld) {
                                // Plein écran : la plus grande image possible dans l'orientation actuelle
                                if (maxWidth / maxHeight > ratio) Modifier.fillMaxHeight().aspectRatio(ratio).align(Alignment.Center)
                                else Modifier.fillMaxWidth().aspectRatio(ratio).align(Alignment.Center)
                            } else if (gbaLand) {
                                Modifier.align(Alignment.TopCenter).padding(top = gbaTopGap)
                                    .background(Color.Black, RoundedCornerShape(6.dp)).padding(bez)
                                    .height(innerH).aspectRatio(ratio)
                            } else if (landscape) Modifier.fillMaxHeight().aspectRatio(ratio).align(Alignment.Center)
                            else Modifier.fillMaxSize()
                            val doneNow by rememberUpdatedState(persist)
                            screen(
                                screenMod
                                    .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                                    .onGloballyPositioned { screenRect = it.boundsInRoot() }
                            )
                            // Coque grise peinte PAR-DESSUS, tout autour de l'écran de jeu. L'écran de jeu est une
                            // surface vidéo qui « perce » l'interface ; sur certains appareils (ex. Freebox Player
                            // Pop) ce trou déborde et effaçait le fond gris, mais pas ce qui est dessiné après.
                            if (!handheld) {
                                var boxOrigin by remember { mutableStateOf(Offset.Zero) }
                                val bezPx = with(dens) { if (gbaLand) bez.toPx() else 0f }
                                Canvas(Modifier.matchParentSize().onGloballyPositioned { boxOrigin = it.positionInRoot() }) {
                                    val r = screenRect
                                    if (r != null) {
                                        clipRect(
                                            r.left - boxOrigin.x - bezPx, r.top - boxOrigin.y - bezPx,
                                            r.right - boxOrigin.x + bezPx, r.bottom - boxOrigin.y + bezPx,
                                            ClipOp.Difference
                                        ) { drawRect(shell) }
                                    }
                                }
                            }
                            if (editing) {
                                // Calque de glisser sur l'écran (axe unique selon l'orientation)
                                Box(
                                    screenMod
                                        .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                                        .border(2.dp, MaterialTheme.colorScheme.primary)
                                        .pointerInput(orient, offsets, sidePx, minY, maxY) {
                                            detectDragGestures(
                                                onDragEnd = { doneNow() },
                                                onDragCancel = { doneNow() }
                                            ) { change, drag ->
                                                change.consume()
                                                val cur = offsets["screen"] ?: Offset.Zero
                                                offsets["screen"] =
                                                    if (landscape) Offset((cur.x + drag.x).coerceIn(-sidePx, sidePx), 0f)
                                                    else Offset(0f, (cur.y + drag.y).coerceIn(minY, maxY))
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (landscape) tr(R.string.emu_screen_h) else tr(R.string.emu_screen_v),
                                        color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (landscape && !handheld) {
                                val lift = if (isGba) 36.dp else 0.dp   // GBA : croix et A/B un peu relevés
                                Movable("pad", orient, editing, offsets, persist,
                                    Modifier.align(Alignment.CenterStart).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + lift)) {
                                    GbDpad(Modifier, ::press, 144.dp, isGba)
                                }
                                SplitAB(orient, editing, offsets, persist, 48.dp, isGba, ::press,
                                    Modifier.align(Alignment.CenterEnd).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + lift))
                                if (isGba) {
                                    // Gâchettes L / R en haut, dans les marges latérales
                                    Movable("shoulderL", orient, editing, offsets, persist, Modifier.align(Alignment.TopStart).padding(8.dp)) {
                                        Hold("L", KeyEvent.KEYCODE_BUTTON_L1, 36.dp, ::press, false, 72.dp, GbaGray, Color(0xFF4A4A55))
                                    }
                                    Movable("shoulderR", orient, editing, offsets, persist, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                                        Hold("R", KeyEvent.KEYCODE_BUTTON_R1, 36.dp, ::press, false, 72.dp, GbaGray, Color(0xFF4A4A55))
                                    }
                                }
                                // MENU (+ TURBO) en bas à gauche, collés au bord de l'écran de jeu
                                Box(
                                    Modifier.align(Alignment.BottomStart).width(sideW).padding(8.dp),
                                    contentAlignment = Alignment.BottomEnd
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (showTurboBtn) {
                                            Movable("turbo", orient, editing, offsets, persist) {
                                                TurboButton(fastForward, 80.dp, isGba) { onTurboTap() }
                                            }
                                        }
                                        Movable("menu", orient, editing, offsets, persist) {
                                            MenuButton(80.dp, isGba) { showMenu = true }
                                        }
                                    }
                                }
                                // SELECT / START en bas à droite, collés au bord de l'écran de jeu
                                Box(
                                    Modifier.align(Alignment.BottomEnd).width(sideW).padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 18.dp),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    Movable("selstart", orient, editing, offsets, persist) {
                                        if (isGba) GbaSelectStart(Modifier, ::press, 0.8f)
                                        else GbSelectStart(Modifier, ::press, 0.8f)
                                    }
                                }
                            }
                        }
                        if (!landscape && !handheld) {
                            // ── Façade : MENU / titre / TURBO, (L / R en GBA), croix, A/B, SELECT/START ──
                            Box(Modifier.fillMaxWidth().weight(1f)) {
                                Row(
                                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Movable("menu", orient, editing, offsets, persist) {
                                        MenuButton(88.dp, isGba) { showMenu = true }
                                    }
                                    Text(
                                        "GB Flash Player", color = titleColor, fontSize = 20.sp, fontWeight = FontWeight.Black,
                                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                        maxLines = 1, softWrap = false,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (showTurboBtn) {
                                        Movable("turbo", orient, editing, offsets, persist) {
                                            TurboButton(fastForward, 88.dp, isGba) { onTurboTap() }
                                        }
                                    } else Spacer(Modifier.width(88.dp))
                                }
                                if (isGba) {
                                    Movable("shoulders", orient, editing, offsets, persist,
                                        Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 56.dp)) {
                                        Shoulders(Modifier.fillMaxWidth(), ::press)
                                    }
                                }
                                Movable("pad", orient, editing, offsets, persist, Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) {
                                    GbDpad(Modifier, ::press, 168.dp, isGba)
                                }
                                SplitAB(orient, editing, offsets, persist, 56.dp, isGba, ::press,
                                    Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                                Movable("selstart", orient, editing, offsets, persist, Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)) {
                                    if (isGba) GbaSelectStart(Modifier, ::press, 1f) else GbSelectStart(Modifier, ::press, 1f)
                                }
                            }
                        }
                    }

                    // Bandeau du mode « déplacer les boutons »
                    if (editing) {
                        Column(
                            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(8.dp)
                                .background(Color(0xE6000000), RoundedCornerShape(12.dp)).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (landscape) tr(R.string.emu_layout_h)
                                else tr(R.string.emu_layout_v),
                                color = Color.White, fontSize = 13.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    offsets.clear(); scales.clear()
                                    layoutEdit.split = false; layoutEdit.angle = null; layoutEdit.selected = null
                                    persist()
                                }) { Text(tr(R.string.common_reset)) }
                                Button(onClick = { persist(); editing = false }) { Text(tr(R.string.common_done)) }
                            }
                        }
                        val sel = layoutEdit.selected
                        val selRect = layoutEdit.selectedRect
                        val abExtra: @Composable RowScope.() -> Unit = {
                            BarIcon("⇋", tr(R.string.emu_ab_mirror)) {
                                layoutEdit.angle = 180f - (layoutEdit.angle ?: AB_DEFAULT_ANGLE)
                                persist()
                            }
                            BarIcon("⟳", tr(R.string.emu_ab_rotate)) {
                                layoutEdit.angle = ((layoutEdit.angle ?: AB_DEFAULT_ANGLE) + 45f + 540f) % 360f - 180f
                                persist()
                            }
                            BarPill(tr(R.string.emu_ab_split), Modifier.weight(1f)) {
                                // A et B repartent de la place et de la taille du bloc
                                offsets["ab"]?.let { offsets["a"] = it; offsets["b"] = it }
                                scales["ab"]?.let { scales["a"] = it; scales["b"] = it }
                                layoutEdit.split = true
                                layoutEdit.selected = null
                                persist()
                            }
                        }
                        val groupExtra: @Composable RowScope.() -> Unit = {
                            BarPill(tr(R.string.emu_ab_group), Modifier.weight(1f)) {
                                // Le bloc revient à la place de A
                                offsets["a"]?.let { offsets["ab"] = it }
                                layoutEdit.split = false
                                layoutEdit.selected = null
                                persist()
                            }
                        }
                        if (sel != null && selRect != null) {
                            SizeBar(
                                selRect, screenRect,
                                pct = ((scales[sel] ?: 1f) * 100).roundToInt(),
                                onStep = { d ->
                                    scales[sel] = (((scales[sel] ?: 1f) * 10).roundToInt() + d).coerceIn(6, 16) / 10f
                                    persist()
                                },
                                onReset = { scales.remove(sel); persist() },
                                extra = when (sel) {
                                    "ab" -> abExtra
                                    "a", "b" -> groupExtra
                                    else -> null
                                }
                            )
                        }
                    }

                    // Capture du bouton de manette pour le TURBO (calque dans la fenêtre de l'activité,
                    // pour que dispatchKeyEvent reçoive la touche)
                    if (mappingTurbo) {
                        Box(
                            Modifier.fillMaxSize().background(Color(0xCC000000))
                                .pointerInput(Unit) { detectTapGestures { } },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(tr(R.string.emu_turbo_press), color = Color.White,
                                    fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(tr(R.string.emu_current, padKeyLabel(turboPadKey)), color = Color.White, fontSize = 13.sp)
                                Text(tr(R.string.emu_turbo_button_note), color = Color(0xB3FFFFFF), fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        turboPadKey = 0; prefs.turboPadKey = 0; mappingTurbo = false
                                    }) { Text(tr(R.string.common_none)) }
                                    Button(onClick = { mappingTurbo = false }) { Text(tr(R.string.common_cancel)) }
                                }
                            }
                        }
                    }

                    if (showMenu && showStates) {
                        StatesDialog(
                            slots = Library.STATE_SLOTS,
                            tick = stateTick,
                            status = status,
                            lastModified = { n -> stateSlot(n).let { if (it.isFile) it.lastModified() else 0L } },
                            onSave = { n -> status = saveState(n); stateTick++ },
                            onLoad = { n ->
                                status = loadState(n); stateTick++
                                if (lastLoadOk) { showStates = false; showMenu = false }
                            },
                            onClose = { showStates = false }
                        )
                    }
                    if (showMenu && showShaderDlg) {
                        ChoiceDialog(
                            title = "Shader",
                            hint = tr(R.string.emu_shader_hint),
                            options = SHADERS.map { it.label },
                            selected = shaderMode,
                            onSelect = { i ->
                                shaderMode = i
                                if (isGba) prefs.shaderModeGba = i else prefs.shaderMode = i
                                try { retro?.shader = SHADERS[i].config } catch (_: Exception) {}
                                status = tr(R.string.emu_status_shader, SHADERS[i].label)
                            },
                            onClose = { showShaderDlg = false }
                        )
                    }
                    if (showMenu && showPaletteDlg) {
                        ChoiceDialog(
                            title = tr(R.string.emu_gb_display),
                            hint = tr(R.string.emu_gb_display_hint),
                            options = GB_PALETTES.map { it.label },
                            selected = gbPalette,
                            onSelect = { i ->
                                gbPalette = i
                                prefs.gbPalette = i
                                try { retro?.updateVariables(*paletteVariables(i)) } catch (_: Exception) {}
                                status = tr(R.string.emu_status_display, GB_PALETTES[i].label)
                            },
                            onClose = { showPaletteDlg = false }
                        )
                    }
                    sgbBorderAsked?.let { withBorder ->
                        AlertDialog(
                            onDismissRequest = { sgbBorderAsked = null },
                            title = { Text(tr(R.string.emu_sgb_display), fontWeight = FontWeight.Bold) },
                            text = {
                                Text(
                                    (if (withBorder) tr(R.string.emu_sgb_border_on)
                                    else tr(R.string.emu_sgb_border_off)) +
                                        tr(R.string.emu_restart_needed)
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = { sgbBorderAsked = null; restartEmulator() }) { Text(tr(R.string.emu_restart_now)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { sgbBorderAsked = null }) { Text(tr(R.string.emu_later)) }
                            }
                        )
                    }
                    sgbAsked?.let { nowOn ->
                        AlertDialog(
                            onDismissRequest = { sgbAsked = null },
                            title = { Text("Super Game Boy", fontWeight = FontWeight.Bold) },
                            text = {
                                Text(
                                    (if (nowOn) tr(R.string.emu_sgb_on) else tr(R.string.emu_sgb_off)) +
                                        tr(R.string.emu_restart_needed)
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = { sgbAsked = null; restartEmulator() }) { Text(tr(R.string.emu_restart_now)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { sgbAsked = null }) { Text(tr(R.string.emu_later)) }
                            }
                        )
                    }
                    if (showMenu) {
                        // Rapport de test toujours affiché : un testeur n'a qu'à envoyer une capture d'écran du menu
                        val audioStats = remember {
                            try { LibretroDroid.gbFlashPlayerAudioStats() }
                            catch (e: Throwable) { tr(R.string.emu_diag_unavailable, e.javaClass.simpleName) }
                        }
                        SameBoyStyleMenu(
                            audioStats = audioStats,
                            fastForward = fastForward,
                            muted = muted,
                            shaderLabel = shaderName(shaderMode),
                            showSgb = !isGba,
                            sgbOn = prefs.sgbMode,
                            onToggleSgb = {
                                prefs.sgbMode = !prefs.sgbMode
                                status = if (prefs.sgbMode) tr(R.string.emu_sgb_on_restart)
                                else tr(R.string.emu_sgb_off_restart)
                                sgbAsked = prefs.sgbMode
                            },
                            sgbBorderOn = prefs.sgbBorder,
                            onToggleSgbBorder = {
                                prefs.sgbBorder = !prefs.sgbBorder
                                status = if (prefs.sgbBorder) tr(R.string.emu_sgb_border_restart)
                                else tr(R.string.emu_sgb_full_restart)
                                sgbBorderAsked = prefs.sgbBorder
                            },
                            showPalette = !isGba && !useSgb,
                            paletteLabel = GB_PALETTES[gbPalette.coerceIn(0, GB_PALETTES.size - 1)].label,
                            onPalette = { showPaletteDlg = true },
                            showColorCorrection = !isGba && !useSgb,
                            colorCorrection = gbcColorCorrection,
                            onToggleColorCorrection = {
                                gbcColorCorrection = !gbcColorCorrection
                                prefs.gbcColorCorrection = gbcColorCorrection
                                try { retro?.updateVariables(*colorCorrectionVariables(gbcColorCorrection)) } catch (_: Exception) {}
                                status = if (gbcColorCorrection) tr(R.string.emu_color_correction_on) else tr(R.string.emu_color_correction_off)
                            },
                            swapAB = swapAB,
                            status = status,
                            onContinue = { showMenu = false },
                            onStates = { showStates = true },
                            onToggleFast = { status = toggleFast() },
                            showTurboBtn = showTurboBtn,
                            handheld = handheld,
                            noTouch = noTouch,
                            onToggleHandheld = {
                                val next = !handheld
                                prefs.handheldMode = if (next) 1 else 2
                                handheld = next
                                applyHandheldWindow()
                                status = if (next) tr(R.string.emu_mode_console)
                                else tr(R.string.emu_mode_touch)
                                showMenu = false
                            },
                            turboLabel = padKeyLabel(turboPadKey),
                            onToggleTurboBtn = {
                                showTurboBtn = !showTurboBtn
                                prefs.showTurbo = showTurboBtn
                                status = if (showTurboBtn) tr(R.string.emu_turbo_shown) else tr(R.string.emu_turbo_hidden)
                            },
                            onMapTurbo = {
                                showMenu = false
                                mappingTurbo = true
                            },
                            onToggleMute = {
                                muted = !muted
                                try { retro?.audioEnabled = !muted } catch (_: Exception) {}
                                status = if (muted) tr(R.string.emu_sound_off) else tr(R.string.emu_sound_on)
                            },
                            onToggleShader = { showShaderDlg = true },
                            integerScale = integerScale,
                            onToggleIntegerScale = {
                                integerScale = !integerScale
                                if (isGba) prefs.integerScaleGba = integerScale else prefs.integerScale = integerScale
                                applyScreenScale()
                                status = if (integerScale) tr(R.string.emu_integer_scale_on) else tr(R.string.emu_integer_scale_off)
                            },
                            onEditLayout = {
                                editing = true
                                showMenu = false
                            },
                            onToggleSwapAB = {
                                swapAB = !swapAB
                                prefs.swapAB = swapAB
                                status = if (swapAB) tr(R.string.emu_ab_swapped) else tr(R.string.emu_ab_normal)
                            },
                            onSaveCart = {
                                flushSaveLocal()
                                AppViewModel.instance?.writeSaveToCartIfConnected(romFile)
                                status = tr(R.string.emu_save_phone_cart)
                            },
                            onReset = {
                                try { retro?.reset() } catch (_: Exception) {}
                                status = tr(R.string.emu_console_reset)
                                showMenu = false
                            },
                            onQuit = {
                                showMenu = false
                                quitClean()
                            }
                        )
                    }
                }
                }
            }
        }
    }

    /** Plein écran immersif ; en mode console : zone d'encoche utilisée (orientation inchangée). */
    private fun applyHandheldWindow() {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode = if (handheld)
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                window.attributes = lp
            }
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } catch (e: Exception) {
            Log.w(TAG, "applyHandheldWindow: ${e.message}")
        }
    }

    /** Bascule le turbo ×2 ; renvoie le message d'état. */
    private fun toggleFast(): String {
        if (turboBlocked()) return tr(R.string.emu_turbo_blocked)
        fastForward = !fastForward
        try { retro?.frameSpeed = if (fastForward) 2 else 1 } catch (_: Exception) {}
        return if (fastForward) tr(R.string.emu_turbo_x2) else tr(R.string.emu_normal_speed)
    }

    /** Super Game Boy (mGBA) + processeur 32 bits (ex. TV TCL) : le turbo plante, on le neutralise. */
    // Le plantage du turbo en SGB sur TV 32 bits venait d'un débordement de tampon dans LibretroDroid,
    // corrigé dans libretrodroid/. Pour rebloquer si un testeur plante : useSgb && !android.os.Process.is64Bit()
    private fun turboBlocked(): Boolean = false

    private fun onTurboTap() {
        val msg = toggleFast()
        if (turboBlocked()) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    /** Turbo « appui continu » (bouton de manette) : ×2 pendant l'appui, retour à l'état précédent au relâchement. */
    private fun setTurboHeld(on: Boolean) {
        if (turboBlocked()) return
        turboHeld = on
        try { retro?.frameSpeed = if (on || fastForward) 2 else 1 } catch (_: Exception) {}
    }

    /**
     * Pixels entiers (« upscale parfait ») : chaque pixel du jeu devient un carré d'exactement k × k pixels de
     * l'écran (k entier, le plus grand qui tient), image centrée sur des pixels entiers. Sinon l'image remplit
     * la vue (agrandissement non entier : certaines colonnes ou lignes sont un pixel plus larges que d'autres).
     * Passe par le viewport de LibretroDroid, envoyé sur le fil OpenGL sans attendre.
     */
    private fun applyScreenScale() {
        val v = retro ?: return
        val w = v.width
        val h = v.height
        if (w <= 0 || h <= 0) return
        val (fw, fh) = when {
            isGba -> 240 to 160
            useSgb && sgbBorder -> 256 to 224
            else -> 160 to 144
        }
        val k = minOf(w / fw, h / fh)
        val rect = if (!integerScale || k < 1) floatArrayOf(0f, 0f, 1f, 1f) else {
            val left = (w - k * fw) / 2
            val top = (h - k * fh) / 2
            floatArrayOf(left.toFloat() / w, top.toFloat() / h, (k * fw).toFloat() / w, (k * fh).toFloat() / h)
        }
        Log.i(TAG, "Pixels entiers ${if (integerScale) "×$k" else "non"} : vue ${w}×$h, image ${fw}×$fh")
        try {
            v.queueEvent {
                try { LibretroDroid.setViewport(rect[0], rect[1], rect[2], rect[3]) } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    private fun shaderFor(mode: Int): ShaderConfig = SHADERS[mode.coerceIn(0, SHADERS.size - 1)].config

    private fun shaderName(mode: Int): String = SHADERS[mode.coerceIn(0, SHADERS.size - 1)].label

    /** Relance l'émulateur sur la même ROM (la save est écrite juste avant, puis rechargée au démarrage). */
    private fun restartEmulator() {
        if (shuttingDown) return
        flushSaveLocal()
        recreate()
    }

    private fun isMappableTurboKey(code: Int): Boolean =
        KeyEvent.isGamepadButton(code) && code != KeyEvent.KEYCODE_BUTTON_MODE

    private fun padKeyLabel(code: Int): String =
        if (code == 0) tr(R.string.emu_none_lower)
        else KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_BUTTON_").removePrefix("KEYCODE_")

    /** Emplacement n (1..10) : saves/<jeu>/states/slotN.state — conservés d'une session à l'autre. */
    private fun stateSlot(n: Int): File = lib.stateFile(romFile, n)

    private fun saveState(slot: Int): String = try {
        val r = retro ?: return tr(R.string.emu_unavailable)
        val bytes = r.serializeState()
        if (bytes.isEmpty()) return tr(R.string.emu_state_empty)
        stateSlot(slot).writeBytes(bytes)
        tr(R.string.emu_state_saved, slot, bytes.size / 1024)
    } catch (e: Exception) {
        tr(R.string.emu_state_save_failed, e.message)
    }

    private fun loadState(slot: Int): String {
        lastLoadOk = false
        return try {
            val f = stateSlot(slot)
            if (!f.isFile) return tr(R.string.emu_slot_empty, slot)
            val r = retro ?: return tr(R.string.emu_unavailable)
            if (r.unserializeState(f.readBytes())) { lastLoadOk = true; tr(R.string.emu_state_loaded, slot) } else tr(R.string.emu_load_failed)
        } catch (e: Exception) {
            tr(R.string.emu_state_load_failed, e.message)
        }
    }

    private fun watchSramAndSync() {
        lifecycleScope.launch {
            delay(4000)
            while (isActive && !shuttingDown) {
                delay(6000)
                if (shuttingDown) break
                try {
                    val r = retro ?: continue
                    val data = try { r.serializeSRAM() } catch (_: Exception) { null } ?: continue
                    if (data.isEmpty()) continue
                    val hash = sha1(data)
                    if (hash == lastSramHash) continue
                    if (lastSramHash == null) {
                        lastSramHash = hash
                        continue
                    }
                    lastSramHash = hash
                    try { saveFile.writeBytes(data) } catch (_: Exception) {}
                    delay(2000)
                    if (shuttingDown) break
                    val data2 = try { r.serializeSRAM() } catch (_: Exception) { null }
                    if (data2 != null && data2.isNotEmpty()) {
                        lastSramHash = sha1(data2)
                        try { saveFile.writeBytes(data2) } catch (_: Exception) {}
                    }
                    AppViewModel.instance?.writeSaveToCartIfConnected(romFile)
                } catch (e: Exception) {
                    Log.e(TAG, "watchSram: ${e.message}")
                }
            }
        }
    }

    private fun sha1(data: ByteArray): String {
        val d = MessageDigest.getInstance("SHA-1").digest(data)
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun flushSaveLocal() {
        if (shuttingDown) return
        val r = retro ?: return
        try {
            val data = r.serializeSRAM()
            if (data.isNotEmpty()) {
                saveFile.writeBytes(data)
                lastSramHash = sha1(data)
            }
        } catch (e: Exception) {
            Log.e(TAG, "flushSave: ${e.message}")
        }
    }

    private fun quitClean() {
        if (shuttingDown) return
        shuttingDown = true
        try { flushSaveLocal() } catch (_: Exception) {}
        setResult(RESULT_OK, intent.putExtra(EXTRA_ROM, romFile.absolutePath))
        finish()
    }

    override fun onPause() {
        // Ne pas appeler serializeSRAM ici : l'UI volume / notifs
        // peut déclencher onPause et provoquer saccades + accélération.
        super.onPause()
    }

    override fun onDestroy() {
        shuttingDown = true
        try { inputManager?.unregisterInputDeviceListener(deviceListener) } catch (_: Exception) {}
        retro = null
        super.onDestroy()
    }

    private fun resolveCore(gba: Boolean): String? {
        val nativeDir = File(applicationInfo.nativeLibraryDir)
        val names = if (gba) listOf("libmgba_libretro_android.so", "mgba_libretro_android.so")
        else listOf("libgambatte_libretro_android.so", "gambatte_libretro_android.so")
        for (n in names) {
            val f = File(nativeDir, n)
            if (f.isFile && f.length() > 1000) return f.absolutePath
        }
        // [GB Flash Player] Secours : cœur non extrait par l'installateur (APK re-signé à la main, installation
        // partielle…) -> on le copie nous-mêmes depuis l'APK (lib/<abi>/…) dans les fichiers de l'appli.
        return extractCoreFromApk(names)
    }

    private fun extractCoreFromApk(names: List<String>): String? {
        try {
            java.util.zip.ZipFile(applicationInfo.sourceDir).use { zip ->
                for (abi in Build.SUPPORTED_ABIS) {
                    for (n in names) {
                        val entry = zip.getEntry("lib/$abi/$n") ?: continue
                        val dir = File(filesDir, "cores/$abi").apply { mkdirs() }
                        val out = File(dir, n)
                        if (!(out.isFile && out.length() == entry.size)) {
                            zip.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                        }
                        android.util.Log.w("GBFlashPlayer", "Cœur absent du dossier natif : copié depuis l'APK ($abi/$n)")
                        return out.absolutePath
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("GBFlashPlayer", "Copie du cœur depuis l'APK impossible", e)
        }
        return null   // cœur absent pour l'architecture de cet appareil
    }

    /**
     * Force ~60 Hz pendant l'émulation.
     * Sur les écrans 90/120 Hz, un frame émulateur par vsync accélère le jeu (×1,5 / ×2).
     * On combine preferredDisplayModeId + preferredRefreshRate + setFrameRate (API 30+).
     * Appelé au démarrage et à chaque reprise de focus.
     */
    private fun lockRefreshRate60() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        try {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val modes = display.supportedModes ?: return
            val current = display.mode
            // Modes proches de 60 Hz (certains constructeurs exposent 59.94)
            val candidates = modes.filter { it.refreshRate in 58.5f..61.5f }
            val best = candidates.minByOrNull {
                kotlin.math.abs(it.physicalWidth - current.physicalWidth) +
                        kotlin.math.abs(it.physicalHeight - current.physicalHeight) +
                        kotlin.math.abs(it.refreshRate - 60f) * 10f
            }

            val lp = window.attributes
            if (best != null) {
                lp.preferredDisplayModeId = best.modeId
                Log.i(TAG, "Display mode ~60 Hz: ${best.refreshRate} Hz (modeId=${best.modeId})")
            } else {
                // Fallback : demander explicitement 60 Hz même sans mode exact
                @Suppress("DEPRECATION")
                lp.preferredRefreshRate = 60f
                Log.i(TAG, "Aucun mode 60 Hz trouvé — preferredRefreshRate=60")
            }
            window.attributes = lp


        } catch (e: Exception) {
            Log.w(TAG, "lockRefreshRate60: ${e.message}")
        }
    }

    /**
     * Notifs / volume : le vsync part en vrille et le jeu file.
     * On pause le thread GL tant que la fenêtre n'a pas le focus.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && handheld) applyHandheldWindow()
        if (hasFocus) {
            // Re-forcer 60 Hz à chaque retour (notif, volume, etc. peuvent remettre le mode natif)
            lockRefreshRate60()
        }
        val v = retro ?: return
        try {
            if (hasFocus) {
                if (!shuttingDown) {
                    // Reprendre aussi le son, seulement si c'est nous qui l'avions arrêté
                    if (audioPausedByFocus) {
                        audioPausedByFocus = false
                        LibretroDroid.resume()
                    }
                    v.onResume()
                    if (!fastForward) v.frameSpeed = 1
                }
            } else if (!shuttingDown) {
                v.onPause()
                // v.onPause() arrête seulement l'image : le son de LibretroDroid continuait de tourner à vide
                // pendant le menu, vidait le tampon et dérégulait la vitesse audio -> clics au retour.
                LibretroDroid.pause()
                audioPausedByFocus = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "onWindowFocusChanged: ${e.message}")
        }
    }

    /** Son arrêté par nous à la perte de focus (menu, notification…), à reprendre au retour. */
    private var audioPausedByFocus = false

    private fun press(keyCode: Int, down: Boolean) {
        if (shuttingDown) return
        retro?.sendKeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, keyCode)
    }

    // ------------------------------------------------------------------ manettes Bluetooth / USB
    private val dirKeys = intArrayOf(
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN
    )
    private val dirDown = BooleanArray(4)

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            val d = InputDevice.getDevice(deviceId) ?: return
            if (isGamepad(d)) Toast.makeText(this@EmulatorActivity, tr(R.string.emu_pad_connected, d.name), Toast.LENGTH_SHORT).show()
        }
        override fun onInputDeviceRemoved(deviceId: Int) {
            Toast.makeText(this@EmulatorActivity, tr(R.string.emu_pad_disconnected), Toast.LENGTH_SHORT).show()
        }
        override fun onInputDeviceChanged(deviceId: Int) {}
    }

    private fun isGamepad(d: InputDevice): Boolean =
        (d.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (d.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK

    private fun setupGamepadNotifications() {
        val im = getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return
        inputManager = im
        im.registerInputDeviceListener(deviceListener, null)
        val pad = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }.firstOrNull { isGamepad(it) }
        if (pad != null) Toast.makeText(this, tr(R.string.emu_pad_detected, pad.name), Toast.LENGTH_SHORT).show()
    }

    /** Boutons de manette → boutons de la console (A/B inversables, gâchettes L2/R2 = L/R). */
    private fun mapPadKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_Y ->
            if (swapAB) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X ->
            if (swapAB) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
        KeyEvent.KEYCODE_BUTTON_L2 -> KeyEvent.KEYCODE_BUTTON_L1
        KeyEvent.KEYCODE_BUTTON_R2 -> KeyEvent.KEYCODE_BUTTON_R1
        else -> code
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE -> {
                // Laisser le système gérer le volume ; forcer la vitesse normale
                try { if (!fastForward) retro?.frameSpeed = 1 } catch (_: Exception) {}
                return super.dispatchKeyEvent(event)
            }
            KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                return super.dispatchKeyEvent(event)
            KeyEvent.KEYCODE_BACK -> return super.dispatchKeyEvent(event)
            // Bouton central de la manette (Xbox / Home) : ouvre le menu
            KeyEvent.KEYCODE_BUTTON_MODE -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && !mappingTurbo) showMenu = true
                return true
            }
        }
        // Mode « assigner le bouton Turbo » : la première touche de manette valide est retenue
        if (mappingTurbo) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && isMappableTurboKey(event.keyCode)) {
                turboPadKey = event.keyCode
                prefs.turboPadKey = event.keyCode
                mappingTurbo = false
                Toast.makeText(this, tr(R.string.emu_turbo_button, padKeyLabel(event.keyCode)), Toast.LENGTH_SHORT).show()
            }
            return true
        }
        // Bouton de manette assigné au Turbo : accéléré TANT QUE le bouton est maintenu appuyé
        if (turboPadKey != 0 && event.keyCode == turboPadKey) {
            if (!shuttingDown) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) setTurboHeld(true)
                else if (event.action == KeyEvent.ACTION_UP) setTurboHeld(false)
            }
            return true
        }
        // Console portable : SELECT + START ensemble = menu (pas de bouton tactile)
        if (handheld && !showMenu) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BUTTON_SELECT -> selectDown = event.action == KeyEvent.ACTION_DOWN
                KeyEvent.KEYCODE_BUTTON_START -> startDown = event.action == KeyEvent.ACTION_DOWN
            }
            if (selectDown && startDown) {
                selectDown = false; startDown = false
                try {
                    retro?.sendKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_SELECT)
                    retro?.sendKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_START)
                } catch (_: Exception) {}
                showMenu = true
                return true
            }
        }
        val r = retro ?: return super.dispatchKeyEvent(event)
        val fromPad = (event.source and InputDevice.SOURCE_GAMEPAD) != 0 ||
                (event.source and InputDevice.SOURCE_DPAD) != 0 ||
                (event.source and InputDevice.SOURCE_JOYSTICK) != 0
        val padKey = KeyEvent.isGamepadButton(event.keyCode) || event.keyCode in dirKeys
        if (fromPad || padKey) {
            if (shuttingDown) return true
            try { r.sendKeyEvent(event.action, mapPadKey(event.keyCode)) } catch (_: Exception) {}
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    /** Croix directionnelle « hat » et stick gauche des manettes → directions de la console. */
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val isJoy = (ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (isJoy && ev.action == MotionEvent.ACTION_MOVE && !shuttingDown) {
            val hatX = ev.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = ev.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val x = if (abs(hatX) > 0.5f) hatX else ev.getAxisValue(MotionEvent.AXIS_X)
            val y = if (abs(hatY) > 0.5f) hatY else ev.getAxisValue(MotionEvent.AXIS_Y)
            val want = booleanArrayOf(x < -0.5f, x > 0.5f, y < -0.5f, y > 0.5f)
            for (i in 0..3) {
                if (want[i] != dirDown[i]) {
                    dirDown[i] = want[i]
                    try {
                        retro?.sendKeyEvent(if (want[i]) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, dirKeys[i])
                    } catch (_: Exception) {}
                }
            }
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    companion object {
        const val EXTRA_ROM = "rom"
        const val EXTRA_ERROR = "fr.alanpradet.gbflashplayer.EMU_ERROR"
        const val EXTRA_WRITEBACK = "writeback"
        private const val TAG = "GBFlashPlayer-Emu"
    }
}

/** MENU : pastille bleue (GB/GBC) ou indigo foncé (GBA, pour rester lisible sur la coque violette). */
@Composable
private fun MenuButton(w: Dp, gba: Boolean, onClick: () -> Unit) {
    GbPill("MENU", w, if (gba) Color(0xFF2E2766) else GbMenuBg, Color.White, onClick)
}

/** TURBO : gris foncé au repos, ambre quand il est actif. */
@Composable
private fun TurboButton(active: Boolean, w: Dp, gba: Boolean, onClick: () -> Unit) {
    GbPill(
        "TURBO", w,
        if (active) GbTurboOn else if (gba) Color(0xFF6B6B76) else GbTurboOff,
        if (active) Color(0xFF2A1A00) else Color.White,
        onClick
    )
}

@Composable
private fun SameBoyStyleMenu(
    audioStats: String,
    fastForward: Boolean,
    muted: Boolean,
    shaderLabel: String,
    showSgb: Boolean,
    sgbOn: Boolean,
    onToggleSgb: () -> Unit,
    sgbBorderOn: Boolean,
    onToggleSgbBorder: () -> Unit,
    showPalette: Boolean,
    paletteLabel: String,
    onPalette: () -> Unit,
    showColorCorrection: Boolean,
    colorCorrection: Boolean,
    onToggleColorCorrection: () -> Unit,
    swapAB: Boolean,
    showTurboBtn: Boolean,
    handheld: Boolean,
    noTouch: Boolean,
    onToggleHandheld: () -> Unit,
    turboLabel: String,
    status: String,
    onContinue: () -> Unit,
    onStates: () -> Unit,
    onToggleFast: () -> Unit,
    onToggleTurboBtn: () -> Unit,
    onMapTurbo: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleShader: () -> Unit,
    integerScale: Boolean,
    onToggleIntegerScale: () -> Unit,
    onEditLayout: () -> Unit,
    onToggleSwapAB: () -> Unit,
    onSaveCart: () -> Unit,
    onReset: () -> Unit,
    onQuit: () -> Unit,
) {
    // [GB Flash Player] Manette / télécommande : HAUT sur « Continuer » saute à « Quitter », BAS sur « Quitter »
    // revient à « Continuer » (le curseur fait le tour du menu).
    val firstFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val quitFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    fun Modifier.jumpOn(key: androidx.compose.ui.input.key.Key, target: androidx.compose.ui.focus.FocusRequester) =
        this.onPreviewKeyEvent { e ->
            if (e.key == key && e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                try { target.requestFocus() } catch (_: Exception) {}
                true
            } else false
        }
    AlertDialog(
        onDismissRequest = onContinue,
        title = { Text(tr(R.string.emu_menu), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (status.isNotBlank()) {
                    Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                }
                MenuItem(tr(R.string.emu_continue), onContinue, modifier = Modifier.focusRequester(firstFocus)
                    .jumpOn(androidx.compose.ui.input.key.Key.DirectionUp, quitFocus))
                HorizontalDivider()
                MenuItem(tr(R.string.emu_states_menu), onStates)
                HorizontalDivider()
                MenuItem(if (fastForward) tr(R.string.emu_turbo_x2) + "  ✓" else tr(R.string.emu_turbo_x2), onToggleFast)
                if (!handheld) MenuItem(if (showTurboBtn) tr(R.string.emu_turbo_onscreen) + "  ✓" else tr(R.string.emu_turbo_onscreen), onToggleTurboBtn)
                MenuItem(if (muted) tr(R.string.emu_sound_muted_menu) else tr(R.string.emu_sound_on_menu), onToggleMute)
                MenuItem(tr(R.string.emu_menu_shader, shaderLabel), onToggleShader)
                MenuItem(if (integerScale) tr(R.string.emu_integer_scale_menu) + "  ✓" else tr(R.string.emu_integer_scale_menu), onToggleIntegerScale)
                if (showPalette) MenuItem(tr(R.string.emu_menu_palette, paletteLabel), onPalette)
                if (showColorCorrection) MenuItem(
                    if (colorCorrection) tr(R.string.emu_color_correction_menu) + "  ✓" else tr(R.string.emu_color_correction_menu),
                    onToggleColorCorrection
                )
                if (showSgb) MenuItem(if (sgbOn) tr(R.string.emu_sgb_menu) + "  ✓" else tr(R.string.emu_sgb_menu), onToggleSgb)
                // Visible seulement quand le Super Game Boy est coché
                if (showSgb && sgbOn) MenuItem(
                    if (sgbBorderOn) tr(R.string.emu_sgb_border_menu) else tr(R.string.emu_sgb_full_menu),
                    onToggleSgbBorder
                )
                HorizontalDivider()
                // Pas de boutons à toucher sur TV / appareil sans écran tactile
                if (!handheld && !noTouch) MenuItem(tr(R.string.emu_move_buttons), onEditLayout)
                MenuItem(if (handheld) tr(R.string.emu_console_mode_menu) + "  ✓" else tr(R.string.emu_console_mode_menu), onToggleHandheld)
                MenuItem(if (swapAB) tr(R.string.emu_swap_ab_menu) + "  ✓" else tr(R.string.emu_swap_ab_menu), onToggleSwapAB)
                MenuItem(tr(R.string.emu_turbo_pad_menu, turboLabel), onMapTurbo)
                HorizontalDivider()
                MenuItem(tr(R.string.emu_save_phone_cart), onSaveCart)
                MenuItem(tr(R.string.emu_reset_console), onReset)
                HorizontalDivider()
                MenuItem(tr(R.string.quit_confirm), onQuit, modifier = Modifier.focusRequester(quitFocus)
                    .jumpOn(androidx.compose.ui.input.key.Key.DirectionDown, firstFocus))
                if (audioStats.isNotBlank()) {
                    HorizontalDivider()
                    Text(tr(R.string.emu_test_report), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(audioStats, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {}
    )
}

/** Plusieurs emplacements de save states : chaque ligne a Sauver / Charger, la date et « vide ». */
@Composable
private fun StatesDialog(
    slots: Int,
    tick: Int,
    status: String,
    lastModified: (Int) -> Long,
    onSave: (Int) -> Unit,
    onLoad: (Int) -> Unit,
    onClose: () -> Unit
) {
    val fmt = remember { java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr(R.string.emu_states), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (status.isNotBlank()) {
                    Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                }
                for (n in 1..slots) {
                    val ms = remember(n, tick) { lastModified(n) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr(R.string.emu_slot, n), fontSize = 14.sp)
                            Text(
                                if (ms > 0L) fmt.format(java.util.Date(ms)) else tr(R.string.emu_empty),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onSave(n) }) { Text(tr(R.string.emu_save_btn)) }
                        TextButton(onClick = { onLoad(n) }, enabled = ms > 0L) { Text(tr(R.string.emu_load_btn)) }
                    }
                    if (n < slots) HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr(R.string.common_close)) } }
    )
}

/** Fenêtre avec un menu déroulant : le choix est appliqué immédiatement via [onSelect]. */
@Composable
private fun ChoiceDialog(
    title: String,
    hint: String?,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hint != null) {
                    Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(options.getOrElse(selected) { "—" }, modifier = Modifier.weight(1f))
                        Text("▾")
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        options.forEachIndexed { i, label ->
                            DropdownMenuItem(
                                text = { Text(if (i == selected) "✓  $label" else label) },
                                onClick = { open = false; onSelect(i) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr(R.string.common_close)) } }
    )
}

/** Shaders proposés par LibretroDroid (le moteur n'en expose pas d'autres). L'ordre = index mémorisé. */
private class ShaderOpt(@androidx.annotation.StringRes private val labelRes: Int, val config: ShaderConfig) {
    val label: String get() = tr(labelRes)
}

private val SHADERS = listOf(
    ShaderOpt(R.string.shader_sharp, ShaderConfig.Sharp),
    ShaderOpt(R.string.shader_lcd, ShaderConfig.LCD),
    ShaderOpt(R.string.shader_smooth, ShaderConfig.Default),
    ShaderOpt(R.string.shader_crt, ShaderConfig.CRT),
    ShaderOpt(R.string.shader_none, ShaderConfig.None),
    ShaderOpt(R.string.shader_dot_pixel_transparency, ShaderConfig.DotPixelTransparency),
    ShaderOpt(R.string.shader_gba_color_dot, ShaderConfig.GbaColorDot),
)

/** Affichages des jeux Game Boy (options du cœur Gambatte). */
private class PaletteOpt(
    @androidx.annotation.StringRes private val labelRes: Int,
    val colorization: String,
    val internal: String?,
    val pixelShift: String? = null,   // palette du pack PixelShift 1 (quand internal = « PixelShift - Pack 1 »)
) {
    val label: String get() = tr(labelRes)
}

private val GB_PALETTES = listOf(
    PaletteOpt(R.string.palette_gray, "disabled", null),
    PaletteOpt(R.string.palette_gbc, "auto", null),
    PaletteOpt(R.string.palette_dmg, "internal", "GB - DMG"),
    PaletteOpt(R.string.palette_pocket, "internal", "GB - Pocket"),
    PaletteOpt(R.string.palette_light, "internal", "GB - Light"),
    PaletteOpt(R.string.palette_bw, "internal", "GBC - Grayscale"),
    PaletteOpt(R.string.palette_bgb, "internal", "PixelShift - Pack 1", "PixelShift 03 - BGB 0.3 Emulator"),
)

private fun paletteVariables(index: Int): Array<Variable> {
    val p = GB_PALETTES[index.coerceIn(0, GB_PALETTES.size - 1)]
    val out = ArrayList<Variable>(3)
    out += Variable("gambatte_gb_colorization", p.colorization)
    p.internal?.let { out += Variable("gambatte_gb_internal_palette", it) }
    p.pixelShift?.let { out += Variable("gambatte_gb_palette_pixelshift_1", it) }
    return out.toTypedArray()
}

/**
 * Correction des couleurs de Gambatte : imite l'écran LCD de la Game Boy Color (couleurs moins saturées).
 * Activée = réglage par défaut du cœur (« GBC only » + mode « accurate ») ; désactivée = couleurs brutes.
 */
private fun colorCorrectionVariables(on: Boolean): Array<Variable> = arrayOf(
    Variable("gambatte_gbc_color_correction", if (on) "GBC only" else "disabled"),
    Variable("gambatte_gbc_color_correction_mode", "accurate"),
)

@Composable
private fun MenuItem(label: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Hold(
    label: String, keyCode: Int, size: Dp, press: (Int, Boolean) -> Unit, round: Boolean = true, w: Dp = size,
    bg: Color = Color(0x66FFFFFF), fg: Color = Color.White
) {
    Box(
        Modifier.size(w, size).background(bg, if (round) CircleShape else RoundedCornerShape(10.dp))
            .pointerInput(keyCode) { detectTapGestures(onPress = { press(keyCode, true); tryAwaitRelease(); press(keyCode, false) }) },
        contentAlignment = Alignment.Center
    ) { Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

/** Gâchettes L / R de la GBA : gris, comme les autres boutons. */
@Composable
private fun Shoulders(m: Modifier, press: (Int, Boolean) -> Unit) {
    Row(m, horizontalArrangement = Arrangement.SpaceBetween) {
        Hold("L", KeyEvent.KEYCODE_BUTTON_L1, 40.dp, press, false, 110.dp, GbaGray, Color(0xFF4A4A55))
        Hold("R", KeyEvent.KEYCODE_BUTTON_R1, 40.dp, press, false, 110.dp, GbaGray, Color(0xFF4A4A55))
    }
}

/** Rectangle de l'image du jeu (coordonnées de la fenêtre), fourni aux boutons déplaçables. */
private val LocalGameScreenRect = compositionLocalOf<() -> Rect?> { { null } }

/** Mode « disposition des boutons » : tailles, bouton sélectionné et sa zone (coordonnées de la fenêtre). */
private class LayoutEdit(val scales: MutableMap<String, Float>) {
    var selected by mutableStateOf<String?>(null)
    /** A et B séparés (sinon un seul bloc, où le pouce glisse de B à A). */
    var split by mutableStateOf(false)
    /** Direction de B vers A dans le bloc, en degrés ; null = disposition d'origine. */
    var angle by mutableStateOf<Float?>(null)
    var selectedRect by mutableStateOf<Rect?>(null)
}

private val LocalLayoutEdit = compositionLocalOf<LayoutEdit?> { null }

/**
 * A et B : un seul bloc (le pouce glisse de B à A ; miroir et rotation possibles) ou deux boutons
 * séparés, chacun avec sa place et sa taille. Séparés, ils partent de la place du bloc d'origine.
 */
@Composable
private fun SplitAB(
    orient: String,
    editing: Boolean,
    offsets: MutableMap<String, Offset>,
    persist: () -> Unit,
    s: Dp,
    gba: Boolean,
    press: (Int, Boolean) -> Unit,
    modifier: Modifier
) {
    val edit = LocalLayoutEdit.current
    if (edit?.split != true) {
        Movable("ab", orient, editing, offsets, persist, modifier) {
            GbButtonsAB(Modifier, press, s, gba, edit?.angle)
        }
        return
    }
    val (gw, gh) = abGroupSize(s, gba)
    Box(modifier.size(gw, gh)) {
        Movable("b", orient, editing, offsets, persist, Modifier.align(Alignment.TopStart).offset(0.dp, s)) {
            GbSingleButton(Modifier, press, KeyEvent.KEYCODE_BUTTON_B, "B", s, gba)
        }
        Movable("a", orient, editing, offsets, persist, Modifier.align(Alignment.TopStart).offset(gw - s, 0.dp)) {
            GbSingleButton(Modifier, press, KeyEvent.KEYCODE_BUTTON_A, "A", s, gba)
        }
    }
}

/**
 * Agrandit / réduit un contrôle : il est mesuré à sa taille d'origine puis dessiné à l'échelle [s],
 * et occupe vraiment cette place (glisser, limites de la fenêtre, zone tactile).
 */
private fun Modifier.scaled(s: Float): Modifier = if (s == 1f) this else layout { m, c ->
    val inner = Constraints(
        maxWidth = if (c.hasBoundedWidth) (c.maxWidth / s).roundToInt() else Constraints.Infinity,
        maxHeight = if (c.hasBoundedHeight) (c.maxHeight / s).roundToInt() else Constraints.Infinity
    )
    val p = m.measure(inner)
    val w = (p.width * s).roundToInt()
    val h = (p.height * s).roundToInt()
    layout(w, h) {
        p.placeWithLayer((w - p.width) / 2, (h - p.height) / 2) { scaleX = s; scaleY = s }
    }
}

/**
 * Barre « − 120 % + » du bouton sélectionné : au-dessus de lui s'il y a la place, sinon en dessous,
 * et de son côté de l'écran de jeu (sans le recouvrir quand c'est possible).
 * Toucher le pourcentage remet la taille d'origine.
 */
@Composable
private fun SizeBar(
    target: Rect, game: Rect?, pct: Int, onStep: (Int) -> Unit, onReset: () -> Unit,
    extra: (@Composable RowScope.() -> Unit)? = null
) {
    val view = LocalView.current
    val d = LocalDensity.current
    val barW = with(d) { 180.dp.toPx() }
    val barH = with(d) { (if (extra != null) 104.dp else 56.dp).toPx() }
    val gap = with(d) { 8.dp.toPx() }
    val m = with(d) { 4.dp.toPx() }
    val top = WindowInsets.statusBars.getTop(d).toFloat()
    var x = (target.center.x - barW / 2).coerceIn(m, (view.width - barW - m).coerceAtLeast(m))
    if (game != null && x < game.right && x + barW > game.left) {
        if (target.center.x < game.left && game.left - barW - m >= m) x = game.left - barW - m
        else if (target.center.x > game.right && game.right + barW + m <= view.width) x = game.right + m
    }
    val y = if (target.top - gap - barH >= top + m) target.top - gap - barH
    else if (target.bottom + gap + barH <= view.height - m) target.bottom + gap
    else (target.top + m).coerceAtLeast(top + m)
    Column(
        Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .width(180.dp)
            .background(Color(0xD9000000), RoundedCornerShape(26.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val btn = Modifier.size(44.dp).background(Color(0x24FFFFFF), CircleShape)
        val less = tr(R.string.emu_size_smaller)
        val more = tr(R.string.emu_size_bigger)
        val orig = tr(R.string.emu_size_reset)
        Box(btn.semantics { contentDescription = less }.pointerInput(Unit) { detectTapGestures { onStep(-1) } },
            contentAlignment = Alignment.Center) { Text("−", color = Color.White, fontSize = 22.sp) }
        Box(Modifier.weight(1f).height(44.dp).semantics { contentDescription = orig }
            .pointerInput(Unit) { detectTapGestures { onReset() } }, contentAlignment = Alignment.Center) {
            Text("$pct %", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        }
        Box(btn.semantics { contentDescription = more }.pointerInput(Unit) { detectTapGestures { onStep(1) } },
            contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontSize = 22.sp) }
    }
    if (extra != null) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = extra
        )
    }
    }
}

/** Bouton rond de la barre de taille (miroir, rotation). */
@Composable
private fun BarIcon(glyph: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).background(Color(0x24FFFFFF), CircleShape)
            .semantics { contentDescription = label }
            .pointerInput(Unit) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center
    ) { Text(glyph, color = Color.White, fontSize = 20.sp) }
}

/** Pastille texte de la barre de taille (Séparer / Grouper A-B). */
@Composable
private fun BarPill(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, softWrap = false)
    }
}

/**
 * Enveloppe un contrôle tactile : en mode « édition », il se déplace au doigt.
 * [orient] ("port" / "land") et [offsets] servent de clés au détecteur de gestes : sans cela, après un
 * pivot, le geste gardait l'ancienne map et l'ancien « persist » et modifiait/enregistrait la
 * disposition de l'autre orientation.
 *
 * Limites : le bouton reste toujours entièrement dans la fenêtre, et pendant le glisser il ne peut pas
 * entrer dans l'image du jeu (il « bute » contre son bord).
 *
 * Taille : toucher le bouton le sélectionne (barre − / + ailleurs), ou le pincer à deux doigts
 * (60 % à 160 %, arrondi à 10 % en lâchant). La taille sert aussi hors du mode édition.
 */
@Composable
private fun Movable(
    id: String,
    orient: String,
    editing: Boolean,
    offsets: MutableMap<String, Offset>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val currentDone by rememberUpdatedState(onDone)
    val view = LocalView.current
    val gameRect = LocalGameScreenRect.current
    val margin = with(LocalDensity.current) { 4.dp.toPx() }
    // Position et taille SANS décalage (mesurées avant le modifier offset)
    var base by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    /** Ramène le décalage pour que le bouton reste dans la fenêtre. */
    fun clampWindow(o: Offset): Offset {
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        if (w <= 0f || h <= 0f || view.width <= 0 || view.height <= 0) return o
        val minX = margin - base.x
        val maxX = view.width - margin - w - base.x
        val minY = margin - base.y
        val maxY = view.height - margin - h - base.y
        return Offset(
            if (maxX >= minX) o.x.coerceIn(minX, maxX) else o.x,
            if (maxY >= minY) o.y.coerceIn(minY, maxY) else o.y
        )
    }

    /** Fenêtre + interdiction d'entrer dans l'image du jeu. */
    fun clampDrag(o: Offset): Offset {
        val c = clampWindow(o)
        val s = gameRect() ?: return c
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        if (w <= 0f || h <= 0f) return c
        val l = base.x + c.x
        val t = base.y + c.y
        val r = l + w
        val b = t + h
        val overlaps = r > s.left && l < s.right && b > s.top && t < s.bottom
        if (!overlaps) return c
        // Sorties possibles : à gauche, à droite, au-dessus, en dessous de l'image (encore dans la fenêtre)
        val minL = margin
        val maxL = view.width - margin - w
        val minT = margin
        val maxT = view.height - margin - h
        val options = ArrayList<Offset>(4)
        if (s.left - w >= minL) options += Offset(c.x + (s.left - r), c.y)
        if (s.right <= maxL) options += Offset(c.x + (s.right - l), c.y)
        if (s.top - h >= minT) options += Offset(c.x, c.y + (s.top - b))
        if (s.bottom <= maxT) options += Offset(c.x, c.y + (s.bottom - t))
        return options.minByOrNull { abs(it.x - c.x) + abs(it.y - c.y) } ?: c
    }

    val edit = LocalLayoutEdit.current
    val scale = edit?.scales?.get(id) ?: 1f
    val isSelected = editing && edit?.selected == id
    val o = clampWindow(offsets[id] ?: Offset.Zero)
    // Après un changement de taille : le bouton ne doit pas finir sur l'image du jeu
    LaunchedEffect(editing, size) {
        if (editing && size != IntSize.Zero) {
            val cur = offsets[id] ?: Offset.Zero
            val fixed = clampDrag(clampWindow(cur))
            if (fixed != cur && (offsets.containsKey(id) || fixed != Offset.Zero)) offsets[id] = fixed
        }
    }
    Box(
        modifier
            .onGloballyPositioned { base = it.positionInRoot(); size = it.size }
            .offset { IntOffset(o.x.roundToInt(), o.y.roundToInt()) }
            .then(if (isSelected) Modifier.onGloballyPositioned { edit?.selectedRect = it.boundsInRoot() } else Modifier)
    ) {
        Box(Modifier.scaled(scale)) { content() }
        if (editing) {
            // Calque transparent par-dessus : capte le glisser et empêche d'appuyer sur les touches
            // Un doigt : glisser (ou toucher = sélectionner) ; deux doigts : pincer = taille
            Box(
                Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isSelected) 0.32f else 0.25f), RoundedCornerShape(8.dp))
                    .border(if (isSelected) 3.dp else 2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                    .pointerInput(id, orient, offsets, edit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var moved = false
                            var pinched = false
                            var travel = 0f
                            var pinchScale = edit?.scales?.get(id) ?: 1f
                            do {
                                val ev = awaitPointerEvent()
                                val fingers = ev.changes.count { it.pressed }
                                if (fingers >= 2 && edit != null) {
                                    pinched = true
                                    moved = true
                                    val z = ev.calculateZoom()
                                    if (z != 1f) {
                                        pinchScale = (pinchScale * z).coerceIn(0.6f, 1.6f)
                                        edit.scales[id] = pinchScale
                                    }
                                } else if (!pinched) {
                                    val pan = ev.calculatePan()
                                    travel += pan.getDistance()
                                    if (travel > viewConfiguration.touchSlop) moved = true
                                    if (moved) {
                                        val cur = clampWindow(offsets[id] ?: Offset.Zero)
                                        offsets[id] = clampDrag(cur + pan)
                                    }
                                }
                                ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            } while (ev.changes.any { it.pressed })
                            if (pinched && edit != null) {
                                edit.scales[id] = (pinchScale * 10).roundToInt() / 10f
                                edit.selected = id
                            }
                            if (!moved) edit?.selected = id
                            currentDone()
                        }
                    }
            )
            if (isSelected) {
                // Poignée : montre le bouton sélectionné
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(9.dp, 9.dp).size(18.dp)
                        .background(Color.White, CircleShape).padding(3.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
    }
}
