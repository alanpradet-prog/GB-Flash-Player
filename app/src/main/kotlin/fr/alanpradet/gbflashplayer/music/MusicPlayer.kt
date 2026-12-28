package fr.alanpradet.gbflashplayer.music

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class RepeatMode { OFF, ALL, ONE }

/** État du lecteur, lu par l'écran Musique et le mini lecteur. */
data class PlayerState(
    val gameKey: String = "",
    val gameTitle: String = "",
    val rom: File? = null,
    val queue: List<MusicTrack> = emptyList(),
    val index: Int = -1,
    val playing: Boolean = false,
    val positionSec: Int = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    /** Durée d'écoute réelle du morceau en cours (s) quand la durée de sa boucle est connue ; 0 = inconnue. */
    val loopLength: Int = 0,
) {
    val current: MusicTrack? get() = queue.getOrNull(index)
    /** Durée affichée : celle du jingle, la durée calculée d'après la boucle, ou la durée d'écoute par défaut. */
    val durationSec: Int get() = if (loopLength > 0 && current?.jingle == false) loopLength
        else current?.let { MusicPlayer.lengthOf(it) } ?: 0
}

/** Dernier morceau écouté (bandeau « Reprendre » du Jukebox). */
data class Resume(val romPath: String, val gameTitle: String, val number: Int, val name: String, val value: Int,
                  val params: List<Int>, val positionSec: Int, val durationSec: Int)

/**
 * [GB Flash Player] Lecteur des musiques des jeux : le moteur C rend le son en continu (44,1 kHz stéréo) dans un
 * AudioTrack. Une musique qui boucle est jouée [LOOP_LENGTH_SEC] secondes (avec un fondu) avant la suivante ;
 * un jingle s'arrête de lui-même. Répéter « une » = la musique boucle sans fin.
 * Quand la durée d'un tour de la boucle est connue (calculée ou mesurée, voir [passSecondsOf]), on joue
 * 1 tour (2 si le tour fait moins de [SHORT_LOOP_SEC] s) puis un fondu de [LOOP_FADE_SEC] s sur le tour suivant.
 */
object MusicPlayer {
    const val LOOP_LENGTH_SEC = 180
    /** Écoute maximale tant que la mesure de la durée réelle n'a pas répondu. */
    const val PENDING_MAX_SEC = 360
    /** Fondu de fin quand la durée de la boucle est connue (s), joué sur le début du tour suivant. */
    const val LOOP_FADE_SEC = 8
    /** En dessous de cette durée de tour (s), on joue 2 tours au lieu d'un. */
    const val SHORT_LOOP_SEC = 30
    /** Durées d'un tour déjà calculées (clé : jeu, moteur, morceau) ; -1 = inconnue. */
    private val passCache = java.util.concurrent.ConcurrentHashMap<String, Double>()
    private const val RATE = 44100
    private const val CHUNK = 1024
    /** Réserve audio d'avance (images stéréo) : ~0,5 s. */
    private const val BUFFER_FRAMES = RATE / 2

    /** Diagnostic : canaux coupés (bit 0 = carré 1, 1 = carré 2, 2 = onde, 3 = bruit ; Game Boy seulement). */
    val muted = MutableStateFlow(0)
    /** Diagnostic : moteur et état de la lecture en cours (mis à jour chaque seconde). */
    val status = MutableStateFlow("")

    /** Dernier morceau écouté, gardé sur l'appareil (null = rien encore). */
    val resume = MutableStateFlow<Resume?>(null)
    /** Reprise demandée depuis le Jukebox : la page du jeu lance ce morceau à cette position dès qu'elle est prête. */
    @Volatile var pendingResume: Resume? = null
    @Volatile private var startAt = 0

    /** Lit le dernier morceau écouté (une fois). */
    fun loadResume(ctx: Context) {
        if (resume.value != null) return
        val p = ctx.getSharedPreferences("musique_reprendre", Context.MODE_PRIVATE)
        val path = p.getString("rom", null) ?: return
        resume.value = Resume(path, p.getString("jeu", "") ?: "", p.getInt("numero", 1), p.getString("titre", "") ?: "",
            p.getInt("valeur", 0),
            (p.getString("params", "") ?: "").split(",").mapNotNull { it.trim().toIntOrNull() }, p.getInt("position", 0), p.getInt("duree", 0))
    }

