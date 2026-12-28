package fr.alanpradet.gbflashplayer.music

import android.content.Context
import java.io.File
import java.util.zip.CRC32

/**
 * [GB Flash Player] Base des jeux de GB2MID (© turboboy215, GPL v3 — https://github.com/turboboy215/GB2MID) :
 * pour ~3 400 ROM Game Boy / Game Boy Color reconnues par leur CRC32, le moteur son utilisé et les banques où se
 * trouve la musique. Fichier assets/gb2mid.tsv du module :music (Smalink, music/catalog.py) : crc32, moteur, banques en hexa numérotées à partir de 1,
 * partie, nom). Sert à choisir la bonne façon de lister les morceaux (ex. Pokémon 1re génération).
 */
object MusicDb {
    data class Entry(val engine: String, val banks: List<Int>, val name: String)

    @Volatile private var index: Map<String, Entry>? = null

    private fun load(ctx: Context): Map<String, Entry> {
        index?.let { return it }
        val map = HashMap<String, Entry>(4096)
        try {
            ctx.assets.open("gb2mid.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    if (line.startsWith("#") || line.isBlank()) return@forEach
                    val c = line.split('\t')
                    if (c.size < 6) return@forEach
                    // banques : hexa, numérotées à partir de 1 dans GB2MID -> numéro réel = valeur - 1
                    val banks = c[2].split(',').mapNotNull { it.trim().toIntOrNull(16)?.minus(1) }.filter { it >= 0 }
                    map.putIfAbsent(c[0].lowercase(), Entry(c[1], banks, c[5]))   // 1re partie = musique
                }
            }
        } catch (_: Exception) { }
        index = map
        return map
    }

    fun crc32Of(rom: File): String {
        val crc = CRC32()
        rom.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n <= 0) break; crc.update(buf, 0, n) }
        }
        return "%08x".format(crc.value)
    }

    fun lookup(ctx: Context, rom: File): Entry? = try { load(ctx)[crc32Of(rom)] } catch (_: Exception) { null }
}

/**
 * [GB Flash Player] Titres des musiques de Pokémon Rouge / Bleu (toutes langues : mêmes numéros de musique).
 * Numéro = (banque << 8) | n° du son, d'après le désassemblage pret/pokered (constants/music_constants.asm) ; titres
 * de la bande originale (ceux de la fiche Zophar « Pokemon Blue ») ; le lieu où joue chaque musique vient de
 * pokered data/maps/songs.asm. Appliqués SEULEMENT si toutes les musiques du jeu sont trouvées (voir [forValues]).
 */
object Gen1Titles {
    private val RB = linkedMapOf(
        0x2BA to "Pallet Town's Theme", 0x2BD to "Pokemon Center", 0x2C0 to "Pokemon Gym",
        0x2C3 to "Pewter City's Theme", 0x2C7 to "Cerulean City's Theme", 0x2CA to "Celadon City's Theme",
        0x2CD to "Cinnabar Island's Theme", 0x2D0 to "Vermilion City's Theme", 0x2D4 to "Lavender Town's Theme",
        0x2D8 to "St. Anne", 0x2DB to "Professor Oak", 0x2DE to "Rival Appears", 0x2E1 to "Guide",
        0x2E5 to "Safari Zone", 0x2E8 to "Pokemon Recovery",
        0x2EB to "The Road to Viridian City ~ from Pallet", 0x2EF to "To Bill's Origin ~ From Cerulean",
        0x2F3 to "The Road to Cerulean ~ from Mt. Moon", 0x2F7 to "The Road to Lavender Town ~ from Vermilion",
        0x2FB to "The Last Road",
        0x8EA to "Battle (VS Gym Leader)", 0x8ED to "Battle (VS Trainer)", 0x8F0 to "Battle (VS Wild Pokemon)",
        0x8F3 to "Last Battle (VS Rival)", 0x8F6 to "Victory (VS Trainer)", 0x8F9 to "Victory (VS Wild Pokemon)",
        0x8FC to "Victory (VS Gym Leader)",
        0x1FC3 to "Opening (part 2)", 0x1FC7 to "Ending", 0x1FCA to "Into the Hall", 0x1FCD to "Oak Research Lab",
        0x1FD0 to "Jigglypuff's Song", 0x1FD2 to "Cycling", 0x1FD6 to "Ocean", 0x1FD9 to "Casino",
        0x1FDC to "Opening (part 1)", 0x1FE0 to "Team Rocket Hideout", 0x1FE4 to "Viridian Forest",
        0x1FE8 to "Mt. Moon Cave", 0x1FEC to "Pokemon Mansion", 0x1FF0 to "Pokemon Tower", 0x1FF3 to "Sylph Company",
        0x1FF6 to "Trainer Appears (Bad Guy Version)", 0x1FF9 to "Trainer Appears (Girl Version)",
        0x1FFC to "Trainer Appears (Boy Version)",
    )

    /** Pokémon Jaune (pret/pokeyellow) : banques 2 et 8 identiques, banque 0x1F décalée, 4e banque 0x20. */
    private val Y = LinkedHashMap<Int, String>().apply {
        RB.forEach { (v, t) -> if (v < 0x1F00) put(v, t) }
        putAll(linkedMapOf(
            0x1FC3 to "Opening (part 2)", 0x1FC7 to "Ending", 0x1FCA to "Into the Hall", 0x1FCD to "Oak Research Lab",
            0x1FD0 to "Jigglypuff's Song", 0x1FD2 to "Cycling", 0x1FD6 to "Ocean", 0x1FD9 to "Casino",
            0x1FDC to "Opening (part 1)", 0x1FDF to "Team Rocket Hideout", 0x1FE3 to "Viridian Forest",
            0x1FE7 to "Mt. Moon Cave", 0x1FEB to "Pokemon Mansion", 0x1FEF to "Pokemon Tower", 0x1FF2 to "Sylph Company",
            0x1FF5 to "Trainer Appears (Bad Guy Version)", 0x1FF8 to "Trainer Appears (Girl Version)",
            0x1FFB to "Trainer Appears (Boy Version)",
            0x2099 to "Surfing Pikachu", 0x209C to "Jessie & James Appear", 0x209F to "Unused Song", 0x20A3 to "GB Printer",
        ))
    }

    /**
     * Titres par numéro de musique, si le jeu contient TOUTES les musiques de Rouge / Bleu ou de Jaune (une version
     * modifiée peut en avoir en plus : celles-là gardent « Piste NN »). Sinon null.
     */
    fun forValues(values: List<Int>): Map<Int, String>? {
        val set = values.toSet()
        return when {
            set.containsAll(Y.keys) -> Y
            set.containsAll(RB.keys) -> RB
            else -> null
        }
    }
}
