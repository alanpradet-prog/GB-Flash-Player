package fr.alanpradet.gbflashplayer.music

import fr.alanpradet.gbflashplayer.i18n.tr
import fr.alanpradet.gbflashplayer.R
import android.content.Context
import fr.alanpradet.gbflashplayer.data.GameEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Un morceau trouvé dans le jeu. [value] = numéro passé au moteur son du jeu. */
data class MusicTrack(val number: Int, val value: Int, val jingle: Boolean, val seconds: Int, val name: String,
                      val params: List<Int> = emptyList())   // moteurs de Smalink : position de reprise (voir Specialized)

/** Bande-son d'un jeu (résultat de la recherche, gardé sur l'appareil). */
data class GameMusic(val key: String, val found: Boolean, val engine: IntArray, val tracks: List<MusicTrack>,
                     val titlesTried: Boolean = false,
                     val route: String = "")   // "" = nos moteurs ; sinon moteur de Smalink (voir Specialized)

/**
 * Moteur choisi pour un jeu (appui long sur la jaquette → Réinitialiser) : AUTO = ordre normal ; SPECIALIZED =
 * seulement les moteurs spécialisés intégrés par Smalink (SameBoy, Game Music Emu, hUGEDriver, Maxmod : profils dédiés,
 * puis recherche SameBoy) ; APP = seulement le moteur de GB Flash Player (gbsplay modifié, agbplay pour la GBA).
 */
enum class EngineChoice { AUTO, SPECIALIZED, APP }

/** État d'une recherche en cours. */
data class ScanState(val phase: String, val percent: Int)

/**
 * [GB Flash Player] Recherche des morceaux d'un jeu (Game Boy / Game Boy Color) et mémoire des résultats
 * (dossier musique/ de l'appli, un fichier par ROM : la recherche ne se fait qu'une fois par jeu).
 * Noms des pistes : « Piste 01 »… renommables, enregistrés dans le même fichier.
 */
object MusicLibrary {
    /** Version de l'algorithme : une nouvelle version relance la recherche des jeux déjà analysés. */
    private const val ALGO = 9
    /** Méthode de recherche des titres (2 : correspondance par numéro de morceau, titres des Pokémon GBA). */
    private const val TITLES_VER = 2
    /** Durée de chaque mesure pendant la liste des morceaux (secondes). */
    private const val MEASURE_SECONDS = 16

    /** Augmente à chaque changement enregistré (recherche finie, titres, réinitialisation) : l'écran se met à jour. */
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private val _scans = MutableStateFlow<Map<String, ScanState>>(emptyMap())
    val scans: StateFlow<Map<String, ScanState>> = _scans.asStateFlow()

    @Volatile private var cancelKey: String? = null

    fun supported(entry: GameEntry): Boolean = entry.rom.extension.lowercase() in setOf("gb", "gbc", "gba")

    /** engine[0] d'un jeu GBA (moteur MP2K lu par agbplay) : pas d'adresse d'appel comme sur Game Boy. */
    const val ENGINE_GBA = -1

    private val gbtKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Clé d'un jeu : empreinte du contenu de la ROM (indépendante du nom du fichier). */
    fun keyOf(rom: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        var gbt = false
        rom.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            // Vérifier la banque fixe pendant le calcul normal de la clé, sans relire le jeu.
            if (!rom.extension.equals("gba", true) && rom.length() >= 32768) {
                java.io.DataInputStream(input).readFully(buf, 0, 16384)
                md.update(buf, 0, 16384)
                gbt = music.GbtDriver.supported(buf)
            }
            while (true) { val n = input.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
        }
        val key = md.digest().joinToString("") { "%02x".format(it) }
        if (gbt) gbtKeys.add(key)
        return key
    }

    /** Même clé, mémorisée (chemin + taille + date) : on ne relit pas la ROM à chaque affichage. */
    private val keyCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun keyCached(rom: File): String =
        keyCache.getOrPut(rom.absolutePath + "|" + rom.length() + "|" + rom.lastModified()) { keyOf(rom) }