    private fun saveResume() {
        val ctx = appCtx ?: return
        val st = _state.value
        val t = st.current ?: return
        val rom = st.rom ?: return
        val r = Resume(rom.absolutePath, st.gameTitle, t.number, t.name, t.value, t.params,
            st.positionSec.coerceAtMost(maxOf(0, st.durationSec - 1)), st.durationSec)
        resume.value = r
        ctx.getSharedPreferences("musique_reprendre", Context.MODE_PRIVATE).edit()
            .putString("rom", r.romPath).putString("jeu", r.gameTitle).putInt("numero", r.number).putString("titre", r.name)
            .putInt("valeur", r.value).putString("params", r.params.joinToString(",")).putInt("position", r.positionSec).putInt("duree", r.durationSec)
            .apply()
    }

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var romBytes: ByteArray? = null
    private var engine: IntArray = IntArray(9)
    private var route = ""   // "" = nos moteurs ; sinon moteur de Smalink (voir Specialized)
    private var thread: Thread? = null
    @Volatile private var generation = 0
    @Volatile private var paused = false
    private val lock = java.lang.Object()
    private var appCtx: Context? = null
    private var focusRequest: AudioFocusRequest? = null

    fun lengthOf(t: MusicTrack): Int = if (t.jingle) maxOf(1, t.seconds) else LOOP_LENGTH_SEC

    /**
     * Écoute d'une musique dont on connaît la durée d'un tour [passSec] (intro + boucle) : [début du fondu, fin],
     * en images à 44,1 kHz. null = durée inconnue (on garde [LOOP_LENGTH_SEC]).
     */
    /**
     * Comme [listenPlan], pour une durée arrivée pendant la lecture (mesure générique) : si la position [nowFrames] a
     * déjà dépassé le début du fondu, on prend un tour de plus, pour que le fondu reste sur un début de boucle.
     */
    fun listenPlanFrom(passSec: Double, nowFrames: Long): LongArray? {
        val p = listenPlan(passSec) ?: return null
        val lap = (passSec * RATE).toLong()
        var fadeStart = p[0]
        while (fadeStart < nowFrames + RATE) fadeStart += lap
        return longArrayOf(fadeStart, fadeStart + LOOP_FADE_SEC.toLong() * RATE)
    }

    /**
     * Morceau qui ne boucle pas et dont le pilote cesse d'écrire à [endSec] (mesure générique) : fin 1 s plus tard, après
     * un court fondu (la note tenue s'éteint ; s'il y a silence, la lecture s'arrête d'elle-même un peu avant).
     */
    fun endPlan(endSec: Double, nowFrames: Long): LongArray {
        val fadeStart = maxOf(((endSec + 1) * RATE).toLong(), nowFrames + RATE)
        return longArrayOf(fadeStart, fadeStart + 3L * RATE)
    }

    fun listenPlan(passSec: Double): LongArray? {
        if (passSec < 1.0) return null
        val laps = if (passSec < SHORT_LOOP_SEC) 2 else 1
        val fadeStart = (passSec * laps * RATE).toLong()
        return longArrayOf(fadeStart, fadeStart + LOOP_FADE_SEC.toLong() * RATE)
    }

