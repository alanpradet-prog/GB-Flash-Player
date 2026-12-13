package fr.alanpradet.fgbxplayer.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import fr.alanpradet.fgbxplayer.MainActivity
import fr.alanpradet.fgbxplayer.R
import fr.alanpradet.fgbxplayer.i18n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * [GB Flash Player] Lecture des musiques en arrière-plan : service « premier plan » (type mediaPlayback) qui garde
 * l'appli en vie quand on quitte l'écran, avec une notification pilotable (précédent / lecture-pause / suivant /
 * fermer) et une MediaSession (écran verrouillé, casque Bluetooth, boutons de télécommande).
 *
 * Le service ne fait que suivre [MusicPlayer.state] : c'est toujours MusicPlayer qui joue. En lecture, il est au
 * premier plan ; en pause, la notification reste (on peut la balayer) ; sans morceau, il s'arrête.
 */
class MusicService : Service() {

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
    private var noisyRegistered = false

    /** Casque débranché / Bluetooth coupé : pause, comme toute appli de musique. */
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) MusicPlayer.pause()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr(R.string.music_notif_channel), NotificationManager.IMPORTANCE_LOW)
            .apply { setShowBadge(false) })
        session = MediaSession(this, "GB Flash Player").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { if (!MusicPlayer.state.value.playing) MusicPlayer.toggle() }
                override fun onPause() = MusicPlayer.pause()
                override fun onSkipToNext() = MusicPlayer.next()
                override fun onSkipToPrevious() = MusicPlayer.previous()
                override fun onStop() = MusicPlayer.stop(keepQueue = true)
            })
            setSessionActivity(openAppIntent())
            isActive = true
        }
    }

    /** Suit le lecteur (relancé si le service redémarre juste après un arrêt). */
    private fun observe() {
        if (job?.isActive == true) return
        // On ne suit que ce qui change la notification : la position, l'écran verrouillé l'extrapole tout seul
        job = scope.launch {
            MusicPlayer.state.map { snapshot() }.distinctUntilChanged().collect { update(it) }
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
                                val index: Int, val duration: Int)

    private fun snapshot(): Snapshot = MusicPlayer.state.value.let {
        Snapshot(it.current?.name, it.gameTitle, it.playing, it.current != null, it.index, it.durationSec)
    }

    private fun update(s: Snapshot) {
        if (!s.hasTrack) { shutdown(); return }
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
            .setState(if (s.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                MusicPlayer.state.value.positionSec * 1000L, if (s.playing) 1f else 0f)
            .build())
        session.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, s.title ?: "")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, s.game)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, s.game)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, s.duration * 1000L)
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
