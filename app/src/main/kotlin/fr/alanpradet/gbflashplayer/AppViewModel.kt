package fr.alanpradet.gbflashplayer

import fr.alanpradet.gbflashplayer.i18n.tr
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hoho.android.usbserial.driver.UsbSerialProber
import fr.alanpradet.gbflashplayer.data.AppTheme
import fr.alanpradet.gbflashplayer.data.BoxArt
import fr.alanpradet.gbflashplayer.data.GameEntry
import fr.alanpradet.gbflashplayer.data.Prefs
import fr.alanpradet.gbflashplayer.data.Library
import fr.alanpradet.gbflashplayer.hw.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Conflit save cartouche vs bibliothèque (partie jouée sur émulateur entre-temps). */
data class SaveConflict(
    val romName: String,
    val localSize: Long,
    val cartSize: Int,
    val localDate: String,
)

data class UiState(
    val connected: Boolean = false,
    val deviceLabel: String = tr(R.string.no_reader_connected),
    val mode: CartMode = CartMode.DMG,
    val gbaSave: GbaSave = GbaSave.SRAM,
    val cart: CartInfo? = null,
    val busy: Boolean = false,
    val busyLabel: String = "",
    val progress: Float = 0f,
    val log: List<String> = emptyList(),
    val games: List<GameEntry> = emptyList(),
    val saveConflict: SaveConflict? = null,
    /** Résultat du test de la cartouche (puce flash + en-tête). */
    val cartOrigin: CartOrigin = CartOrigin.UNKNOWN,
    /** Fenêtre « Quelle cartouche est insérée ? » à afficher (bouton Connecter ou lecteur branché). */
    val askCartType: Boolean = false,
    /** Résultat du test de la mémoire de sauvegarde, affiché dans une fenêtre (null = rien à afficher). */
    val memTestResult: String? = null,
    /** Outils avancés visibles (réglages). */
    val advancedTools: Boolean = true,
    /** Lecteur branché = GB Operator (certaines fonctions pas encore disponibles). */
    val isGbOperator: Boolean = false,
    /** Partage en attente : affiché dans notre propre liste d'applis (pilotable à la télécommande). */
    val shareRequest: ShareRequest? = null,
)

/** [GB Flash Player] Demande de partage : l'intent ACTION_SEND prêt et le titre de la fenêtre. */
class ShareRequest(val intent: Intent, val title: String)

/**
 * OFFICIAL : non réinscriptible + en-tête Nintendo strictement conforme -> « Cartouche officielle ».
 * MAYBE_OFFICIAL : non réinscriptible mais en-tête non conforme -> bouton Flasher grisé.
 * FLASH : puce flash détectée. UNKNOWN : pas testé / lecture impossible.
 */