    /**
     * Durée d'un tour (intro + boucle) en secondes, ou -1 si inconnue.
     * 1. Calculée d'après les données de la musique quand on connaît son format : hUGEDriver (GB Studio, pilote Ancien
     *    ou Récent), GBT Player, Maxmod (homebrews GBA) et GBA MP2K.
     * 2. Sinon, pour tout jeu Game Boy (gbsplay, routes SameBoy) : mesurée sans jouer, d'après les écritures du jeu dans
     *    la puce son, qui se répètent à l'identique quand le morceau reboucle (voir music.LoopFinder, [genericPass]).
     *    Un morceau qui ne boucle pas et s'arrête donne -(heure de fin), voir music.LoopFinder.endSeconds.
     * 3. Sinon -1 : la durée fixe de [LOOP_LENGTH_SEC] reste.
     * Résultat gardé en mémoire et sur le téléphone (la mesure peut prendre quelques secondes).
     */
    fun passSecondsOf(gameKey: String, rom: ByteArray, rt: String, eng: IntArray, gba: Boolean, track: MusicTrack,
                      cancelled: () -> Boolean = { false }): Double {
        if (track.jingle) return -1.0
        val key = PASS_VERSION + "|" + gameKey + "|" + rt + "|" + track.value + "|" + track.params
        passCache[key]?.let { return it }
        val prefs = appCtx?.getSharedPreferences("durees_musique", Context.MODE_PRIVATE)
        prefs?.getFloat(key, Float.NaN)?.takeIf { !it.isNaN() }?.let { passCache[key] = it.toDouble(); return it.toDouble() }
        var s = try {
            when {
                rt.isNotEmpty() -> appCtx?.let { Specialized.passSeconds(it, rom, rt, track) } ?: -1.0
                gba -> GbaNative.passMs(rom, track.value, 900).let { if (it > 0) it / 1000.0 else -1.0 }
                else -> -1.0
            }
        } catch (_: Throwable) { -1.0 }
        if (s <= 0 && !gba) s = try { genericPass(rom, rt, eng, track, cancelled) } catch (_: Throwable) { -1.0 }
        if (cancelled()) return -1.0   // mesure interrompue : rien n'est gardé
        passCache[key] = s
        prefs?.edit()?.putFloat(key, s.toFloat())?.apply()
        return s
    }

    /** Version de la méthode de mesure : la changer fait refaire les durées gardées sur le téléphone. */
    private const val PASS_VERSION = "4"
    /** Musique simulée au plus pour trouver la boucle (s) ; fréquence du son jeté pendant la mesure (gbsplay). */
    private const val PROBE_MAX_SEC = 900
    private const val PROBE_RATE = 11025

    /**
     * Mesure générique (Game Boy) : le morceau tourne sans être joué, dans une 2e instance du moteur, et
     * music.LoopFinder cherche la répétition des écritures dans la puce son (SameBoy, gbsplay, libgme pour LADX).
     * Maxmod (une seule instance), la GBA et les routes génériques à extraits ne sont pas mesurés ainsi.
     */
    private fun genericPass(rom: ByteArray, rt: String, eng: IntArray, track: MusicTrack, cancelled: () -> Boolean): Double {
        val r = genericMeasure(rom, rt, eng, track, cancelled)
        // Tour de plus de [PENDING_MAX_SEC] : plus probablement un cycle du jeu (démo…) qu'une boucle de musique
        return if (r > PENDING_MAX_SEC) -1.0 else r
    }

    private fun genericMeasure(rom: ByteArray, rt: String, eng: IntArray, track: MusicTrack, cancelled: () -> Boolean): Double {
        if (rt.isEmpty()) {   // jeux du commerce (gbsplay)
            val h = GbsNative.open(rom, eng, track.value, PROBE_RATE)
            if (h == 0L) return -1.0
            try { return music.LoopFinder.measure({ ms, out -> GbsNative.probe(h, ms, out) }, PROBE_MAX_SEC) { cancelled() } }
            finally { GbsNative.close(h) }
        }
        // Routes génériques (extraits joués avec des touches simulées) : après le morceau, le jeu revient à l'écran
        // titre et le cycle trouvé serait « morceau + musique du titre » (vu sur DuckTales 2), pour une mesure très
        // lente. Maxmod : une seule instance possible.
        if (rt == "MAXMOD" || rt.startsWith("APU/") || rt == "CALL") return -1.0
        val ctx = appCtx ?: return -1.0
        val (src, _) = Specialized.open(ctx, rom, rt, track)
        val probe = when (src) {
            is music.RomAudio -> music.LoopFinder.of(src)
            is music.Player -> music.LoopFinder.of(src)   // Zelda Link's Awakening DX (libgme)
            else -> null
        }
        try { return if (probe == null) -1.0 else music.LoopFinder.measure(probe, PROBE_MAX_SEC) { cancelled() } }
        finally { src.close() }
    }