    private fun dir(ctx: Context) = File(ctx.filesDir, "musique").apply { mkdirs() }
    private fun fileOf(ctx: Context, key: String) = File(dir(ctx), "$key.json")

    /** Résultat déjà connu (null = jamais analysé, ou analysé par une ancienne version). */
    fun load(ctx: Context, key: String): GameMusic? {
        val f = fileOf(ctx, key)
        if (!f.isFile) return null
        return try {
            val o = JSONObject(f.readText())
            if (o.optInt("algo") != ALGO) return null
            // Rechercher à nouveau uniquement cette révision si elle a été analysée avant GBT.
            if (key == music.Gbt.SANCTUARY_KEY && !o.optBoolean("gbtChecked") &&
                choiceOf(ctx, key) != EngineChoice.APP) return null
            // Conserver les albums déjà nommés. Relancer seulement les échecs antérieurs.
            if (!o.optBoolean("found") && !o.optBoolean("gbtAutoChecked") &&
                key in gbtKeys && choiceOf(ctx, key) != EngineChoice.APP) return null
            val eng = o.getJSONArray("engine").let { a -> IntArray(9) { if (it < a.length()) a.getInt(it) else 0 } }
            val names = o.optJSONObject("names") ?: JSONObject()
            val ta = o.getJSONArray("tracks")
            val tracks = (0 until ta.length()).map { i ->
                val t = ta.getJSONArray(i)
                val v = t.getInt(0)
                MusicTrack(i + 1, v, t.getInt(1) == 1, t.getInt(2), names.optString(v.toString(), tr(R.string.track_default, i + 1)),
                    (3 until t.length()).map { t.getInt(it) })
            }
            // titres déjà cherchés : on réessaie une fois avec la nouvelle méthode (TITLES_VER) si aucun titre n'a été trouvé
            val tried = o.optBoolean("titlesTried", false) &&
                (o.optInt("titlesVer", 0) >= TITLES_VER || (o.optJSONObject("names")?.length() ?: 0) > 0)
            GameMusic(key, o.getBoolean("found"), eng, tracks, tried, o.optString("route", ""))
        } catch (_: Exception) { null }
    }

    private fun save(ctx: Context, m: GameMusic, names: JSONObject, titlesTried: Boolean = false) {
        val o = JSONObject()
        o.put("algo", ALGO)
        if (m.key == music.Gbt.SANCTUARY_KEY) o.put("gbtChecked", true)
        o.put("gbtAutoChecked", true)
        o.put("found", m.found)
        o.put("engine", JSONArray(m.engine.toList()))
        o.put("tracks", JSONArray(m.tracks.map { JSONArray(listOf(it.value, if (it.jingle) 1 else 0, it.seconds) + it.params) }))
        if (m.route.isNotEmpty()) o.put("route", m.route)
        o.put("names", names)
        if (titlesTried) o.put("titlesTried", true)
        fileOf(ctx, m.key).writeText(o.toString())
        _changes.value++
    }

    /** Renomme une piste (nom vide = « Piste NN »). */
    fun rename(ctx: Context, key: String, value: Int, name: String) {
        val f = fileOf(ctx, key)
        val o = try { JSONObject(f.readText()) } catch (_: Exception) { return }
        val names = o.optJSONObject("names") ?: JSONObject()
        if (name.isBlank()) names.remove(value.toString()) else names.put(value.toString(), name.trim())
        o.put("names", names)
        f.writeText(o.toString())
    }