enum class CartOrigin { UNKNOWN, FLASH, MAYBE_OFFICIAL, OFFICIAL }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    companion object {
        @Volatile var instance: AppViewModel? = null
            private set
    }
    private val ctx: Context get() = getApplication()
    val library = Library(app)
    private val prefs = Prefs(app)

    private val _theme = MutableStateFlow(prefs.theme)
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()
    fun setTheme(t: AppTheme) {
        prefs.theme = t
        _theme.value = t
        _wallpaper.value = prefs.wallpaper
    }
    private val _wallpaper = MutableStateFlow(prefs.wallpaper)
    val wallpaper: StateFlow<Int> = _wallpaper.asStateFlow()
    fun setWallpaper(i: Int) { prefs.wallpaper = i; _wallpaper.value = i }
    private val _wallpaperBlur = MutableStateFlow(prefs.wallpaperBlur)
    val wallpaperBlur: StateFlow<Int> = _wallpaperBlur.asStateFlow()
    fun setWallpaperBlur(i: Int) { prefs.wallpaperBlur = i; _wallpaperBlur.value = i }

    private val _ui = MutableStateFlow(
        UiState(games = library.list(), advancedTools = prefs.advancedTools, log = loadSavedLog())
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    /** Événement : ouvrir l'émulateur avec cette ROM. */
    private val _launchEmulator = MutableSharedFlow<File>(extraBufferCapacity = 1)
    val launchEmulator = _launchEmulator.asSharedFlow()

    private var gbx: GbxCartRw? = null
    private var chis: ChisFlashBurner? = null
    private var gbo: GbOperator? = null
    private enum class ReaderKind { NONE, GBX, CHIS, GBO }
    private var readerKind: ReaderKind = ReaderKind.NONE

    private val usb get() = ctx.getSystemService(Context.USB_SERVICE) as UsbManager

    private var gboConnectAt = 0L
    private var gboQuickDrops = 0

    private val permAction = "fr.alanpradet.gbflashplayer.USB_PERMISSION"
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                permAction -> if (i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) connect() else log("Permission USB refusée.")
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val wasGbo = readerKind == ReaderKind.GBO
                    disconnect(); log("Lecteur débranché.")
                    // [GB Flash Player] GB Operator qui se débranche tout seul peu après la connexion, plusieurs
                    // fois de suite : alimentation insuffisante (hub non alimenté, cartouche à vibreur…)
                    if (wasGbo) {
                        if (System.currentTimeMillis() - gboConnectAt < 20_000) gboQuickDrops++ else gboQuickDrops = 0
                        if (gboQuickDrops >= 2) {
                            log("⚠ Le GB Operator se débranche tout seul : il manque sans doute d'alimentation " +
                                "(hub non alimenté, cartouche à vibreur ou GBA). Branche-le en direct ou sur un hub alimenté.")
                            gboQuickDrops = 0
                        }
                    }
                }
            }
        }
    }

    init {
        instance = this
        val f = IntentFilter(permAction).apply { addAction(UsbManager.ACTION_USB_DEVICE_DETACHED) }
        ContextCompat.registerReceiver(ctx, receiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onCleared() {
        instance = null
        ctx.unregisterReceiver(receiver)
        gbx?.close()
        try { chis?.close() } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------ utilitaires
    private fun log(s: String) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(Date())
        val line = "[$t] $s"
        _ui.update { it.copy(log = (it.log + line).takeLast(200)) }
        // [GB Flash Player] Journal aussi écrit dans un fichier : il survit à la fermeture de l'appli par Android
        // (box TV à peu de mémoire, ex. pendant le choix d'une jaquette) et aux plantages.
        try { logFile().appendText(line + "\n") } catch (_: Exception) {}
    }

    private fun logFile(): java.io.File = java.io.File(ctx.filesDir, "journal.txt")

    /** Journal de la session précédente (si l'appli a été fermée) : 200 dernières lignes, fichier réduit d'autant. */
    private fun loadSavedLog(): List<String> = try {
        val f = logFile()
        if (!f.isFile) emptyList() else {
            val lines = f.readLines().filter { it.isNotBlank() }.takeLast(200)
            f.writeText(if (lines.isEmpty()) "" else lines.joinToString("\n", postfix = "\n"))
            if (lines.isEmpty()) emptyList() else lines + "——— (appli relancée) ———"
        }
    } catch (_: Exception) { emptyList() }

    fun refreshLibrary() = _ui.update { it.copy(games = library.list()) }
    fun setMode(m: CartMode) = _ui.update { it.copy(mode = m, cart = null, cartOrigin = CartOrigin.UNKNOWN) }

    /** Demande le type de cartouche AVANT toute connexion (jamais de connexion sans ce choix). */
    fun requestConnect() { if (!_ui.value.connected) _ui.update { it.copy(askCartType = true) } }
    fun cancelConnect() = _ui.update { it.copy(askCartType = false) }
    fun connectAs(m: CartMode) {
        _ui.update { it.copy(askCartType = false) }
        setMode(m)
        connect()
    }
    fun setGbaSave(s: GbaSave) = _ui.update { it.copy(gbaSave = s) }
    fun cancel() { gbx?.cancelled = true; chis?.cancelled = true; gbo?.cancelled = true }
    fun clearLog() {
        _ui.update { it.copy(log = emptyList()) }
        try { logFile().writeText("") } catch (_: Exception) {}
    }
    fun logFromUi(s: String) = log(s)

    // ------------------------------------------------------------------ connexion USB
    fun connect() {
        val prober = UsbSerialProber.getDefaultProber()
        val drivers = prober.findAllDrivers(usb)
        val gbxDriver = drivers.firstOrNull {
            it.device.vendorId == 0x1A86 && it.device.productId == 0x7523
        }
        val chisDriver = drivers.firstOrNull {
            it.device.vendorId == ChisFlashBurner.VID && it.device.productId == ChisFlashBurner.PID
        }
        // [GB Flash Player] BennVenn Joey Jr (port série USB STM32 0483:5740) avec firmware FlashGBX
        val joeyDriver = drivers.firstOrNull { it.device.vendorId == 0x0483 && it.device.productId == 0x5740 }
            ?: usb.deviceList.values.firstOrNull { it.vendorId == 0x0483 && it.productId == 0x5740 }
                ?.let { com.hoho.android.usbserial.driver.CdcAcmSerialDriver(it) }
        val driver = gbxDriver ?: joeyDriver ?: chisDriver
        if (driver == null) {
            // Epilogue GB Operator : périphérique BULK « vendor-specific » (pas un port série)
            // Les deux identifiants USB : firmware 9.0+ (0x16D0:0x123D) et ancien (0x1D50:0x6018)
            val gbo = usb.deviceList.values.firstOrNull { GbOperator.matches(it) }
            if (gbo != null) { connectGbOperator(gbo); return }
        }
        if (driver == null) {
            log("Aucun lecteur détecté (GBxCart RW, Joey Jr, ChisFlash Burner ou GB Operator). Branche-le en OTG.")
            // Aide au diagnostic : liste ce qu'Android voit sur l'USB
            usb.deviceList.values.forEach { d ->
                log("  USB vu : VID 0x%04X  PID 0x%04X  (%s)".format(d.vendorId, d.productId, d.productName ?: "?"))
            }
            return
        }
        val dev: UsbDevice = driver.device
        if (!usb.hasPermission(dev)) {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, 0, Intent(permAction).setPackage(ctx.packageName), flags)
            usb.requestPermission(dev, pi)
            return
        }
        val conn = usb.openDevice(dev) ?: run { log("Impossible d'ouvrir le périphérique USB."); return }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val port = driver.ports[0]
                port.open(conn)
                if (gbxDriver != null || (joeyDriver != null && driver === joeyDriver)) {
                    val isJoey = gbxDriver == null
                    val link = UsbLink(port)
                    if (isJoey) {
                        // Joey Jr (STM32) : le réglage de vitesse n'est pas géré par son firmware (FlashGBX non plus
                        // ne le change pas) ; un refus ici ne doit pas bloquer la connexion. DTR = « port ouvert ».
                        try { link.setBaud(1_000_000) } catch (e: Exception) { log("Joey Jr : réglage de vitesse ignoré (${e.message}).") }
                        link.setDtr(true)
                        link.setRts(true)
                        Thread.sleep(100)
                    } else link.setBaud(1_000_000)
                    val g = GbxCartRw(link)
                    if (isJoey) { g.onLog = { log(it) }; g.identifyJoey() } else g.identify()
                    gbx = g
                    chis = null
                    readerKind = ReaderKind.GBX
                    val label = if (isJoey) g.friendlyName else "GBxCart RW"
                    _ui.update {
                        it.copy(
                            connected = true,
                            deviceLabel = "$label — firmware ${g.firmwareLabel}"
                        )
                    }
                    log("Connecté : $label, firmware ${g.firmwareLabel}.")
                    if (g.isOldFirmware) log("⚠ Firmware ${g.fwId}${g.fwVersion} ancien : mode test : lecture ET flash autorisés (protocole non vérifié sur ce firmware, risque pour la cartouche). Mise à jour conseillée (FlashGBX).")
                    try {
                        g.cancelled = false
                        g.onLog = { log(it) }
                        g.setMode(_ui.value.mode)
                        val info = identifyCartGbx(g)
                        log("Cartouche : ${info.title.ifBlank { "(sans titre)" }} — ${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko.")
                        probeOfficialGbx(g, info)
                        try { g.powerOff() } catch (_: Exception) {}
                    } catch (e: Exception) {
                        log("Identification auto : ${e.message} (tu pourras réessayer avec Jouer / Backup)")
                        try { g.powerOff() } catch (_: Exception) {}
                    }
                } else {
                    // ChisFlash Burner : meme couche serie (UsbLink) que GBxCart
                    val link = UsbLink(port)
                    val c = ChisFlashBurner(link)
                    c.open()
                    c.identify()
                    Thread.sleep(100)
                    chis = c
                    gbx = null
                    readerKind = ReaderKind.CHIS
                    _ui.update {
                        it.copy(
                            connected = true,
                            deviceLabel = "ChisFlash Burner"
                        )
                    }
                    log("Connecté : ChisFlash Burner.")
                    try {
                        c.cancelled = false
                        c.onLog = { log(it) }
                        c.setMode(_ui.value.mode)
                        val info = identifyCartChis(c)
                        log("Cartouche : ${info.title.ifBlank { "(sans titre)" }} — ${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko.")
                        probeOfficialChis(c, info)
                        c.powerOff()
                    } catch (e: Exception) {
                        log("Identification auto : ${e.message} (tu pourras réessayer avec Jouer / Backup)")
                        try { c.powerOff() } catch (_: Exception) {}
                    }
                }
            } catch (e: Exception) {
                log("Connexion impossible : ${e.message}")
                gbx?.close(); gbx = null
                try { chis?.close() } catch (_: Exception) {}
                chis = null
                readerKind = ReaderKind.NONE
                _ui.update { it.copy(connected = false, isGbOperator = false, deviceLabel = tr(R.string.no_reader_connected)) }
            }
        }
    }

    /** GB Operator : sonde seule (commande 0x04, lecture seule) pour valider la connexion USB et capturer la réponse. */
    private fun connectGbOperator(dev: UsbDevice) {
        if (!usb.hasPermission(dev)) {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(ctx, 0, Intent(permAction).setPackage(ctx.packageName), flags)
            usb.requestPermission(dev, pi)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val g = GbOperator(usb, dev)
            try {
                g.onLog = { log(it) }
                g.open()
                log("GB Operator détecté (${g.firmwareFamily}).")
                gboConnectAt = System.currentTimeMillis()
                if (dev.vendorId != GbOperator.VID) {
                    log("⚠ Ancien firmware : mets le GB Operator à jour avec Epilogue Playback (seul le firmware récent est géré).")
                }
                gbx?.close(); gbx = null
                try { chis?.close() } catch (_: Exception) {}
                chis = null
                gbo = g
                readerKind = ReaderKind.GBO
                _ui.update { it.copy(connected = true, isGbOperator = true, deviceLabel = "GB Operator — ${g.firmwareFamily}") }
                try {
                    val info = identifyCartGbo(g)
                    if (_ui.value.mode != info.mode)
                        log("⚠ Le type choisi (${_ui.value.mode.label}) ne correspond pas : la cartouche est une " +
                            (if (info.mode == CartMode.AGB) "Game Boy Advance." else "Game Boy / Color."))
                    _ui.update { it.copy(mode = info.mode, cart = info) }
                } catch (e: Exception) {
                    log("Identification auto : ${e.message}")
                }
                // [GB Flash Player] 0.9.3 : SDK officiel d'Epilogue présent ? (lecture seule, pour la suite)
                try {
                    val sdk = g.probeSdk()
                    if (sdk != null) log("SDK officiel Epilogue : présent (protocole ${sdk.protocol}, firmware ${sdk.appFw} / système ${sdk.sysFw}, capacités %08X).".format(sdk.caps))
                    else if (!g.legacyProtocol) log("SDK officiel Epilogue : absent de ce firmware (rien à faire, l'appli fonctionne sans).")
                } catch (e: Exception) {
                    log("SDK officiel Epilogue : détection impossible (${e.message}).")
                }
            } catch (e: Exception) {
                log("GB Operator : ${e.message}")
                g.close()
                if (gbo === g) { gbo = null; readerKind = ReaderKind.NONE }
                _ui.update { it.copy(connected = false, deviceLabel = tr(R.string.no_reader_connected)) }
            }
        }
    }

    fun disconnect() {
        try { gbo?.close() } catch (_: Exception) {}
        gbo = null
        gbx?.close(); gbx = null
        try { chis?.close() } catch (_: Exception) {}
        chis = null
        readerKind = ReaderKind.NONE
        _ui.update { it.copy(connected = false, deviceLabel = tr(R.string.no_reader_connected), cart = null, cartOrigin = CartOrigin.UNKNOWN) }
    }

    // ------------------------------------------------------------------ opérations
    private fun runGbx(label: String, block: suspend (GbxCartRw) -> Unit) {
        val g = gbx ?: run { log("Connecte d'abord le lecteur."); return }
        if (_ui.value.busy) return
        g.cancelled = false
        g.onLog = { log(it) }
        g.onProgress = { d, t -> if (t > 0) _ui.update { it.copy(progress = d.toFloat() / t) } }
        _ui.update { it.copy(busy = true, busyLabel = label, progress = 0f) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                g.setMode(_ui.value.mode)
                block(g)
            } catch (e: Exception) {
                log("Erreur : ${e.message}")
            } finally {
                try { g.powerOff() } catch (_: Exception) {}
                _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f, games = library.list()) }
            }
        }
    }

    private fun runChis(label: String, block: suspend (ChisFlashBurner) -> Unit) {
        val c = chis ?: run { log("Connecte d'abord le lecteur."); return }
        if (_ui.value.busy) return
        c.cancelled = false
        c.onLog = { log(it) }
        c.onProgress = { d, t -> if (t > 0) _ui.update { it.copy(progress = d.toFloat() / t) } }
        _ui.update { it.copy(busy = true, busyLabel = label, progress = 0f) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                c.setMode(_ui.value.mode)
                block(c)
            } catch (e: Exception) {
                log("Erreur : ${e.message}")
            } finally {
                try { c.powerOff() } catch (_: Exception) {}
                _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f, games = library.list()) }
            }
        }
    }

    private fun runGbo(label: String, block: suspend (GbOperator) -> Unit) {
        val g = gbo ?: run { log("Connecte d'abord le lecteur."); return }
        if (_ui.value.busy) return
        g.onLog = { log(it) }
        g.onProgress = { d, t -> if (t > 0) _ui.update { it.copy(progress = d.toFloat() / t) } }
        _ui.update { it.copy(busy = true, busyLabel = label, progress = 0f) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                block(g)
            } catch (e: Exception) {
                log("Erreur : ${e.message}")
            } finally {
                _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f, games = library.list()) }
            }
        }
    }

    /** GB Operator : infos de la cartouche (3 essais : le lecteur répond parfois « vide »). GB/GBC et GBA (0.9.3). */
    private fun identifyCartGbo(g: GbOperator): CartInfo {
        var info: GbOperator.Info? = null
        for (attempt in 1..3) {
            info = g.readCartInfo()
            if (info?.present == true) break
            Thread.sleep(300)
        }
        val i = info ?: throw GbOperator.GboException("Aucune réponse du GB Operator.")
        if (!i.present) throw GbOperator.GboException(
            "Aucune cartouche détectée dans le GB Operator. Si une cartouche est bien insérée : contacts sales, " +
                "ou alimentation insuffisante (hub non alimenté, cartouche à vibreur)."
        )
        if (i.gba) return identifyCartGboGba(g, i)
        val basic = g.toCartInfo(i) ?: throw GbOperator.GboException("Réponse du GB Operator illisible (${GbOperator.hex(i.raw, 0, 20)}).")
        // Le lecteur ne renvoie que la 1re lettre du titre : on lit le début de la ROM pour le vrai en-tête.
        // Il n'est utilisé que s'il correspond à la cartouche (même somme globale annoncée), sinon on garde les infos de base.
        val ci = try {
            val start = g.readRomStart()
            val hdr = CartHeaders.parseDmg(start.copyOf(0x180))
            if (hdr.romChecksum == basic.romChecksum) hdr.copy(romSize = basic.romSize, saveSize = basic.saveSize)
            else {
                log("⚠ En-tête lu (%04X) ≠ cartouche (%04X) : titre non retenu.".format(hdr.romChecksum, basic.romChecksum))
                basic
            }
        } catch (e: Exception) {
            log("Titre complet non lu (${e.message}) : infos de base conservées.")
            basic
        }
        _ui.update { it.copy(cart = ci, cartOrigin = CartOrigin.UNKNOWN) }
        log("Cartouche : « ${ci.title.ifBlank { "?" }} »${if (ci.cgb) " (Game Boy Color)" else ""} — ${ci.mapperName}, ROM ${ci.romSize / 1024} Ko, save ${ci.saveSize / 1024} Ko.")
        return ci
    }

    // ------------------------------------------------------------------ GB Operator : GBA (0.9.3)

    /** Taille du jeu à envoyer au GB Operator : celle de la cartouche, sinon celle de la ROM déjà copiée. */
    private fun gboGameSize(info: CartInfo): Int {
        if (info.romSize > 0) return info.romSize
        val f = findRomByChecksum(info)
        if (f != null && f.length() in 1..0x4000000L) return f.length().toInt()
        throw GbOperator.GboException("Taille du jeu inconnue : fais d'abord « Backup de la ROM ».")
    }

    /** Lecture de la save via le GB Operator (GB/GBC ou GBA). */
    private fun gboReadSave(g: GbOperator, info: CartInfo): ByteArray =
        if (info.mode == CartMode.AGB) g.readSaveGba(g.reqCodeFor(info.gbaSave), gboGameSize(info), info.saveSize)
        else g.readSaveDmg(info.saveSize)

    /** Écriture brute de la save via le GB Operator (GB/GBC ou GBA) — passer par [writeSaveGboVerified]. */
    private fun gboWriteSave(g: GbOperator, info: CartInfo, data: ByteArray) =
        if (info.mode == CartMode.AGB) g.writeSaveGba(data, g.reqCodeFor(info.gbaSave), gboGameSize(info))
        else g.writeSaveDmg(data, info.romSize)

    /**
     * Cartouche GBA dans le GB Operator : signature du lecteur (taille du jeu, type et taille de save), puis début
     * de la ROM pour le titre et le code complets. Taille du jeu absente de la signature (fréquent) : base No-Intro.
     */
    private fun identifyCartGboGba(g: GbOperator, i: GbOperator.Info): CartInfo {
        if (g.legacyProtocol) throw GbOperator.GboException(GbOperator.GBA_OLD_FW)
        val sig = g.signatureOf(i)
        val basic = g.toGbaCartInfo(i) ?: throw GbOperator.GboException("Réponse du GB Operator illisible (${GbOperator.hex(i.raw, 0, 20)}).")
        if (sig.flashcart) log("ℹ Le GB Operator signale une cartouche réinscriptible (flashcart / repro).")
        if (sig.counterfeit) log("ℹ Le GB Operator signale une possible contrefaçon (information seulement).")
        if (sig.saveType != 0 && basic.gbaSave == GbaSave.NONE)
            log("⚠ Type de save inconnu de l'appli (code %02X) : la save ne sera ni lue ni écrite.".format(sig.saveType))
        var ci = try {
            val start = g.readRomStartGba()
            val hdr = CartHeaders.parseGba(start.copyOf(0x180), basic.romSize)
            if (hdr.romChecksum == basic.romChecksum) hdr.copy(saveSize = basic.saveSize, gbaSave = basic.gbaSave)
            else {
                log("⚠ En-tête lu (%04X) ≠ cartouche (%04X) : titre non retenu.".format(hdr.romChecksum, basic.romChecksum))
                basic
            }
        } catch (e: Exception) {
            log("Titre complet non lu (${e.message}) : infos de base conservées.")
            basic
        }
        if (ci.romSize <= 0) {
            val ref = BoxArt.referenceFor(ctx, ci.headerSha1, true)
            if (ref != null && ref.second > 0) ci = ci.copy(romSize = ref.second)
        }
        _ui.update { it.copy(cart = ci, cartOrigin = CartOrigin.UNKNOWN, gbaSave = ci.gbaSave) }
        val save = if (ci.gbaSave == GbaSave.NONE) "pas de save"
            else "save ${ci.gbaSave.label.substringBefore(' ')} " + if (ci.saveSize >= 1024) "${ci.saveSize / 1024} Ko" else "${ci.saveSize} o"
        val rom = if (ci.romSize > 0) "ROM ${ci.romSize / 1024} Ko" else "taille de ROM inconnue (détectée à la copie)"
        log("Cartouche GBA : « ${ci.title.ifBlank { "?" }} » (${ci.code.ifBlank { "?" }}) — $rom, $save.")
        return ci
    }

    /**
     * ROM GBA de taille inconnue (homebrew, jeu hors base) : 32 Mo sont lus, puis on garde la plus petite taille
     * (puissance de 2, ≥ 1 Mo) après laquelle la cartouche se répète ou renvoie le « bus ouvert » (adresse / 2).
     */
    private fun trimGbaRom(rom: ByteArray): ByteArray {
        var p = 0x100000
        while (p < rom.size) {
            val mirror = (0 until 0xC0).all { rom[p + it] == rom[it] }
            val openBus = (0 until 16).all { k ->
                val a = p + 2 * k
                val v = (a ushr 1) and 0xFFFF
                (rom[a].toInt() and 0xFF) == (v and 0xFF) && (rom[a + 1].toInt() and 0xFF) == (v ushr 8)
            }
            if (mirror || openBus) {
                log("Taille de la ROM détectée : ${p / 1024} Ko.")
                return rom.copyOf(p)
            }
            p *= 2
        }
        log("Taille de la ROM : 32 Mo (aucune répétition détectée).")
        return rom
    }

    /** Copie d'une ROM GBA via le GB Operator, vérifiée comme pour les autres lecteurs, sans bloquer les homebrews. */
    private fun dumpRomGbaToGbo(g: GbOperator, info: CartInfo): GameEntry {
        val known = info.romSize > 0
        val size = if (known) info.romSize else 0x2000000
        var rom = g.dumpRomGba(size, info.saveSize)
        if (!known) rom = trimGbaRom(rom)
        val announced = if (rom.size >= 0xC0) ((rom[0xBD].toInt() and 0xFF) shl 8) or (rom[0xAC].toInt() and 0xFF) else -1
        if (announced != info.romChecksum) {
            File(library.romsDir.parentFile, "gbo_lecture_suspecte.bin").writeBytes(rom)
            throw GbOperator.GboException(
                "Copie REFUSÉE : l'en-tête copié (%04X) ne correspond pas à la cartouche (%04X) — lecture décalée ? ".format(announced, info.romChecksum) +
                    "Copie brute gardée à part (gbo_lecture_suspecte.bin) pour analyse."
            )
        }
        val len = rom.size
        verifyDump(rom, true) { g.dumpRomGba(size, info.saveSize).let { if (it.size > len) it.copyOf(len) else it } }
        val header = CartHeaders.parseGba(rom.copyOf(0x180), rom.size)
        if (!header.headerOk) log("⚠ En-tête non standard : la ROM est gardée quand même.")
        val t = CartHeaders.detectGbaSave(rom)
        if (t != GbaSave.NONE && t != info.gbaSave)
            log("ℹ La ROM annonce « ${t.label} », le GB Operator « ${info.gbaSave.label} » : c'est le lecteur qui est suivi.")
        val file = File(romTarget("gba"), "${header.fileBase}.gba")
        file.writeBytes(rom)
        val ci = header.copy(saveSize = info.saveSize, gbaSave = info.gbaSave)
        _ui.update { it.copy(cart = ci, gbaSave = ci.gbaSave) }
        log("ROM enregistrée : ${file.name}")
        return GameEntry(file.nameWithoutExtension, file, library.saveFile(file))
    }

    /**
     * Copie de la ROM via le GB Operator, VÉRIFIÉE, sans bloquer les homebrews :
     *  1) l'en-tête copié doit porter la même somme globale « annoncée » que celle lue par le lecteur
     *     (prouve que la copie est bien alignée sur la cartouche) ;
     *  2) si la somme globale RECALCULÉE est juste : copie validée ;
     *  3) sinon (fréquent sur les homebrews : la console ne la vérifie jamais), la ROM est relue une
     *     2e fois et doit être identique octet pour octet — sinon rien n'est ajouté à la bibliothèque.
     */
    private fun dumpRomToGbo(g: GbOperator, info: CartInfo): GameEntry {
        if (info.mode == CartMode.AGB) return dumpRomGbaToGbo(g, info)
        val rom = g.dumpRom(info.romSize)
        val announced = ((rom[0x14E].toInt() and 0xFF) shl 8) or (rom[0x14F].toInt() and 0xFF)
        val header = CartHeaders.parseDmg(rom.copyOf(0x180))
        if (announced != info.romChecksum) {
            File(library.romsDir.parentFile, "gbo_lecture_suspecte.bin").writeBytes(rom)
            throw GbOperator.GboException(
                "Copie REFUSÉE : l'en-tête copié (%04X) ne correspond pas à la cartouche (%04X) — lecture décalée ? ".format(announced, info.romChecksum) +
                    "Copie brute gardée à part (gbo_lecture_suspecte.bin) pour analyse."
            )
        }
        verifyDump(rom, false) { g.dumpRom(info.romSize) }
        if (!header.headerOk) log("⚠ En-tête non standard (logo / somme d'en-tête) : la ROM est gardée quand même.")
        val file = File(romTarget(header.romExtension), "${header.fileBase}.${header.romExtension}")
        file.writeBytes(rom)
        _ui.update { it.copy(cart = header) }
        log("ROM enregistrée : ${file.name}")
        return GameEntry(file.nameWithoutExtension, file, library.saveFile(file))
    }

    /** Sauvegarde via le GB Operator (GB/GBC/GBA). Rattachée à la ROM de la bibliothèque si elle y est déjà. */
    private fun backupSaveGbo(g: GbOperator, info: CartInfo) {
        if (info.saveSize <= 0) throw GbOperator.GboException("Cette cartouche n'a pas de sauvegarde.")
        val data = gboReadSave(g, info)
        val rom = findRomByChecksum(info)
        val target = rom?.let { library.saveFile(it) } ?: File(library.savesDir, "GBOperator_%04X.srm".format(info.romChecksum))
        library.backupSave(target)
        target.writeBytes(data)
        log("Sauvegarde lue (${data.size} o) → ${target.name}" + if (rom == null) " (fais d'abord « Backup de la ROM » pour la rattacher au jeu)" else "")
    }

    /** Route vers GBxCart ou ChisFlash selon le lecteur branché. */
    private fun run(label: String, block: suspend (GbxCartRw) -> Unit) {
        when (readerKind) {
            ReaderKind.GBX -> runGbx(label, block)
            ReaderKind.CHIS -> log("Cette action GBxCart seule n'est pas routée — utilise les wrappers Chis.")
            ReaderKind.GBO -> log("Pas encore disponible avec le GB Operator.")
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    /** GBA : si la ROM est déjà dans la bibliothèque, on en déduit le type de save (SRAM / Flash / EEPROM). */
    private fun withAutoGbaSave(info: CartInfo): CartInfo {
        if (info.mode != CartMode.AGB) return info
        return try {
            val f = findRomInLibrary(info) ?: return info
            val t = CartHeaders.detectGbaSave(f.readBytes())
            if (t == GbaSave.NONE) info
            else {
                log("Type de sauvegarde détecté automatiquement : ${t.label}")
                info.copy(gbaSave = t, saveSize = t.size)
            }
        } catch (_: Exception) { info }
    }

    private fun identifyCartGbx(g: GbxCartRw): CartInfo {
        val info = withAutoGbaSave(g.readHeader())
        if (!info.headerOk) log("⚠ En-tête invalide : cartouche mal insérée, sale ou mauvais mode ?")
        _ui.update {
            // Autre cartouche (ou en-tête illisible) : le test « officielle » n'est plus valable
            val sameCart = info.headerOk && it.cart?.headerSha1 == info.headerSha1
            val base = if (sameCart) it else it.copy(cartOrigin = CartOrigin.UNKNOWN)
            if (info.mode == CartMode.AGB && info.gbaSave != GbaSave.NONE)
                base.copy(cart = info, gbaSave = info.gbaSave)
            else
                base.copy(cart = info)
        }
        return info
    }

    private fun identifyCartChis(c: ChisFlashBurner): CartInfo {
        val info = withAutoGbaSave(c.readHeader())
        if (!info.headerOk) log("⚠ En-tête invalide : cartouche mal insérée, sale ou mauvais mode ?")
        _ui.update {
            // Autre cartouche (ou en-tête illisible) : le test « officielle » n'est plus valable
            val sameCart = info.headerOk && it.cart?.headerSha1 == info.headerSha1
            val base = if (sameCart) it else it.copy(cartOrigin = CartOrigin.UNKNOWN)
            if (info.mode == CartMode.AGB && info.gbaSave != GbaSave.NONE)
                base.copy(cart = info, gbaSave = info.gbaSave)
            else
                base.copy(cart = info)
        }
        return info
    }

    /**
     * Test de la cartouche : puce flash ? + en-tête strictement conforme ?
     * Le résultat n'est qu'indicatif (voir « À propos ») : une contrefaçon sans puce flash avec un en-tête
     * copié à l'identique ne peut pas être distinguée électriquement d'une vraie cartouche.
     */
    private fun probeOfficial(info: CartInfo, test: () -> Boolean?) {
        _ui.update { it.copy(busyLabel = tr(R.string.busy_flash_test)) }
        val flash = try { test() } catch (e: Exception) { log("Test de la puce flash impossible : ${e.message}"); null }
        val origin = when {
            flash == null -> CartOrigin.UNKNOWN
            flash -> CartOrigin.FLASH
            info.strictHeaderOk -> CartOrigin.OFFICIAL
            else -> CartOrigin.MAYBE_OFFICIAL
        }
        _ui.update { it.copy(cartOrigin = origin) }
        when (origin) {
            CartOrigin.OFFICIAL -> log("Aucune puce flash + en-tête Nintendo conforme : cartouche officielle (test indicatif).")
            CartOrigin.MAYBE_OFFICIAL -> log("Aucune puce flash, mais en-tête non conforme : cartouche peut-être officielle.")
            CartOrigin.FLASH -> log("Puce flash présente : cartouche réinscriptible.")
            CartOrigin.UNKNOWN -> log("Test de la cartouche non concluant (lecture instable ou pas de cartouche).")
        }
    }

    private fun probeOfficialGbx(g: GbxCartRw, info: CartInfo) {
        // [GB Flash Player] Firmware ancien (L1…L11) : le test de puce flash y est instable (octets parasites,
        // blocs non reçus) et ne donne que des messages trompeurs -> on ne le lance pas.
        if (g.isOldFirmware) {
            _ui.update { it.copy(cartOrigin = CartOrigin.UNKNOWN) }
            log("Test « cartouche officielle » indisponible avec ce firmware (mise à jour du GBxCart conseillée via FlashGBX).")
            return
        }
        probeOfficial(info) {
            FlashEngine(g, FlashProfiles.forMode(ctx, _ui.value.mode)).also { it.onLog = { m -> log(m) } }.hasFlashChip()
        }
    }

    private fun probeOfficialChis(c: ChisFlashBurner, info: CartInfo) = probeOfficial(info) { c.hasFlashChip() }

    /** Compat ancien nom. */
    private fun identifyCart(g: GbxCartRw): CartInfo = identifyCartGbx(g)

    fun identify() {
        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_identify)) { g ->
                val info = identifyCartGbx(g)
                log("Cartouche : ${info.title.ifBlank { "(sans titre)" }} — ${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko.")
                probeOfficialGbx(g, info)
            }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_identify)) { c ->
                val info = identifyCartChis(c)
                log("Cartouche : ${info.title.ifBlank { "(sans titre)" }} — ${info.mapperName}, ROM ${info.romSize / 1024} Ko, save ${info.saveSize / 1024} Ko.")
                probeOfficialChis(c, info)
            }
            ReaderKind.GBO -> runGbo(tr(R.string.busy_identify)) { g -> identifyCartGbo(g) }
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    /**
     * Vérification d'une copie de ROM, pour TOUS les lecteurs, sans bloquer homebrews / hacks / flashcarts :
     *  1) jeu présent dans la base No-Intro (empreinte d'en-tête) : CRC32 de la ROM complète comparé à la référence ;
     *  2) sinon, Game Boy : somme de contrôle globale de l'en-tête (souvent fausse sur les homebrews) ;
     *  3) si le contrôle échoue : SECONDE LECTURE complète ; identique octet pour octet = copie fiable (version
     *     modifiée, homebrew…) ; différente = contact instable -> copie REFUSÉE, rien dans la bibliothèque.
     *  GBA hors base : aucun contrôle possible sans relire 2 fois (trop long) -> acceptée avec un avertissement.
     */
    private fun verifyDump(rom: ByteArray, gba: Boolean, reread: () -> ByteArray): ByteArray {
        val sha = BoxArt.headerSha1Of(rom)
        val ref = BoxArt.referenceFor(ctx, sha, gba)
        var check: String? = null       // null = rien à vérifier
        var ok = true
        if (ref != null && rom.size >= ref.second) {
            val crc = java.util.zip.CRC32().apply { update(rom, 0, ref.second) }.value
            ok = crc == ref.first
            check = if (ok) "CRC32 %08X conforme à la base No-Intro ✓".format(crc)
            else "CRC32 %08X ≠ référence No-Intro %08X".format(crc, ref.first)
        } else if (!gba && rom.size > 0x14F) {
            var sum = 0
            for (k in rom.indices) if (k != 0x14E && k != 0x14F) sum = (sum + (rom[k].toInt() and 0xFF)) and 0xFFFF
            val announced = ((rom[0x14E].toInt() and 0xFF) shl 8) or (rom[0x14F].toInt() and 0xFF)
            ok = sum == announced
            check = if (ok) "Somme globale %04X vérifiée ✓".format(sum)
            else "Somme globale %04X ≠ %04X (fréquent sur les homebrews)".format(sum, announced)
        }
        if (check == null) {
            log("Jeu absent de la base : copie non vérifiable (GBA), gardée telle quelle.")
            return rom
        }
        log(check)
        if (ok) return rom
        log("Seconde lecture complète de contrôle…")
        val second = reread()
        if (!second.contentEquals(rom)) {
            File(library.romsDir.parentFile, "lecture_suspecte.bin").writeBytes(rom)
            throw Exception(
                "Copie REFUSÉE : les deux lectures diffèrent (contact instable, cartouche sale, ou firmware du lecteur " +
                        "à mettre à jour). Rien n'a été ajouté à la bibliothèque."
            )
        }
        log("Les deux lectures sont identiques ✓ : copie fiable (version modifiée, hack ou homebrew).")
        return rom
    }

    private fun dumpRomTo(g: GbxCartRw, info: CartInfo): GameEntry {
        log("Lecture de la ROM (${info.romSize / 1024} Ko)…")
        val rom = verifyDump(g.dumpRom(info), info.mode == CartMode.AGB) { g.dumpRom(info) }
        val file = File(romTarget(info.romExtension), "${info.fileBase}.${info.romExtension}")
        file.writeBytes(rom)
        log("ROM enregistrée : ${file.name}")
        if (info.mode == CartMode.AGB) {
            val t = CartHeaders.detectGbaSave(rom)
            log("Type de sauvegarde détecté : ${t.label}")
            _ui.update { it.copy(gbaSave = t) }
        }
        return GameEntry(file.nameWithoutExtension, file, library.saveFile(file))
    }

    private fun dumpRomToChis(c: ChisFlashBurner, info: CartInfo): GameEntry {
        log("Lecture de la ROM (${info.romSize / 1024} Ko)…")
        val rom = verifyDump(c.dumpRom(info), info.mode == CartMode.AGB) { c.dumpRom(info) }
        val file = File(romTarget(info.romExtension), "${info.fileBase}.${info.romExtension}")
        file.writeBytes(rom)
        log("ROM enregistrée : ${file.name}")
        if (info.mode == CartMode.AGB) {
            val t = CartHeaders.detectGbaSave(rom)
            log("Type de sauvegarde détecté : ${t.label}")
            _ui.update { s ->
                s.copy(
                    gbaSave = t,
                    cart = s.cart?.copy(gbaSave = t, saveSize = if (t != GbaSave.NONE) t.size else 0)
                )
            }
            if (t == GbaSave.EEPROM) {
                log("⚠ Save EEPROM détectée (souvent jeux officiels).")
                log("Backup de la save impossible : protocole EEPROM non supporté par le ChisFlash Burner.")
                log("Écriture (flashage) de la save impossible : protocole EEPROM non supporté.")
            }
        }
        return GameEntry(file.nameWithoutExtension, file, library.saveFile(file))
    }

    fun dumpRom() {
        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_read_rom)) { g -> dumpRomTo(g, identifyCartGbx(g)) }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_read_rom)) { c -> dumpRomToChis(c, identifyCartChis(c)) }
            ReaderKind.GBO -> runGbo(tr(R.string.busy_read_rom)) { g -> dumpRomToGbo(g, identifyCartGbo(g)) }
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    private fun saveTypeFor(info: CartInfo): GbaSave {
        if (info.mode != CartMode.AGB) return GbaSave.NONE
        val ui = _ui.value.gbaSave
        // La detection ROM (EEPROM/Flash) dans l'UI prime sur un defaut SRAM du header
        if (ui == GbaSave.EEPROM || ui == GbaSave.FLASH64 || ui == GbaSave.FLASH128) return ui
        if (info.gbaSave != GbaSave.NONE && info.gbaSave != GbaSave.SRAM) return info.gbaSave
        if (ui != GbaSave.NONE) return ui
        return info.gbaSave
    }

    /** True seulement si on peut réellement lire la save (pas EEPROM). */
    private fun hasSave(info: CartInfo): Boolean {
        if (readerKind == ReaderKind.GBO) return info.saveSize > 0   // GB Operator : EEPROM GBA lue aussi (0.9.3)
        if (info.mode == CartMode.AGB) {
            val st = saveTypeFor(info)
            return st.readable && st != GbaSave.NONE
        }
        return info.saveSize > 0
    }

    /** True si on peut écrire la save (pas EEPROM). */
    private fun canWriteSave(info: CartInfo): Boolean {
        if (readerKind == ReaderKind.GBO) return info.saveSize > 0
        if (info.mode == CartMode.AGB) {
            val st = saveTypeFor(info)
            return st.writable && st != GbaSave.NONE
        }
        return info.saveSize > 0
    }

    /**
     * ROM de la bibliothèque correspondant à la cartouche (fiable même sans titre) :
     * GB/GBC = même taille + même somme globale ; GBA = même somme d'en-tête + même code jeu (+ même taille si connue).
     */
    private fun findRomByChecksum(info: CartInfo): File? {
        if (info.mode == CartMode.AGB) return library.romFiles().firstOrNull { f ->
            f.isFile && f.extension.equals("gba", true) && f.length() >= 0xC0 &&
                (info.romSize <= 0 || f.length() == info.romSize.toLong()) && run {
                val b = ByteArray(0xC0)
                f.inputStream().use { input -> var n = 0; while (n < b.size) { val r = input.read(b, n, b.size - n); if (r <= 0) break; n += r } }
                val code = String(b, 0xAC, 4, Charsets.US_ASCII)
                ((((b[0xBD].toInt() and 0xFF) shl 8) or (b[0xAC].toInt() and 0xFF)) == info.romChecksum) &&
                    info.code.isNotEmpty() && code.startsWith(info.code)
            }
        }
        return library.romFiles().firstOrNull { f ->
            f.isFile && f.extension.lowercase() in setOf("gb", "gbc") && f.length() == info.romSize.toLong() && run {
                val b = f.readBytes()
                b.size > 0x14F && (((b[0x14E].toInt() and 0xFF) shl 8) or (b[0x14F].toInt() and 0xFF)) == info.romChecksum
            }
        }
    }

    /** Cherche une ROM déjà présente (même fileBase, ou même titre + extension de la même console : .gb et .gbc
     *  comptent ensemble, voir Library.readExtsFor). */
    private fun findRomInLibrary(info: CartInfo): File? {
        val exact = File(library.romDirFor(info.romExtension), "${info.fileBase}.${info.romExtension}")
        if (exact.isFile && exact.length() > 0) return exact
        val base = info.fileBase
        val sameConsole = Library.readExtsFor(info.romExtension)
        return library.romFiles().firstOrNull { f ->
            f.isFile && f.extension.lowercase() in sameConsole &&
                    (f.nameWithoutExtension == base ||
                            f.nameWithoutExtension.startsWith(info.title.replace(' ', '_').take(12), ignoreCase = true))
        }
    }

    private fun backupSaveTo(g: GbxCartRw, info: CartInfo, rom: File?) {
        val st = saveTypeFor(info)
        if (info.mode == CartMode.AGB && !st.readable) {
            throw GbxException("Lecture « ${st.label} » pas encore disponible.")
        }
        val data = g.readSave(info, st)
        val target = rom?.let { library.saveFile(it) } ?: File(library.savesDir, "${info.fileBase}.srm")
        library.backupSave(target)
        target.writeBytes(data)
        log("Sauvegarde lue (${data.size} o) → ${target.name}")
    }

    /**
     * Flash d'une ROM de la bibliothèque sur une cartouche flashable.
     * Détection automatique du profil (Flash ID) parmi les ~150 profils FlashGBX intégrés,
     * puis chip-erase + programmation (même logique que le logiciel PC).
     */
    fun flashRom(entry: GameEntry) {
        val expectGba = entry.rom.extension.equals("gba", true)
        val modeIsGba = _ui.value.mode == CartMode.AGB
        if (expectGba != modeIsGba) {
            log("« ${entry.rom.name} » ne correspond pas au type de cartouche choisi (${_ui.value.mode.label}).")
            return
        }
        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_flash_rom)) { g ->
                val data = entry.rom.readBytes()
                if (data.isEmpty()) throw GbxException("ROM vide : ${entry.rom.name}")
                log("Flash de ${entry.rom.name} (${data.size / 1024} Ko)…")
                flashRomToCart(g, data)
                log("ROM flashée ✓")
                _ui.update { it.copy(busyLabel = tr(R.string.busy_detect_cart), progress = -1f, cart = null, cartOrigin = CartOrigin.FLASH) }
                try {
                    g.setMode(_ui.value.mode)
                    identifyCartGbx(g)
                } catch (e: Exception) {
                    log("Nouvelle détection impossible : ${e.message}")
                }
            }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_flash_rom)) { c ->
                val data = entry.rom.readBytes()
                if (data.isEmpty()) throw ChisFlashBurner.ChisException("ROM vide : ${entry.rom.name}")
                log("Flash de ${entry.rom.name} (${data.size / 1024} Ko) via ChisFlash Burner…")
                c.flashRom(data)
                log("ROM flashée ✓")
                _ui.update { it.copy(busyLabel = tr(R.string.busy_detect_cart), progress = -1f, cart = null, cartOrigin = CartOrigin.FLASH) }
                try {
                    c.setMode(_ui.value.mode)
                    identifyCartChis(c)
                } catch (e: Exception) {
                    log("Nouvelle détection impossible : ${e.message}")
                }
            }
            ReaderKind.GBO -> log("Pas encore disponible avec le GB Operator.")
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    /**
     * Protocole flash issu de FlashGBX (PC) : profils fc_*.json, détection Flash ID,
     * effacement puce + single_write. Fonctionne pour Game Boy et Game Boy Advance.
     */
    private fun flashRomToCart(g: GbxCartRw, rom: ByteArray) {
        val mode = _ui.value.mode
        val profiles = FlashProfiles.forMode(ctx, mode)
        if (profiles.isEmpty()) {
            throw GbxException("Aucun profil de cartouche flash trouvé dans l'application.")
        }
        log("${profiles.size} profils flash chargés pour ${mode.label}.")
        val engine = FlashEngine(g, profiles).also {
            it.onLog = { msg -> log(msg) }
            it.onPhase = { label, p -> _ui.update { s -> s.copy(busyLabel = label, progress = p) } }
            it.onProgress = { done, total ->
                _ui.update { s ->
                    s.copy(progress = if (total > 0) done.toFloat() / total else 0f)
                }
            }
        }
        engine.flash(rom)
    }

    fun backupSave() {
        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_read_save)) { g ->
                val info = identifyCartGbx(g)
                backupSaveTo(g, info, findRomInLibrary(info))
            }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_read_save)) { c ->
                val info = identifyCartChis(c)
                val st = saveTypeFor(info)
                if (info.mode == CartMode.AGB && !st.readable) {
                    if (st == GbaSave.EEPROM) {
                        throw ChisFlashBurner.ChisException(
                            "Backup impossible de la save : cette cartouche utilise de l'EEPROM (non supportée par le ChisFlash Burner)."
                        )
                    }
                    throw ChisFlashBurner.ChisException("Lecture « ${st.label} » pas encore disponible.")
                }
                val data = c.readSave(info, st)
                val rom = findRomInLibrary(info)
                val target = rom?.let { library.saveFile(it) } ?: File(library.savesDir, "${info.fileBase}.srm")
                library.backupSave(target)
                target.writeBytes(data)
                log("Sauvegarde lue (${data.size} o) → ${target.name}")
            }
            ReaderKind.GBO -> runGbo(tr(R.string.busy_read_save)) { g -> backupSaveGbo(g, identifyCartGbo(g)) }
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    fun restoreSave(entry: GameEntry? = null) {
        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_write_save)) { g ->
                val info = identifyCartGbx(g)
                val file = entry?.save ?: findRomInLibrary(info)?.let { library.saveFile(it) }
                ?: File(library.savesDir, "${info.fileBase}.srm")
                if (!file.exists()) throw GbxException("Aucune sauvegarde « ${file.name} » dans la bibliothèque.")
                val current = g.readSave(info, saveTypeFor(info))
                File(library.savesDir, "anciennes").mkdirs()
                File(library.savesDir, "anciennes/cartouche_${info.fileBase}_${System.currentTimeMillis()}.srm").writeBytes(current)
                g.writeSave(info, file.readBytes(), saveTypeFor(info))
                log("Sauvegarde écrite dans la cartouche (${file.length()} o). L'ancienne a été conservée.")
            }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_write_save)) { c ->
                val info = identifyCartChis(c)
                val st = saveTypeFor(info)
                if (info.mode == CartMode.AGB && !st.writable) {
                    if (st == GbaSave.EEPROM) {
                        throw ChisFlashBurner.ChisException(
                            "Écriture (flashage) de la save impossible : cette cartouche utilise de l'EEPROM (non supportée par le ChisFlash Burner)."
                        )
                    }
                    throw ChisFlashBurner.ChisException("Écriture « ${st.label} » pas encore disponible.")
                }
                val file = entry?.save ?: findRomInLibrary(info)?.let { library.saveFile(it) }
                ?: File(library.savesDir, "${info.fileBase}.srm")
                if (!file.exists()) throw ChisFlashBurner.ChisException("Aucune sauvegarde « ${file.name} » dans la bibliothèque.")
                try {
                    val current = c.readSave(info, saveTypeFor(info))
                    File(library.savesDir, "anciennes").mkdirs()
                    File(library.savesDir, "anciennes/cartouche_${info.fileBase}_${System.currentTimeMillis()}.srm").writeBytes(current)
                } catch (_: Exception) { /* pas grave si lecture échoue avant écriture */ }
                c.writeSave(info, file.readBytes(), saveTypeFor(info))
                log("Sauvegarde écrite dans la cartouche (${file.length()} o).")
            }
            ReaderKind.GBO -> runGbo(tr(R.string.busy_write_save)) { g ->
                val info = identifyCartGbo(g)
                val file = entry?.save ?: findRomByChecksum(info)?.let { library.saveFile(it) }
                ?: File(library.savesDir, "GBOperator_%04X.srm".format(info.romChecksum))
                if (!file.exists()) throw GbOperator.GboException("Aucune sauvegarde « ${file.name} » dans la bibliothèque.")
                writeSaveGboVerified(g, info, file.readBytes())
            }
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    /**
     * [GB Flash Player] Écrit une save via le GB Operator : la save actuelle de la cartouche est d'abord
     * conservée (saves/anciennes), puis écriture, puis RELECTURE et comparaison octet par octet.
     */
    private fun writeSaveGboVerified(g: GbOperator, info: CartInfo, data: ByteArray) {
        if (info.saveSize <= 0) throw GbOperator.GboException("Cette cartouche n'a pas de sauvegarde.")
        if (data.size < info.saveSize) throw GbOperator.GboException(
            "La save (${data.size} o) est plus petite que la mémoire de la cartouche (${info.saveSize} o) : écriture annulée."
        )
        val payload = data.copyOf(info.saveSize)   // .srm d'émulateur parfois plus long (horloge en fin de fichier)
        try {
            val current = gboReadSave(g, info)
            File(library.savesDir, "anciennes").mkdirs()
            File(library.savesDir, "anciennes/cartouche_${info.fileBase}_${System.currentTimeMillis()}.srm").writeBytes(current)
        } catch (e: Exception) {
            throw GbOperator.GboException("Lecture de la save actuelle impossible (${e.message}) : écriture annulée par sécurité.")
        }
        gboWriteSave(g, info, payload)
        val back = gboReadSave(g, info)
        if (!back.contentEquals(payload)) throw GbOperator.GboException(
            "Vérification ÉCHOUÉE : la save relue ne correspond pas à celle écrite. L'ancienne save est conservée dans saves/anciennes."
        )
        log("Sauvegarde écrite dans la cartouche et vérifiée ✓ (${payload.size} o). L'ancienne a été conservée.")
    }

    fun dismissMemTestResult() { _ui.update { it.copy(memTestResult = null) } }

    fun setAdvancedTools(on: Boolean) {
        prefs.advancedTools = on
        _ui.update { it.copy(advancedTools = on) }
    }

    fun dismissShare() { _ui.update { it.copy(shareRequest = null) } }

    /**
     * [GB Flash Player] Test de la mémoire de sauvegarde (SRAM / FRAM) : sauvegarde de sécurité dans un fichier,
     * motifs écrits / relus, puis remise en place et vérification de la save d'origine. GBxCart et ChisFlash.
     */
    fun testSaveMemory() {
        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_memtest)) { g ->
                val info = identifyCartGbx(g)
                val st = saveTypeFor(info)
                g.onProgress = null
                runMemTest(info, { g.readSave(info, st) }, { g.writeSave(info, it, st) })
            }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_memtest)) { c ->
                val info = identifyCartChis(c)
                val st = saveTypeFor(info)
                c.onProgress = null
                runMemTest(info, { c.readSave(info, st) }, { c.writeSave(info, it, st) })
            }
            ReaderKind.GBO -> runGbo(tr(R.string.busy_memtest)) { g ->
                val info = identifyCartGbo(g)
                g.onProgress = null
                runMemTest(info, { gboReadSave(g, info) }, { gboWriteSave(g, info, it) })
            }
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
    }

    private fun runMemTest(info: CartInfo, read: () -> ByteArray, write: (ByteArray) -> Unit) {
        if (info.mode == CartMode.AGB) {
            val st = saveTypeFor(info)
            if (st != GbaSave.SRAM && st != GbaSave.SRAM64) {
                throw IllegalStateException(
                    "Test réservé aux saves de type SRAM / FRAM (cette cartouche : ${st.label}). " +
                        "Les saves Flash s'usent à chaque écriture : on ne les teste pas."
                )
            }
        } else if (info.saveSize <= 0) {
            throw IllegalStateException("Cette cartouche n'a pas de mémoire de sauvegarde à tester.")
        }
        log("=== Test de la mémoire de sauvegarde ===")
        // 1. Sauvegarde de sécurité
        val original = read()
        if (original.isEmpty()) throw IllegalStateException("Lecture de la save impossible : test annulé (rien n'a été écrit).")
        val dir = File(library.savesDir, "anciennes").apply { mkdirs() }
        val safety = File(dir, "avant_test_memoire_${info.fileBase}_${System.currentTimeMillis()}.srm")
        safety.writeBytes(original)
        log("Sauvegarde de sécurité : ${safety.name} (${original.size} o)")
        // 2-4. Motifs, puis remise en place
        val test = SaveMemoryTest(
            size = original.size,
            nibbleOnly = info.mode != CartMode.AGB && info.mbc == Mbc.MBC2,
            read = read,
            write = write,
            log = { log(it) },
            step = { d, t -> _ui.update { it.copy(progress = d.toFloat() / t) } },
        )
        val r = test.run(original)
        r.summary.lines().forEach { log(it) }
        if (!r.restoreOk) log("Fichier de la sauvegarde d'origine : saves/anciennes/${safety.name}")
        _ui.update { it.copy(memTestResult = r.summary) }
    }

    // Save lue depuis la cartouche en attente du choix utilisateur (conflit)
    private var pendingCartSave: ByteArray? = null
    private var pendingRomForPlay: File? = null

    /**
     * « Jouer depuis la cartouche » :
     *  - ROM déjà en bibliothèque → on lit seulement la save (rapide)
     *  - sinon → dump ROM + save
     *  - si une save locale existe déjà → dialogue de conflit (cartouche vs émulateur)
     */
    fun playFromCartridge() {
        var romToLaunch: File? = null
        var waitConflict = false

        fun handlePlay(
            info: CartInfo,
            romFile: File,
            readSave: () -> ByteArray,
        ) {
            if (hasSave(info)) {
                try {
                    val st = saveTypeFor(info)
                    log("Lecture de la sauvegarde (${if (info.mode == CartMode.AGB) st.label else info.mapperName + ", " + (info.saveSize / 1024) + " Ko"})…")
                    val cartData = readSave()
                    val localSave = library.saveFile(romFile)
                    if (localSave.exists() && localSave.length() > 0) {
                        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
                        val conflict = SaveConflict(
                            romName = romFile.nameWithoutExtension,
                            localSize = localSave.length(),
                            cartSize = cartData.size,
                            localDate = fmt.format(Date(localSave.lastModified())),
                        )
                        pendingCartSave = cartData
                        pendingRomForPlay = romFile
                        _ui.update { it.copy(saveConflict = conflict) }
                        waitConflict = true
                        log("Save locale trouvée (${localSave.length()} o, ${conflict.localDate}) — choix requis.")
                        return
                    }
                    localSave.writeBytes(cartData)
                    log("Sauvegarde cartouche enregistrée (${cartData.size} o).")
                } catch (e: Exception) {
                    log("Sauvegarde non lue : ${e.message}")
                }
            } else {
                log("Pas de sauvegarde sur cette cartouche.")
            }
            romToLaunch = romFile
        }

        when (readerKind) {
            ReaderKind.GBX -> runGbx(tr(R.string.busy_prepare_game)) { g ->
                val info = identifyCartGbx(g)
                val existing = findRomInLibrary(info)
                val romFile: File
                if (existing != null) {
                    log("ROM déjà en bibliothèque (${existing.name}) — dump ROM sauté.")
                    romFile = existing
                } else {
                    log("ROM absente de la bibliothèque — lecture complète…")
                    romFile = dumpRomTo(g, info).rom
                }
                handlePlay(info, romFile) { g.readSave(info, saveTypeFor(info)) }
            }
            ReaderKind.CHIS -> runChis(tr(R.string.busy_prepare_game)) { c ->
                val info = identifyCartChis(c)
                val existing = findRomInLibrary(info)
                val romFile: File
                if (existing != null) {
                    log("ROM déjà en bibliothèque (${existing.name}) — dump ROM sauté.")
                    romFile = existing
                } else {
                    log("ROM absente de la bibliothèque — lecture complète…")
                    romFile = dumpRomToChis(c, info).rom
                }
                handlePlay(info, romFile) { c.readSave(info, saveTypeFor(info)) }
            }
            ReaderKind.GBO -> runGbo(tr(R.string.busy_prepare_game)) { g ->
                val info = identifyCartGbo(g)
                // Recherche par somme globale + taille : le titre renvoyé par le GB Operator peut être incomplet
                val existing = findRomByChecksum(info)
                val romFile: File
                if (existing != null) {
                    log("ROM déjà en bibliothèque (${existing.name}) — dump ROM sauté.")
                    romFile = existing
                } else {
                    log("ROM absente de la bibliothèque — lecture complète…")
                    romFile = dumpRomToGbo(g, info).rom
                }
                handlePlay(info, romFile) { gboReadSave(g, info) }
            }
            ReaderKind.NONE -> log("Connecte d'abord le lecteur.")
        }
        viewModelScope.launch {
            ui.first { !it.busy && it.busyLabel.isEmpty() }
            if (!waitConflict) romToLaunch?.let { _launchEmulator.tryEmit(it) }
        }
    }

    /** Utiliser la save de la cartouche (écrase la locale après backup). */
    fun resolveConflictUseCart() {
        val data = pendingCartSave
        val rom = pendingRomForPlay
        clearConflict()
        if (data == null || rom == null) return
        viewModelScope.launch(Dispatchers.IO) {
            val target = library.saveFile(rom)
            library.backupSave(target)
            target.writeBytes(data)
            log("Save cartouche appliquée (${data.size} o). Ancienne locale conservée dans saves/anciennes/.")
            _launchEmulator.tryEmit(rom)
        }
    }

    /** Garder la save locale (partie émulateur) — on lance sans écraser. */
    fun resolveConflictKeepLocal() {
        val rom = pendingRomForPlay
        clearConflict()
        log("Save locale conservée — lancement de l'émulateur.")
        rom?.let { viewModelScope.launch { _launchEmulator.tryEmit(it) } }
    }

    fun dismissConflict() {
        clearConflict()
        log("Lancement annulé.")
    }

    private fun clearConflict() {
        pendingCartSave = null
        pendingRomForPlay = null
        _ui.update { it.copy(saveConflict = null) }
    }

    // ------------------------------------------------------------------ bibliothèque
    /** Dossier où enregistrer une ROM (lue sur la cartouche ou importée) : celui choisi pour sa console. */
    private fun romTarget(ext: String): File {
        val dir = library.romWriteDirFor(ext)
        if (library.customRomDir(ext) != null && dir == library.romsDir)
            log("⚠ Dossier des ROM .$ext choisi en lecture seule ou introuvable : ROM enregistrée dans le dossier de l'appli " +
                "(visible après « Réinitialiser » dans Paramètres → Dossiers des ROM).")
        return dir
    }

    fun importRom(uri: Uri, displayName: String) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val ext = displayName.substringAfterLast('.', "gb").lowercase()
            if (ext !in setOf("gb", "gbc", "gba")) { log("Format non pris en charge : .$ext"); return@launch }
            val dest = File(romTarget(ext), displayName.substringBeforeLast('.') + "." + ext)
            ctx.contentResolver.openInputStream(uri)!!.use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
            log("ROM importée : ${dest.name}")
        } catch (e: Exception) { log("Import impossible : ${e.message}") }
        refreshLibrary()
    }

    // ------------------------------------------------------------------ multi-saves par jeu
    /** Importe un fichier de save (.sav/.srm…) et l'attribue au jeu [entry] : elle devient sa save active. */
    fun importSaveFor(entry: GameEntry, uri: Uri, displayName: String) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val data = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            if (data.isEmpty()) { log("Save vide : import ignoré."); return@launch }
            val f = library.addSave(entry.rom, displayName, data)
            log("Save importée pour « ${entry.name} » : ${f.nameWithoutExtension} (${data.size} o)")
        } catch (e: Exception) { log("Import de la save impossible : ${e.message}") }
        refreshLibrary()
    }

    /** Choisit la save utilisée par « Jouer », l'émulateur et la cartouche. */
    fun selectSave(entry: GameEntry, name: String) {
        library.setActiveSave(entry.rom, name)
        log("Save active de « ${entry.name} » : $name")
        refreshLibrary()
    }

    /** Nouvelle partie : une save vide devient la save active (les autres sont conservées). */
    fun newSave(entry: GameEntry) {
        val name = library.newEmptySave(entry.rom)
        log("Nouvelle partie pour « ${entry.name} » : $name")
        refreshLibrary()
    }

    fun deleteSave(entry: GameEntry, name: String) {
        library.deleteSave(entry.rom, name)
        log("Save supprimée : $name")
        refreshLibrary()
    }

    fun renameSave(entry: GameEntry, old: String, new: String): Boolean {
        val ok = library.renameSave(entry.rom, old, new)
        if (!ok) log("Renommage impossible (nom déjà pris ?)")
        refreshLibrary()
        return ok
    }

    /** Partage un fichier (ROM ou save) via la feuille de partage Android. */
    fun share(file: File, displayName: String = file.name) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val safe = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val copy = File(dir, safe)
            file.copyTo(copy, overwrite = true)
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", copy)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, safe)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // Notre propre liste d'applis (la fenêtre de partage d'Android ne se pilote pas à la télécommande
            // sur certaines box TV)
            _ui.update { it.copy(shareRequest = ShareRequest(send, tr(R.string.share_file_title, safe))) }
            log("Partage : $safe")
        } catch (e: Exception) { log("Partage impossible : ${e.message}") }
    }

    /**
     * [GB Flash Player] Partage du journal en fichier texte (pour les testeurs sur box TV : pas de presse-papiers
     * utilisable). Ouvre le partage Android : Discord, mail, gestionnaire de fichiers…
     */
    fun shareLog() = viewModelScope.launch(Dispatchers.IO) {
        try {
            val lines = _ui.value.log
            if (lines.isEmpty()) return@launch
            val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.FRANCE).format(Date())
            val f = File(dir, "GBFlashPlayer_journal_$stamp.txt")
            val header = "GB Flash Player ${appVersion()} — ${Build.MANUFACTURER} ${Build.MODEL} — Android ${Build.VERSION.RELEASE}\n\n"
            f.writeText(header + lines.joinToString("\n"))
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, f.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            _ui.update { it.copy(shareRequest = ShareRequest(send, tr(R.string.share_log_title))) }
        } catch (e: Exception) { log("Partage du journal impossible : ${e.message}") }
    }

    private fun appVersion(): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (_: Exception) { "?" }

    fun export(file: File, uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        try {
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }
            log("Exporté : ${file.name}")
        } catch (e: Exception) { log("Export impossible : ${e.message}") }
    }


    /**
     * Appelé au retour de l'émulateur : si le lecteur est encore branché,
     * écrit le .srm local dans la cartouche (auto-save).
     */
    /**
     * Écriture save → cartouche UNIQUEMENT à la sortie de l'émulateur (pas en plein jeu).
     * Avant d'écrire : lit l'en-tête et vérifie que c'est toujours le MÊME jeu
     * que la ROM jouée (évite d'écraser une autre cartouche si l'utilisateur a changé).
     */
    fun writeSaveToCartIfConnected(rom: File) {
        val save = library.saveFile(rom)
        if (!save.exists() || save.length() == 0L) {
            log("Aucune save locale a ecrire.")
            return
        }
        // [GB Flash Player] GB Operator : réécriture de la save sur la cartouche (protocole relevé sur Playback)
        if (readerKind == ReaderKind.GBO || gbo != null) {
            if (_ui.value.busy) { log("Lecteur occupé — writeback un instant…"); return }
            _ui.update { it.copy(busy = true, busyLabel = tr(R.string.busy_check_write), progress = 0f) }
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    log("Sync save → cartouche (GB Operator)…")
                    // Port USB souvent inutilisable après l'émulateur : on le rouvre
                    try { gbo?.close() } catch (_: Exception) {}
                    val dev = usb.deviceList.values.firstOrNull { GbOperator.matches(it) }
                        ?: throw GbOperator.GboException("GB Operator débranché : la partie reste sauvegardée dans l'appli.")
                    val g = GbOperator(usb, dev)
                    g.onLog = { log(it) }
                    g.onProgress = { d, t -> if (t > 0) _ui.update { it.copy(progress = d.toFloat() / t) } }
                    g.open()
                    gbo = g; readerKind = ReaderKind.GBO
                    val info = identifyCartGbo(g)
                    val b = rom.readBytes()
                    val same = if (info.mode == CartMode.AGB) {
                        b.size >= 0xC0 && (((b[0xBD].toInt() and 0xFF) shl 8) or (b[0xAC].toInt() and 0xFF)) == info.romChecksum &&
                            info.code.isNotEmpty() && String(b, 0xAC, 4, Charsets.US_ASCII).startsWith(info.code)
                    } else {
                        b.size > 0x14F && (((b[0x14E].toInt() and 0xFF) shl 8) or (b[0x14F].toInt() and 0xFF)) == info.romChecksum
                    }
                    if (!same) {
                        log("⚠ Cartouche différente de « ${rom.nameWithoutExtension} » : écriture ANNULÉE (partie gardée dans l'appli).")
                        return@launch
                    }
                    writeSaveGboVerified(g, info, save.readBytes())
                } catch (e: Exception) {
                    log("Écriture cartouche échouée : ${e.message}")
                    log("La partie reste sauvegardée dans l'appli : rebranche le lecteur puis « Flasher la save sur la cartouche ».")
                } finally {
                    _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f) }
                }
            }
            return
        }
        if (_ui.value.busy) {
            log("Lecteur occupe — writeback un instant…")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _ui.update { it.copy(busy = true, busyLabel = tr(R.string.busy_check_write), progress = 0f) }
            try {
                // Rouvrir le port USB (souvent mort apres GLES)
                try { gbx?.close() } catch (_: Exception) {}
                gbx = null
                try { chis?.close() } catch (_: Exception) {}
                chis = null
                readerKind = ReaderKind.NONE

                val kind = ensureConnectedAny()
                log("Sync save → cartouche…")

                if (kind == "gbx") {
                    val g = gbx!!
                    g.cancelled = false
                    g.onLog = { log(it) }
                    g.onProgress = { d, tot -> if (tot > 0) _ui.update { it.copy(progress = d.toFloat() / tot) } }
                    g.setMode(_ui.value.mode)
                    val info = g.readHeader()
                    _ui.update { it.copy(cart = info) }
                    if (!info.headerOk) {
                        log("En-tete invalide — ecriture annulee (cartouche mal inseree ?).")
                        return@launch
                    }
                    if (!cartMatchesRom(info, rom)) {
                        log("⚠ Cartouche differente de « ${rom.nameWithoutExtension} ». Ecriture ANNULEE.")
                        return@launch
                    }
                    val st = saveTypeFor(info)
                    if (info.mode == CartMode.AGB && !st.writable) {
                        log("Ecriture « ${st.label} » non supportée (save locale OK).")
                        return@launch
                    }
                    log("Cartouche OK (${info.title.ifBlank { info.code }}) — ecriture ${save.length()} o…")
                    g.writeSave(info, save.readBytes(), st)
                    log("Save ecrite dans la cartouche ✓")
                    try { g.powerOff() } catch (_: Exception) {}
                } else {
                    val c = chis!!
                    c.cancelled = false
                    c.onLog = { log(it) }
                    c.onProgress = { d, tot -> if (tot > 0) _ui.update { it.copy(progress = d.toFloat() / tot) } }
                    c.setMode(_ui.value.mode)
                    val info = c.readHeader()
                    _ui.update { it.copy(cart = info) }
                    if (!info.headerOk) {
                        log("En-tete invalide — ecriture annulee (cartouche mal inseree ?).")
                        return@launch
                    }
                    if (!cartMatchesRom(info, rom)) {
                        log("⚠ Cartouche differente de « ${rom.nameWithoutExtension} ». Ecriture ANNULEE.")
                        return@launch
                    }
                    val st = saveTypeFor(info)
                    log("Cartouche OK (${info.title.ifBlank { info.code }}) — ecriture ${save.length()} o…")
                    c.writeSave(info, save.readBytes(), st)
                    log("Save ecrite dans la cartouche ✓")
                    try { c.powerOff() } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                log("Ecriture cartouche echouee : ${e.message}")
                log("Reconnecte le lecteur puis utilise « Ecrire la save vers la cartouche ».")
            } finally {
                _ui.update { it.copy(busy = false, busyLabel = "", progress = 0f) }
            }
        }
    }

    private fun cartMatchesRom(info: CartInfo, rom: File): Boolean {
        val ext = rom.extension.lowercase()
        val expectGba = ext == "gba"
        if (expectGba && info.mode != CartMode.AGB) return false
        if (!expectGba && info.mode == CartMode.AGB) return false

        val romBase = rom.nameWithoutExtension
        // fileBase de la cartouche (même règle que dumpRomTo)
        val cartBase = info.fileBase
        if (romBase.equals(cartBase, ignoreCase = true)) return true

        // Code jeu GBA (ex. BPEE) contenu dans le nom de fichier
        if (info.code.isNotBlank() && romBase.contains(info.code, ignoreCase = true)) return true

        // Titre cartouche vs nom de fichier
        val titleKey = info.title.trim().replace(' ', '_').take(12)
        if (titleKey.isNotBlank() && romBase.contains(titleKey, ignoreCase = true)) return true
        if (info.title.isNotBlank() && romBase.contains(info.title.trim(), ignoreCase = true)) return true

        // Dernier recours : préfixe commun significatif
        val a = romBase.uppercase().filter { it.isLetterOrDigit() }
        val b = cartBase.uppercase().filter { it.isLetterOrDigit() }
        if (a.length >= 4 && b.length >= 4 && (a.startsWith(b.take(8)) || b.startsWith(a.take(8)))) return true

        return false
    }

    /**
     * Reouvre le port USB si besoin (apres emulateur).
     * Detecte GBxCart OU ChisFlash Burner.
     * @return "gbx" ou "chis"
     */
    private fun ensureConnectedAny(): String {
        // Deja connecte ?
        if (readerKind == ReaderKind.GBX && gbx != null) return "gbx"
        if (readerKind == ReaderKind.CHIS && chis != null) return "chis"

        log("Reconnexion du lecteur…")
        val prober = UsbSerialProber.getDefaultProber()
        val drivers = prober.findAllDrivers(usb)
        val gbxDriver = drivers.firstOrNull {
            it.device.vendorId == 0x1A86 && it.device.productId == 0x7523
        }
        val chisDriver = drivers.firstOrNull {
            it.device.vendorId == ChisFlashBurner.VID && it.device.productId == ChisFlashBurner.PID
        }
        val joeyDriver = drivers.firstOrNull { it.device.vendorId == 0x0483 && it.device.productId == 0x5740 }
            ?: usb.deviceList.values.firstOrNull { it.vendorId == 0x0483 && it.productId == 0x5740 }
                ?.let { com.hoho.android.usbserial.driver.CdcAcmSerialDriver(it) }
        val driver = gbxDriver ?: joeyDriver ?: chisDriver
        ?: throw GbxException(
            "Aucun lecteur détecté pour écrire la save : rebranche-le, puis utilise « Flasher la save sur la cartouche »."
        )
        if (!usb.hasPermission(driver.device)) throw GbxException("Permission USB manquante.")
        val conn = usb.openDevice(driver.device) ?: throw GbxException("Ouverture USB impossible.")
        val port = driver.ports[0]
        port.open(conn)

        if (gbxDriver != null || driver === joeyDriver) {
            val isJoey = gbxDriver == null
            val link = UsbLink(port)
            if (isJoey) {
                try { link.setBaud(1_000_000) } catch (_: Exception) {}
                link.setDtr(true); link.setRts(true)
                Thread.sleep(100)
            } else link.setBaud(1_000_000)
            val g = GbxCartRw(link)
            if (isJoey) g.identifyJoey() else g.identify()
            gbx = g
            chis = null
            readerKind = ReaderKind.GBX
            val label = if (isJoey) g.friendlyName else "GBxCart RW"
            _ui.update { it.copy(connected = true, deviceLabel = "$label — firmware ${g.firmwareLabel}") }
            log("Reconnecté : $label.")
            return "gbx"
        } else {
            val link = UsbLink(port)
            val c = ChisFlashBurner(link)
            c.open()
            c.identify()
            Thread.sleep(100) // stabilisation CDC apres reopen
            chis = c
            gbx = null
            readerKind = ReaderKind.CHIS
            _ui.update { it.copy(connected = true, deviceLabel = "ChisFlash Burner") }
            log("Reconnecte : ChisFlash Burner.")
            return "chis"
        }
    }

    /** Compat ancien code GBxCart-only. */
    private fun ensureConnected(): GbxCartRw {
        val kind = ensureConnectedAny()
        if (kind != "gbx") throw GbxException("ChisFlash Burner connecte — utilise le chemin Chis.")
        return gbx!!
    }

    fun checkConnectionAfterEmu() {
        // Reconnexion gérée dans writeSaveToCartIfConnected()
    }

    fun appendEmuLog(line: String) = log("[emu] $line")

    fun delete(e: GameEntry) { library.delete(e); refreshLibrary() }
}