    /** Lance la lecture de [queue] à partir de [start] (mélangée si [shuffle]). */
    fun play(ctx: Context, gameKey: String, gameTitle: String, rom: File, music: GameMusic,
             queue: List<MusicTrack>, start: Int, shuffle: Boolean = false, startSec: Int = 0) {
        if (queue.isEmpty()) return
        appCtx = ctx.applicationContext
        val st = _state.value
        if (st.gameKey != gameKey || romBytes == null) {
            romBytes = try { rom.readBytes() } catch (_: Exception) { return }
        }
        engine = music.engine.copyOf()
        route = music.route
        val first = queue[start.coerceIn(0, queue.size - 1)]
        val q = if (shuffle) listOf(first) + (queue - first).shuffled() else queue
        val idx = if (shuffle) 0 else start.coerceIn(0, queue.size - 1)
        _state.value = st.copy(gameKey = gameKey, gameTitle = gameTitle, rom = rom, queue = q, index = idx,
            playing = true, positionSec = startSec.coerceAtLeast(0), shuffle = shuffle)
        startAt = startSec.coerceAtLeast(0)
        startTrack()
    }

    fun toggle() {
        val st = _state.value
        if (st.current == null) return
        if (thread == null) { _state.value = st.copy(playing = true); startTrack(); return }
        paused = !paused
        if (!paused) { requestFocus(); appCtx?.let { MusicService.ensure(it) } }
        _state.value = st.copy(playing = !paused)
        synchronized(lock) { lock.notifyAll() }
    }

    fun pause() {
        if (thread == null || paused) return
        saveResume()
        paused = true
        _state.value = _state.value.copy(playing = false)
    }

    fun next(auto: Boolean = false) {
        val st = _state.value
        if (st.queue.isEmpty()) return
        var i = st.index + 1
        if (i >= st.queue.size) {
            if (st.repeat == RepeatMode.ALL || !auto) i = 0 else { stop(keepQueue = true); return }
        }
        _state.value = st.copy(index = i, positionSec = 0, playing = true)
        startTrack()
    }

    fun previous() {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val i = if (st.positionSec > 3) st.index else (st.index - 1).let { if (it < 0) st.queue.size - 1 else it }
        _state.value = st.copy(index = i, positionSec = 0, playing = true)
        startTrack()
    }

    fun toggleShuffle() {
        val st = _state.value
        val cur = st.current ?: run { _state.value = st.copy(shuffle = !st.shuffle); return }
        if (!st.shuffle) {
            val q = listOf(cur) + (st.queue - cur).shuffled()
            _state.value = st.copy(queue = q, index = 0, shuffle = true)
        } else {
            val q = st.queue.sortedBy { it.number }
            _state.value = st.copy(queue = q, index = q.indexOf(cur).coerceAtLeast(0), shuffle = false)
        }
    }

    fun cycleRepeat() {
        val st = _state.value
        _state.value = st.copy(repeat = when (st.repeat) { RepeatMode.OFF -> RepeatMode.ALL; RepeatMode.ALL -> RepeatMode.ONE; RepeatMode.ONE -> RepeatMode.OFF })
    }

    /** Arrête la lecture (ex. au lancement de l'émulateur). */
    fun stop(keepQueue: Boolean = true) {
        saveResume()
        generation++
        paused = false
        synchronized(lock) { lock.notifyAll() }
        thread = null
        abandonFocus()
        _state.value = if (keepQueue) _state.value.copy(playing = false, positionSec = 0) else PlayerState()
        if (!keepQueue) { muted.value = 0; status.value = "" }   // diagnostic : on repart avec tous les canaux
    }

    private fun startTrack() {
        val st = _state.value
        val track = st.current ?: return
        val bytes = romBytes ?: return
        saveResume()
        val eng = engine.copyOf()
        val rt = route
        val skipSec = startAt; startAt = 0
        _state.value = _state.value.copy(loopLength = 0)
        val gen = ++generation
        paused = false
        synchronized(lock) { lock.notifyAll() }
        requestFocus()
        appCtx?.let { MusicService.ensure(it) }   // lecture en arrière-plan + notification
        val t = Thread({ playLoop(gen, bytes, eng, rt, track, skipSec) }, "gbfp-musique")
        t.priority = Thread.MAX_PRIORITY
        thread = t
        t.start()
    }