    /**
     * Titres trouvés en ligne (voir [MusicTitles]) : appliqués aux pistes que la personne n'a pas renommées.
     * [titles] = null : pas de titres pour ce jeu (on ne réessaie plus).
     */
    fun applyTitles(ctx: Context, key: String, titles: Map<Int, String>?) {
        val f = fileOf(ctx, key)
        val o = try { JSONObject(f.readText()) } catch (_: Exception) { return }
        val names = o.optJSONObject("names") ?: JSONObject()
        if (titles != null) {
            val ta = o.getJSONArray("tracks")
            for (i in 0 until ta.length()) {
                val value = ta.getJSONArray(i).getInt(0).toString()
                val t = titles[i + 1] ?: continue
                if (!names.has(value)) names.put(value, t)
            }
            o.put("names", names)
        }
        o.put("titlesTried", true)
        o.put("titlesVer", TITLES_VER)
        f.writeText(o.toString())
    }

    fun cancel(key: String) { cancelKey = key }

    private fun setScan(key: String, s: ScanState?) {
        _scans.value = if (s == null) _scans.value - key else _scans.value + (key to s)
    }

    /**
     * Cherche les morceaux du jeu (une à quelques minutes selon le jeu et l'appareil). Retourne le résultat,
     * enregistré ; null si annulé. Une seule recherche à la fois (verrou).
     */
    suspend fun scan(ctx: Context, key: String, rom: File): GameMusic? = withContext(Dispatchers.Default) {
        synchronized(this@MusicLibrary) {
            cancelKey = null
            try {
                setScan(key, ScanState(tr(R.string.scan_engine), 0))
                val bytes = rom.readBytes()
                val gba = rom.extension.equals("gba", true)
                val choice = choiceOf(ctx, key)
                // 1) profils dédiés de Smalink (Zelda LADX / Oracles, Tetris, GB Studio, homebrews GBA Butano)
                val ded = if (choice == EngineChoice.APP) null
                    else try { Specialized.dedicated(ctx, bytes, md5Of(bytes), gba) { cancelKey == key } } catch (_: Exception) { null }
                if (cancelKey == key) return@synchronized null
                if (ded != null) return@synchronized saveRoute(ctx, key, ded)
                if (gba) return@synchronized scanGba(ctx, key, bytes)   // GBA du commerce : agbplay (le même chez Smalink)
                // moteurs de Smalink forcés, ou moteur son pour lequel sa recherche SameBoy fait mieux que la nôtre
                // (vérifié par Smalink : DuckTales 2 / Make Software) : sa recherche d'abord
                val smalinkFirst = choice == EngineChoice.AUTO &&
                    (try { MusicDb.lookup(ctx, rom)?.engine } catch (_: Exception) { null }) in SMALINK_FIRST
                if (smalinkFirst) lastResort(ctx, key, bytes)?.let { return@synchronized it }
                if (cancelKey == key) return@synchronized null
                if (choice == EngineChoice.SPECIALIZED) {
                    lastResort(ctx, key, bytes)?.let { return@synchronized it }
                    if (cancelKey == key) return@synchronized null
                    val none = GameMusic(key, false, IntArray(9), emptyList())
                    save(ctx, none, JSONObject())
                    return@synchronized none
                }
                // Moteur Make Software (DuckTales 2…) : liste exacte lue dans la ROM, le jeu ne tourne pas
                run {
                    val mk = IntArray(128); val me = IntArray(9)
                    val km = try { GbsNative.makeSongs(bytes, me, mk) } catch (_: Throwable) { 0 }
                    if (km >= 2) {
                        val out = IntArray(3 * 128)
                        val nm = GbsNative.listValues(bytes, me, mk.copyOf(km), MEASURE_SECONDS, out) { step, total ->
                            setScan(key, ScanState(tr(R.string.scan_list), step * 100 / maxOf(1, total)))
                            cancelKey == key
                        }
                        if (nm < 0) return@synchronized null
                        if (nm > 0) {
                            val tracks = (0 until nm).map { i ->
                                MusicTrack(i + 1, out[i * 3], out[i * 3 + 1] == 1, out[i * 3 + 2], tr(R.string.track_default, i + 1))
                            }
                            val m = GameMusic(key, true, me, tracks)
                            save(ctx, m, JSONObject())
                            return@synchronized m
                        }
                    }
                }
                val engine = IntArray(9)
                val r = GbsNative.discover(bytes, engine) { step, total ->
                    setScan(key, ScanState(tr(R.string.scan_engine), (step * 30 / maxOf(1, total)).coerceAtMost(30)))
                    cancelKey == key
                }
                if (r < 0) return@synchronized null
                if (r == 0) {
                    // 3) dernier recours : recherche générique SameBoy de Smalink
                    if (choice == EngineChoice.AUTO && !smalinkFirst) lastResort(ctx, key, bytes)?.let { return@synchronized it }
                    val m = GameMusic(key, false, engine, emptyList())
                    save(ctx, m, JSONObject())
                    return@synchronized m
                }
                val out = IntArray(3 * 256)
                // Jeu connu de la base GB2MID avec un moteur qu'on sait lire : liste EXACTE des musiques
                val db = MusicDb.lookup(ctx, rom)
                var n = 0
                var known = false
                // Moteur Game Freak 1re génération : jeu de la base, ou jeu absent de la base (version modifiée,
                // colorisée…) — alors les banques de sons sont cherchées dans la ROM (le C vérifie le moteur).
                if (db == null || (db.engine == "Game_Freak" && db.banks.isNotEmpty())) {
                    val values = IntArray(256)
                    val eng2 = engine.copyOf()
                    val orig = engine.copyOf()
                    val k = GbsNative.gameFreak1Songs(bytes, eng2, (db?.banks ?: emptyList()).toIntArray(), values)
                    // hors base : au moins 10 musiques dans les tables, sinon ce n'est pas ce moteur
                    if (k >= (if (db == null) 10 else 1)) {
                        eng2.copyInto(engine)
                        known = true
                        n = GbsNative.listValues(bytes, engine, values.copyOf(k), MEASURE_SECONDS, out) { step, total ->
                            setScan(key, ScanState(tr(R.string.scan_list), 30 + step * 70 / maxOf(1, total)))
                            cancelKey == key
                        }
                        // rien d'audible : on revient à la recherche automatique avec le moteur d'origine
                        if (n == 0) { known = false; eng2.fill(0); orig.copyInto(engine) }
                    }
                }
                if (!known) n = GbsNative.listTracks(bytes, engine, MEASURE_SECONDS, out) { step, _ ->
                    // la liste s'arrête d'elle-même après le dernier morceau (souvent bien avant 256)
                    setScan(key, ScanState(tr(R.string.scan_songs), 30 + (step * 70 / 128).coerceAtMost(69)))
                    cancelKey == key
                }
                if (n < 0) return@synchronized null
                if (n == 0 && choice == EngineChoice.AUTO && !smalinkFirst) lastResort(ctx, key, bytes)?.let { return@synchronized it }
                val tracks = (0 until n).map { i ->
                    MusicTrack(i + 1, out[i * 3], out[i * 3 + 1] == 1, out[i * 3 + 2], tr(R.string.track_default, i + 1))
                }
                // Titres connus d'avance (Pokémon Rouge / Bleu) : pas besoin d'aller les chercher en ligne
                val builtIn = if (known) Gen1Titles.forValues(tracks.map { it.value }) else null
                if (builtIn != null) {
                    val names = JSONObject()
                    builtIn.forEach { (v, t) -> names.put(v.toString(), t) }
                    val named = tracks.map { t -> builtIn[t.value]?.let { t.copy(name = it) } ?: t }
                    val m = GameMusic(key, true, engine, named, true)
                    save(ctx, m, names, titlesTried = true)
                    return@synchronized m
                }
                val m = GameMusic(key, tracks.isNotEmpty(), engine, tracks)
                save(ctx, m, JSONObject())
                m
            } catch (e: Throwable) {
                null
            } finally {
                setScan(key, null)
            }
        }
    }

