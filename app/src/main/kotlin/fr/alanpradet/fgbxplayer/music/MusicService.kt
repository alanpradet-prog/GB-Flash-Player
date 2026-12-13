package fr.alanpradet.fgbxplayer.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaDescription
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.service.media.MediaBrowserService
import fr.alanpradet.fgbxplayer.MainActivity
import fr.alanpradet.fgbxplayer.R
import fr.alanpradet.fgbxplayer.data.BoxArt
import fr.alanpradet.fgbxplayer.data.CustomMeta
import fr.alanpradet.fgbxplayer.data.Library
import fr.alanpradet.fgbxplayer.i18n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File

/**
 * [GB Flash Player] Lecture des musiques en arrière-plan : service « premier plan » (type mediaPlayback) qui garde
 * l'appli en vie quand on quitte l'écran, avec une notification pilotable (précédent / lecture-pause / suivant /
 * fermer) et une MediaSession (écran verrouillé, casque Bluetooth, boutons de télécommande).
 *
 * Le service ne fait que suivre [MusicPlayer.state] : c'est toujours MusicPlayer qui joue. En lecture, il est au
 * premier plan ; en pause, la notification reste (on peut la balayer) ; sans morceau, il s'arrête.
 *
 * Android Auto : c'est aussi un MediaBrowserService. La voiture affiche la liste des jeux dont la bande-son est déjà
 * trouvée (pochettes), puis leurs morceaux ; elle ne peut pas afficher l'écran Jukebox lui-même (règle d'Android Auto).
 * Les commandes (volant, carte de musique à côté de Waze…) passent par la même MediaSession que la notification.
 */
class MusicService : MediaBrowserService() {

    companion object {
        private const val CHANNEL = "musique"
        private const val NOTIF_ID = 4242
        private const val ACTION_TOGGLE = "fr.alanpradet.fgbxplayer.musique.TOGGLE"
        private const val ACTION_NEXT = "fr.alanpradet.fgbxplayer.musique.NEXT"
        private const val ACTION_PREVIOUS = "fr.alanpradet.fgbxplayer.musique.PREVIOUS"
        private const val ACTION_CLOSE = "fr.alanpradet.fgbxplayer.musique.CLOSE"

        @Volatile private var running = false

        /** Retire la notification et arrête le service (ex. lancement d'un jeu). */
        fun dismiss(ctx: Context) {
            if (!running) return
            try { ctx.startService(Intent(ctx, MusicService::class.java).setAction(ACTION_CLOSE)) } catch (_: Exception) {}
        }

        /** Démarre le service s'il ne tourne pas (appelé par MusicPlayer quand la lecture démarre). */
        fun ensure(ctx: Context) {
            if (running) return
            try {
                ctx.startForegroundService(Intent(ctx, MusicService::class.java))
                running = true
            } catch (_: Exception) {
                // Android 12+ refuse un démarrage depuis l'arrière-plan : la musique joue quand même, sans notification
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var session: MediaSession
    private var job: Job? = null
    private var foreground = false
    private var hadTrack = false
    private var noisyRegistered = false

    /** Casque débranché / Bluetooth coupé : pause, comme toute appli de musique. */
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) MusicPlayer.pause()
        }
    }

