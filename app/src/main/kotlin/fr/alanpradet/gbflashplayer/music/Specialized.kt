package fr.alanpradet.gbflashplayer.music

import android.content.Context
import music.CallDriver
import music.GbtDriver
import fr.alanpradet.gbflashplayer.R
import fr.alanpradet.gbflashplayer.i18n.tr
import music.LibraryIndex
import music.Playlist
import music.SongTables
import java.util.function.BooleanSupplier

/**
 * [GB Flash Player] Moteurs de musique spécialisés de Smalink (GBRew.fr, GBMusicTest, module :music) :
 * - profils dédiés, essayés EN PREMIER : Zelda Link's Awakening DX (libgme, 97 titres), Zelda Oracle of Ages /
 *   Seasons, Tetris (SameBoy), jeux GB Studio (hUGEDriver, GBT Player), homebrews GBA Butano (Maxmod) ;
 * - recherche générique SameBoy (tables GB2MID, puis appels), essayée EN DERNIER, si notre moteur ne trouve rien.
 * Pokémon Rouge / Bleu (profil KANTO) et les jeux GBA du commerce (MP2K) restent sur nos moteurs (titres,
 * versions modifiées). Route enregistrée avec le jeu : "" = nos moteurs (gbsplay / libgbfpgba).
 */
internal object Specialized {
    /** Logiciel GB Studio connu pour demander le pilote hUGE (Chantey). */
    private const val CHANTEY = "143e55a9a06d8be60f0e16329a387091"

    private fun catalog(ctx: Context) = ctx.assets.open("gb2mid.tsv").use { SongTables.Catalog(it) }

    private fun playlist(ctx: Context, data: ByteArray, route: String) =
        if (route == "HUGE") Playlist(data, null, "HUGE", ctx.assets.open("huge.bin").use { it.readBytes() }).apply {
            legacyDriver = ctx.assets.open("huge-legacy.bin").use { it.readBytes() }
        } else Playlist(data, if (route.startsWith("APU/")) catalog(ctx) else null, route)

    private fun tracksOf(items: List<Playlist.Track>): List<MusicTrack> = items.mapIndexed { i, t ->
        MusicTrack(i + 1, i, false, 0, t.label, listOf(t.id, t.block, t.hit, t.index, t.inputEnd))
    }

    /** Profil dédié (1er essai). null = aucun : on passe à nos moteurs. */
    fun dedicated(ctx: Context, data: ByteArray, md5: String, gba: Boolean, cancel: BooleanSupplier = BooleanSupplier { false }): Pair<String, List<MusicTrack>>? {
        val route = if (gba) {
            LibraryIndex().findGba("", data.size.toLong()) { data }     // seulement "MAXMOD" (homebrews Butano)
        } else {
            if (data.size < 32768) return null
            if (md5 != CHANTEY && GbtDriver.supported(data) && !music.Gbt.matches(data)) {
                val songs = GbtDriver.discover(data, cancel)
                if (songs.isNotEmpty()) return "GBT_AUTO" to tracksOf(songs).map {
                    if (it.name.isEmpty()) it.copy(name = tr(R.string.track_default, it.number)) else it
                }
            }
            if (md5 == CHANTEY) "HUGE" else LibraryIndex.direct(data)?.takeIf { it != "KANTO" }
        } ?: return null
        val tracks = tracksOf(playlist(ctx, data, route).tracks)
        return if (tracks.isEmpty()) null else route to tracks
    }

    /** Recherche générique SameBoy (dernier recours, après nos moteurs). */
    fun generic(ctx: Context, data: ByteArray, phase: (String) -> Unit, cancel: BooleanSupplier): Pair<String, List<MusicTrack>>? {
        if (data.size < 32768) return null
        val tables = catalog(ctx).lookup(data)
        phase("SameBoy…")
        val start = music.RomAudio.probe(data, intArrayOf(), cancel)
        if (start < 0 || cancel.asBoolean) return null
        if (tables.watch().isNotEmpty()) {
            val list = Playlist(data, catalog(ctx), "APU/$start")
            list.discover(false, cancel)
            if (list.tracks.size > 1) return "APU/$start" to tracksOf(list.tracks)
        }
        if (cancel.asBoolean) return null
        val calls = CallDriver.discover(data, start, cancel)
        return if (calls.size > 1) "CALL" to tracksOf(calls) else null
    }

    /** Nom du moteur réellement utilisé pour une route (moteurs existants, intégrés par Smalink). */
    fun engineName(route: String): String = when {
        route == "GBT" || route == "GBT_AUTO" -> "GBT Player · SameBoy"
        route == "MAXMOD" -> "Maxmod"
        route == "HUGE" -> "hUGEDriver · SameBoy"
        route == "AGES" || route == "SEASONS" || route == "TETRIS" || route == "CALL" || route.startsWith("APU/") -> "SameBoy"
        else -> "Game Music Emu (GBS)"   // Zelda Link's Awakening DX
    } + " · " + route

    /** Durée d'un tour (intro + boucle) en secondes, ou -1 si inconnue : hUGEDriver, Maxmod et GBT Player (GB Studio, GBDK, RGBDS). */
    fun passSeconds(ctx: Context, data: ByteArray, route: String, track: MusicTrack): Double {
        if (route != "HUGE" && route != "MAXMOD" && route != "GBT" && route != "GBT_AUTO") return -1.0
        val p = track.params
        val t = Playlist.Track(p[0], p[1], p[2], p[3], p[4], track.name)
        return try { if (route == "GBT_AUTO") GbtDriver.passSeconds(data, t) else playlist(ctx, data, route).passSeconds(t) }
        catch (_: Exception) { -1.0 }
    }

    /** Ouvre la lecture d'un morceau trouvé par un de ces moteurs. */
    fun open(ctx: Context, data: ByteArray, route: String, track: MusicTrack): Pair<music.AudioSource, Playlist.Track> {
        val p = track.params
        val t = Playlist.Track(p[0], p[1], p[2], p[3], p[4], track.name)
        if (route == "GBT_AUTO") return GbtDriver.open(data, t) to t
        return if (route == "CALL") CallDriver.open(data, t) to t else playlist(ctx, data, route).open(t) to t
    }
}