    /** Moteurs son (base GB2MID) pour lesquels la recherche SameBoy de Smalink passe avant la nôtre. */
    private val SMALINK_FIRST = emptySet<String>()   // Make_Software (DuckTales 2) : lu exactement par notre moteur depuis le 13/12

    private fun choicePrefs(ctx: Context) = ctx.getSharedPreferences("musique_moteur", Context.MODE_PRIVATE)

    /** Moteur choisi pour ce jeu (gardé même quand la bande-son est réinitialisée). */
    fun choiceOf(ctx: Context, key: String): EngineChoice =
        when (val v = choicePrefs(ctx).getString(key, null)) {
            "SMALINK", "GBREW" -> EngineChoice.SPECIALIZED   // anciens noms (13/12)
            "ALAN" -> EngineChoice.APP
            else -> runCatching { EngineChoice.valueOf(v ?: "") }.getOrDefault(EngineChoice.AUTO)
        }

    fun setChoice(ctx: Context, key: String, c: EngineChoice) {
        choicePrefs(ctx).edit().apply { if (c == EngineChoice.AUTO) remove(key) else putString(key, c.name) }.apply()
    }

    private fun md5Of(b: ByteArray) = MessageDigest.getInstance("MD5").digest(b).joinToString("") { "%02x".format(it) }