    // Synchronisé : Maxmod (moteur de Smalink) n'a qu'une instance ; la piste précédente se ferme avant l'ouverture.
    @Synchronized
    private fun playLoop(gen: Int, rom: ByteArray, eng: IntArray, rt: String, track: MusicTrack, skipSec: Int = 0) {
        if (gen != generation) return
        // moteur de Smalink (route) ; sinon jeu GBA (MP2K, GbaNative : engine[0] = -1) ; sinon gbsplay
        val direct = if (rt.isEmpty()) null else try { Specialized.open(appCtx!!, rom, rt, track) } catch (_: Exception) { null }
        val source = direct?.first
        val gba = rt.isEmpty() && eng.isNotEmpty() && eng[0] == MusicLibrary.ENGINE_GBA
        val handle = when {
            rt.isNotEmpty() -> 0L
            gba -> GbaNative.open(rom, track.value, RATE)
            else -> GbsNative.open(rom, eng, track.value, RATE)
        }
        if (handle == 0L && source == null) { if (gen == generation) next(auto = true); return }
        // routes « générique » de Smalink : touches simulées et départ au début du morceau trouvé
        val keyed = source is music.RomAudio && (rt.startsWith("APU/") || rt == "CALL")
        fun renderRaw(b: ShortArray): Int = when {
            source == null -> if (gba) GbaNative.render(handle, b, CHUNK) else GbsNative.render(handle, b, CHUNK)
            keyed -> if ((source as music.RomAudio).readKeys(b, direct!!.second.keys((source.elapsedMs() * 16 / 1000).toInt()))) CHUNK else 0
            else -> if (source.read(b)) CHUNK else 0
        }
        // Durée réelle de la boucle, calculée à côté (la lecture démarre sans l'attendre) ; null = inconnue
        val plan = java.util.concurrent.atomic.AtomicReference<LongArray?>(null)
        val played = java.util.concurrent.atomic.AtomicLong(0)
        // Tant que la mesure tourne, pas de fondu à [LOOP_LENGTH_SEC] : un morceau plus long serait coupé avant
        // qu'elle réponde. Plafond : [PENDING_MAX_SEC].
        val pending = java.util.concurrent.atomic.AtomicBoolean(!track.jingle)
        if (!track.jingle) {
            val gameKey = _state.value.gameKey
            Thread({
                try {
                    val pass = passSecondsOf(gameKey, rom, rt, eng, gba, track) { gen != generation }
                    val now = played.get()
                    // Durée inconnue mais les [LOOP_LENGTH_SEC] déjà presque passées : fondu à partir de maintenant
                    val end = music.LoopFinder.endSeconds(pass)
                    val p = (if (end > 0) endPlan(end, now) else listenPlanFrom(pass, now))
                        ?: if (now > (LOOP_LENGTH_SEC - 5L) * RATE) longArrayOf(now, now + 5L * RATE) else null
                    if (p != null && gen == generation) plan.set(p)
                } finally { pending.set(false) }
            }, "gbfp-duree").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
        }
        var appliedMute = -1
        fun render(b: ShortArray): Int {
            val mask = muted.value
            if (mask != appliedMute) {
                appliedMute = mask
                try { if (source != null) source.setMuted(mask) else if (!gba) GbsNative.mute(handle, mask) } catch (_: Exception) {}
            }
            return renderRaw(b)
        }
        val engineLabel = when {
            source != null -> Specialized.engineName(rt)
            gba -> "GB Flash Player · agbplay MP2K"
            else -> "GB Flash Player · gbsplay · moteur " + eng.joinToString(",")
        }
        fun describe(sec: Long, heard: Boolean) {
            status.value = engineLabel + " · morceau " + track.value +
                (if (track.params.isNotEmpty()) " " + track.params else "") + " · " + sec + " s · son " + (if (heard) "oui" else "non") +
                (source?.let { " · " + try { it.status() } catch (_: Exception) { "?" } } ?: "")
        }
        if (keyed) {
            val skip = ShortArray(CHUNK * 2)
            try {
                while (source!!.elapsedMs() < (direct!!.second.block - 1) * 1000L / 16) {
                    if (gen != generation || render(skip) <= 0) { source.close(); return }
                }
            } catch (_: Exception) { source?.close(); return }
        }
        val minBuf = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val at = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            // ~0,5 s de réserve : un à-coup du calcul (jeu émulé, ramasse-miettes…) ne s'entend plus
            // (avant : ~90 ms → petits ralentissements et grésillements)
            .setBufferSizeInBytes(maxOf(minBuf * 4, BUFFER_FRAMES * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO) } catch (_: Exception) {}
        val buf = ShortArray(CHUNK * 2)
        var started = false   // la lecture ne démarre qu'une fois la réserve remplie
        var frames = 0L
        // reprise (Jukebox) : le morceau est calculé sans être joué jusqu'à la position gardée
        if (skipSec > 0) {
            val target = skipSec.toLong() * RATE
            try {
                while (frames < target && gen == generation) { val n = render(buf); if (n <= 0) break; frames += n }
            } catch (_: Exception) {}
        }
        var silent = 0L
        var heard = false
        var ended = false
        try {
            while (gen == generation) {
                if (paused) {
                    if (started) at.pause()
                    synchronized(lock) { while (paused && gen == generation) lock.wait(250) }
                    if (gen != generation) break
                    if (started) at.play()
                }
                val n = render(buf)
                if (n <= 0) { ended = true; break }
                val st = _state.value
                val loopForever = st.repeat == RepeatMode.ONE
                // fondu de fin pour une musique qui boucle : sur le tour suivant si la durée de la boucle est
                // connue, sinon sur les 5 dernières secondes des [LOOP_LENGTH_SEC] (de [PENDING_MAX_SEC] si la mesure tourne)
                val pl = plan.get()
                val fallback = if (pending.get()) PENDING_MAX_SEC else LOOP_LENGTH_SEC
                val fadeStart = pl?.get(0) ?: (fallback - 5L) * RATE
                val endAt = pl?.get(1) ?: fallback.toLong() * RATE
                val listenLen = if (pl != null) (endAt / RATE).toInt() else 0
                if (!track.jingle && !loopForever && frames + n > fadeStart) {
                    if (frames >= endAt) { ended = true; break }
                    val span = (endAt - fadeStart).toFloat()
                    for (i in 0 until n) {
                        val g = ((endAt - frames - i) / span).coerceIn(0f, 1f)
                        buf[2 * i] = (buf[2 * i] * g).toInt().toShort()
                        buf[2 * i + 1] = (buf[2 * i + 1] * g).toInt().toShort()
                    }
                }
                // fin d'un jingle : silence prolongé après avoir entendu le morceau
                var peak = 0
                for (i in 0 until n * 2) { val a = kotlin.math.abs(buf[i].toInt()); if (a > peak) peak = a }
                if (peak > 600) { heard = true; silent = 0 } else silent += n
                if (muted.value != 0) silent = 0   // canaux coupés (diagnostic) : pas de « fin » sur un silence voulu
                if (frames % RATE < n) describe(frames / RATE, heard)
                if (heard && silent > RATE * 2L && (track.jingle || !loopForever)) { ended = true; break }
                at.write(buf, 0, n * 2)
                frames += n
                played.set(frames)
                if (!started && frames >= BUFFER_FRAMES * 3 / 4) { at.play(); started = true }
                val newSec = (frames / RATE).toInt()
                if ((newSec != st.positionSec || listenLen != st.loopLength) && gen == generation)
                    _state.value = st.copy(positionSec = newSec, loopLength = listenLen)
            }
        } catch (_: Exception) {
        } finally {
            // morceau très court fini avant d'avoir rempli la réserve : on le joue quand même
            if (ended && !started && frames > 0 && gen == generation) {
                try { at.play(); Thread.sleep(frames * 1000 / RATE + 100) } catch (_: Exception) {}
            }
            try { at.stop() } catch (_: Exception) {}
            at.release()
            when {
                source != null -> source.close()
                gba -> GbaNative.close(handle)
                else -> GbsNative.close(handle)
            }
        }
        if (ended && gen == generation) {
            if (_state.value.repeat == RepeatMode.ONE) { _state.value = _state.value.copy(positionSec = 0); startTrack() }
            else next(auto = true)
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
    }

    private fun requestFocus() {
        val ctx = appCtx ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        am.requestAudioFocus(req)
    }

    private fun abandonFocus() {
        val ctx = appCtx ?: return
        val req = focusRequest ?: return
        (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(req)
        focusRequest = null
    }
}