    // Android Auto (et les commandes multimédia du système) se connectent par onBind ; le reste de l'appli démarre
    // le service avec startForegroundService (ensure)
    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.action == SERVICE_INTERFACE) super.onBind(intent) else null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr(R.string.music_notif_channel), NotificationManager.IMPORTANCE_LOW)
            .apply { setShowBadge(false) })
        session = MediaSession(this, "GB Flash Player").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    observe()
                    // rien de chargé (ex. démarrage dans la voiture) : reprend le dernier morceau écouté
                    if (MusicPlayer.state.value.current == null) playResume()
                    else if (!MusicPlayer.state.value.playing) MusicPlayer.toggle()
                }
                override fun onPause() = MusicPlayer.pause()
                override fun onSkipToNext() = MusicPlayer.next()
                override fun onSkipToPrevious() = MusicPlayer.previous()
                override fun onStop() = MusicPlayer.stop(keepQueue = true)
                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    observe()
                    if (mediaId != null) playFromId(mediaId)
                }
                override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                    observe()
                    playFromSearch(query.orEmpty())
                }
            })
            setSessionActivity(openAppIntent())
            // État de départ : la voiture sait qu'on peut lancer un morceau
            setPlaybackState(PlaybackState.Builder().setActions(BASE_ACTIONS).setState(PlaybackState.STATE_NONE, 0, 0f).build())
            isActive = true
        }
        sessionToken = session.sessionToken
    }

    // ================================================================== Android Auto : navigation
    private val ROOT = "racine"
    private val JUKEBOX = "jukebox"
    private val GAME = "jeu:"
    private val TRACK = "piste:"
    private val BASE_ACTIONS = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or PlaybackState.ACTION_PLAY_FROM_SEARCH

    /** Applis autorisées à parcourir la bibliothèque : l'appli, Android Auto, l'interface système, l'assistant. */
    private val trusted = setOf(
        "com.google.android.projection.gearhead", "com.google.android.carassistant", "com.android.systemui",
        "com.google.android.googlequicksearchbox", "com.google.android.apps.automotive.media",
    )

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        if (clientPackageName != packageName && clientPackageName !in trusted) return BrowserRoot("vide", null)
        // Android Auto : jeux en grille (pochettes), morceaux en liste
        val extras = Bundle().apply {
            putBoolean("android.media.browse.CONTENT_STYLE_SUPPORTED", true)
            putInt("android.media.browse.CONTENT_STYLE_BROWSABLE_HINT", 2)
            putInt("android.media.browse.CONTENT_STYLE_PLAYABLE_HINT", 1)
        }
        return BrowserRoot(ROOT, extras)
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowser.MediaItem>>) {
        result.detach()
        Thread({
            val items = try {
                when {
                    // Android Auto affiche les enfants de la racine en ONGLETS (4 au plus) : un seul onglet « Jukebox »,
                    // qui contient la grille de tous les jeux (sinon, au-delà de 4 jeux, les autres seraient invisibles)
                    parentId == ROOT -> mutableListOf(MediaBrowser.MediaItem(
                        MediaDescription.Builder().setMediaId(JUKEBOX).setTitle(tr(R.string.jukebox_title)).build(),
                        MediaBrowser.MediaItem.FLAG_BROWSABLE))
                    parentId == JUKEBOX -> gameItems()
                    parentId.startsWith(GAME) -> trackItems(File(parentId.removePrefix(GAME)))
                    else -> mutableListOf()
                }
            } catch (_: Exception) { mutableListOf() }
            result.sendResult(items)
        }, "gbfp-auto").start()
    }

    /** Un jeu dont la bande-son est déjà trouvée (la recherche, trop longue, ne se lance pas depuis la voiture). */
    private data class Found(val rom: File, val title: String, val key: String, val music: GameMusic) {
        /** Les musiques d'abord (comme l'onglet « Musiques » du Jukebox), sinon tout. */
        val queue: List<MusicTrack> get() = music.tracks.filter { !it.jingle }.ifEmpty { music.tracks }
    }

    private fun found(rom: File): Found? {
        if (!rom.isFile) return null
        val key = MusicLibrary.keyCached(rom)
        val m = MusicLibrary.load(this, key) ?: return null
        if (!m.found || m.tracks.isEmpty()) return null
        return Found(rom, BoxArt.displayName(this, rom, rom.nameWithoutExtension), key, m)
    }

    private fun foundGames(): List<Found> = Library(this).list()
        .filter { MusicLibrary.supported(it) }
        .mapNotNull { try { found(it.rom) } catch (_: Exception) { null } }
        .sortedBy { it.title.lowercase() }

    private fun gameItems(): MutableList<MediaBrowser.MediaItem> = foundGames().map { g ->
        val d = MediaDescription.Builder()
            .setMediaId(GAME + g.rom.absolutePath)
            .setTitle(g.title)
            .setSubtitle(tr(R.string.music_tracks_count, g.queue.size))
            .setIconBitmap(coverOf(g.rom, 256) ?: placeholder(g.title, g.rom, 256))
            .build()
        MediaBrowser.MediaItem(d, MediaBrowser.MediaItem.FLAG_BROWSABLE)
    }.toMutableList()

    private fun trackItems(rom: File): MutableList<MediaBrowser.MediaItem> {
        val g = found(rom) ?: return mutableListOf()
        return g.queue.mapIndexed { i, t ->
            val d = MediaDescription.Builder()
                .setMediaId(TRACK + i + "|" + rom.absolutePath)
                .setTitle(t.name)
                .setSubtitle(g.title)
                .build()
            MediaBrowser.MediaItem(d, MediaBrowser.MediaItem.FLAG_PLAYABLE)
        }.toMutableList()
    }

    /** Jaquette (personnalisée, sinon Libretro déjà téléchargée) en petit, pour la liste de la voiture. */
    private fun coverOf(rom: File, max: Int): Bitmap? = try {
        val f = BoxArt.headerSha1(rom)?.let { CustomMeta.imageFile(this, it) } ?: BoxArt.cachedPath(this, rom)
        f?.let { decodeScaled(it, max) }
    } catch (_: Exception) { null }

    private fun play(g: Found, index: Int, startSec: Int = 0) =
        MusicPlayer.play(this, g.key, g.title, g.rom, g.music, g.queue, index.coerceIn(0, g.queue.size - 1), startSec = startSec)

    private fun playFromId(id: String) = Thread({
        try {
            when {
                id.startsWith(TRACK) -> {
                    val rest = id.removePrefix(TRACK)
                    val i = rest.substringBefore('|').toIntOrNull() ?: 0
                    found(File(rest.substringAfter('|')))?.let { play(it, i) }
                }
                id.startsWith(GAME) -> found(File(id.removePrefix(GAME)))?.let { play(it, 0) }
            }
        } catch (_: Exception) {}
    }, "gbfp-auto").start()

    /** « Ok Google, mets … sur GB Flash Player » : le premier jeu dont le nom contient la demande ; sinon reprise. */
    private fun playFromSearch(query: String) = Thread({
        try {
            val q = query.trim()
            val g = if (q.isEmpty()) null else foundGames().firstOrNull { it.title.contains(q, true) || it.rom.name.contains(q, true) }
            if (g != null) play(g, 0) else playResume()
        } catch (_: Exception) {}
    }, "gbfp-auto").start()

    /** Reprend le dernier morceau écouté (bandeau « Reprendre » du Jukebox). */
    private fun playResume() = Thread({
        try {
            MusicPlayer.loadResume(this)
            val r = MusicPlayer.resume.value
            val g = r?.let { found(File(it.romPath)) } ?: foundGames().firstOrNull()
            if (g != null) {
                val i = r?.takeIf { it.romPath == g.rom.absolutePath }?.let { rr -> g.queue.indexOfFirst { it.number == rr.number } } ?: 0
                val start = if (r != null && r.romPath == g.rom.absolutePath && i >= 0) r.positionSec else 0
                play(g, maxOf(0, i), start)
            }
        } catch (_: Exception) {}
    }, "gbfp-auto").start()

    /** Suit le lecteur (relancé si le service redémarre juste après un arrêt). */
    private fun observe() {
        if (job?.isActive == true) return
        // On ne suit que ce qui change la notification : la position, l'écran verrouillé l'extrapole tout seul
        job = scope.launch {
            MusicPlayer.state.combine(artFlow) { st, _ -> loadArt(st.rom); snapshot() }
                .distinctUntilChanged().collect { update(it) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            // démarrage par ensure() (startForegroundService) : startForeground obligatoire sous 5 s
            null -> { running = true; if (!foreground) goForeground(build(snapshot())); observe() }
            ACTION_TOGGLE -> { observe(); MusicPlayer.toggle() }
            ACTION_NEXT -> { observe(); MusicPlayer.next() }
            ACTION_PREVIOUS -> { observe(); MusicPlayer.previous() }
            ACTION_CLOSE -> { MusicPlayer.stop(keepQueue = true); shutdown() }
        }
        return START_NOT_STICKY
    }

    private data class Snapshot(val title: String?, val game: String, val playing: Boolean, val hasTrack: Boolean,
                                val index: Int, val duration: Int, val rom: String?, val art: Bitmap?)

    private fun snapshot(): Snapshot = MusicPlayer.state.value.let {
        val rom = it.rom?.absolutePath
        Snapshot(it.current?.name, it.gameTitle, it.playing, it.current != null, it.index, it.durationSec, rom,
            if (rom == artRom) art else null)
    }

    // Jaquette du jeu (celle choisie par l'utilisateur, sinon celle de Libretro déjà téléchargée)
    private val artFlow = MutableStateFlow<Bitmap?>(null)
    private val art: Bitmap? get() = artFlow.value
    private var artRom: String? = null

    private fun loadArt(rom: File?) {
        val path = rom?.absolutePath
        if (path == artRom) return
        artRom = path
        artFlow.value = null
        if (rom == null) return
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                try {
                    val sha1 = BoxArt.headerSha1(rom)
                    val f = (sha1?.let { CustomMeta.imageFile(this@MusicService, it) }) ?: BoxArt.cachedPath(this@MusicService, rom)
                        ?: BoxArt.getOrFetch(this@MusicService, rom)   // pas encore téléchargée : comme la page du jeu
                    f?.let { decodeScaled(it, 512) }
                } catch (_: Exception) { null }
                    ?: try { placeholder(rom.nameWithoutExtension.substringBefore(" ("), rom, 512) } catch (_: Exception) { null }
            }
            if (artRom == path) artFlow.value = bmp
        }
    }

    /**
     * [GB Flash Player] Jeu sans jaquette : cartouche dessinée aux couleurs de l'appli, avec les initiales du jeu et sa
     * console (sinon Android Auto affiche un triangle d'avertissement à la place de l'image).
     */
    private fun placeholder(title: String, rom: File, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        val k = size / 256f
        val ext = rom.extension.lowercase()
        val accent = when (ext) { "gba" -> 0xFF5EE6C8.toInt(); "gbc" -> 0xFFFFB74D.toInt(); else -> 0xFFF08423.toInt() }   // menthe du Jukebox / orange
        c.drawColor(0xFF18161F.toInt())
        // cartouche : corps arrondi, coin haut droit coupé, rainures en haut
        p.color = accent
        val body = android.graphics.Path().apply {
            moveTo(64 * k, 24 * k); lineTo(178 * k, 24 * k); lineTo(196 * k, 42 * k); lineTo(196 * k, 222 * k)
            quadTo(196 * k, 232 * k, 186 * k, 232 * k); lineTo(70 * k, 232 * k); quadTo(60 * k, 232 * k, 60 * k, 222 * k)
            lineTo(60 * k, 28 * k); quadTo(60 * k, 24 * k, 64 * k, 24 * k); close()
        }
        c.drawPath(body, p)
        p.color = 0x33000000
        for (i in 0..3) c.drawRect((84 + i * 24) * k, 32 * k, (96 + i * 24) * k, 44 * k, p)
        // étiquette : initiales
        p.color = 0xFF0E0D12.toInt()
        c.drawRoundRect(78 * k, 58 * k, 178 * k, 168 * k, 8 * k, 8 * k, p)
        val words = title.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        val initials = (if (words.size >= 2) "" + words[0][0] + words[1][0] else words.firstOrNull()?.take(2) ?: "?").uppercase()
        p.color = accent
        p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        p.textAlign = android.graphics.Paint.Align.CENTER
        p.textSize = 52 * k
        c.drawText(initials, 128 * k, 113 * k - (p.ascent() + p.descent()) / 2, p)
        // console, sous l'étiquette
        p.color = 0xFF0E0D12.toInt()
        p.textSize = 26 * k
        c.drawText(ext.uppercase().ifEmpty { "GB" }, 128 * k, 208 * k, p)
        return bmp
    }

    /** Image réduite (≤ [max] px) : une notification refuse les très grandes images. */
    private fun decodeScaled(f: File, max: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= max) sample *= 2
        return BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun update(s: Snapshot) {
        // plus de morceau (sortie du Jukebox…) : arrêt ; mais rien encore chargé (la voiture vient de demander un
        // morceau, il arrive) : on attend
        if (!s.hasTrack) { if (hadTrack) shutdown(); return }
        hadTrack = true
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(BASE_ACTIONS)
            .setState(if (s.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                MusicPlayer.state.value.positionSec * 1000L, if (s.playing) 1f else 0f)
            .build())
        session.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, s.title ?: "")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, s.game)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, s.game)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, s.duration * 1000L)
            .apply { s.art?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
            .build())
        val n = build(s)
        if (s.playing) {
            goForeground(n)
            if (!noisyRegistered) {
                registerReceiver(noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
                noisyRegistered = true
            }
        } else {
            // En pause : plus au premier plan (Android le demande), la notification reste pour reprendre
            if (foreground) { stopForeground(STOP_FOREGROUND_DETACH); foreground = false }
            unregisterNoisy()
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
        }
    }

    private fun goForeground(n: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, n)
            }
            foreground = true
        } catch (_: Exception) {
            // Android 12+ peut refuser le premier plan depuis l'arrière-plan (ex. reprise par un casque) :
            // la notification reste au moins à jour
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
        }
    }

    private fun build(s: Snapshot): Notification {
        fun action(icon: Int, label: Int, act: String) = Notification.Action.Builder(
            Icon.createWithResource(this, icon), tr(label), serviceIntent(act)).build()
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif_music)
            .setContentTitle(s.title ?: tr(R.string.music_notif_channel))
            .setContentText(s.game)
            .setContentIntent(openAppIntent())
            .setDeleteIntent(serviceIntent(ACTION_CLOSE))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(s.playing)
            .setShowWhen(false)
            .apply { s.art?.let { setLargeIcon(it) } }
            .addAction(action(android.R.drawable.ic_media_previous, R.string.player_previous, ACTION_PREVIOUS))
            .addAction(if (s.playing) action(android.R.drawable.ic_media_pause, R.string.player_pause, ACTION_TOGGLE)
                       else action(android.R.drawable.ic_media_play, R.string.player_play, ACTION_TOGGLE))
            .addAction(action(android.R.drawable.ic_media_next, R.string.player_next, ACTION_NEXT))
            .addAction(action(android.R.drawable.ic_menu_close_clear_cancel, R.string.music_notif_close, ACTION_CLOSE))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun serviceIntent(action: String): PendingIntent = PendingIntent.getService(this, action.hashCode(),
        Intent(this, MusicService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun unregisterNoisy() {
        if (noisyRegistered) { try { unregisterReceiver(noisy) } catch (_: Exception) {}; noisyRegistered = false }
    }

    private fun shutdown() {
        job?.cancel(); job = null   // plus aucune mise à jour : la notification ne doit pas réapparaître
        hadTrack = false
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        unregisterNoisy()
        session.isActive = false
        session.release()
        super.onDestroy()
    }
}