    private fun saveRoute(ctx: Context, key: String, r: Pair<String, List<MusicTrack>>): GameMusic {
        val names = JSONObject()
        r.second.forEach { names.put(it.value.toString(), it.name) }   // noms donnés par le moteur (ex. titres LADX)
        val m = GameMusic(key, true, IntArray(9), r.second, true, r.first)
        save(ctx, m, names, titlesTried = true)
        return m
    }

    private fun lastResort(ctx: Context, key: String, bytes: ByteArray): GameMusic? {
        val r = try {
            Specialized.generic(ctx, bytes, { p -> setScan(key, ScanState(p, 50)) }) { cancelKey == key }
        } catch (_: Exception) { null }
        if (r == null || cancelKey == key) return null
        // recherche générique : le moteur ne connaît pas les titres (« Audio du démarrage », « Extrait 2 »…) →
        // « Piste NN » comme nos moteurs, et titres cherchés ensuite comme pour eux
        val named = r.second.map { it.copy(name = tr(R.string.track_default, it.number)) }
        val m = GameMusic(key, true, IntArray(9), named, false, r.first)
        save(ctx, m, JSONObject())
        return m
    }

    /** Jeu GBA : la table des morceaux MP2K est lue directement (pas besoin de faire tourner le jeu). */
    private fun scanGba(ctx: Context, key: String, bytes: ByteArray): GameMusic? {
        val out = IntArray(3 * 1024)
        val n = GbaNative.listMusic(bytes, MEASURE_SECONDS, out) { step, total ->
            setScan(key, ScanState(tr(R.string.scan_list), step * 100 / maxOf(1, total)))
            cancelKey == key
        }
        if (n < 0 && cancelKey == key) return null
        var raw = (0 until maxOf(0, n)).map { i -> Triple(out[i * 3], out[i * 3 + 1] == 1, out[i * 3 + 2]) }
        // Pokémon GBA connus : seulement leurs musiques (constantes MUS_ des désassemblages pret). Sur Saphir, le lecteur
        // de musique joue aussi des sons qui ne sont pas des musiques (Smalink) ; les musiques sont à partir de ~350.
        GbaTitles.musicIds(bytes)?.let { ids ->
            val kept = raw.filter { (v, _, _) -> (v ushr 16) == 0 && (v and 0xFFFF) in ids }
            if (kept.size * 2 >= raw.size || kept.size >= 20) raw = kept
        }
        val tracks = raw.mapIndexed { i, (v, j, sec) -> MusicTrack(i + 1, v, j, sec, tr(R.string.track_default, i + 1)) }
        val engine = IntArray(9).also { it[0] = ENGINE_GBA }
        val m = GameMusic(key, tracks.isNotEmpty(), engine, tracks)
        save(ctx, m, JSONObject())
        return m
    }

    /** Oublie le résultat (pour relancer la recherche). */
    fun forget(ctx: Context, key: String) { fileOf(ctx, key).delete(); _changes.value++ }
}
