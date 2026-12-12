package fr.alanpradet.fgbxplayer.music

import android.content.Context
import java.io.File
import java.util.zip.CRC32

/**
 * [GB Flash Player] Base des jeux de GB2MID (© turboboy215, GPL v3 — https://github.com/turboboy215/GB2MID) :
 * pour ~3 400 ROM Game Boy / Game Boy Color reconnues par leur CRC32, le moteur son utilisé et les banques où se
 * trouve la musique. Fichier assets/musique/gb2mid_jeux.tsv (crc32, moteur, banques en hexa numérotées à partir de 1,
 * partie, nom). Sert à choisir la bonne façon de lister les morceaux (ex. Pokémon 1re génération).
 */
object MusicDb {
    data class Entry(val engine: String, val banks: List<Int>, val name: String)

    @Volatile private var index: Map<String, Entry>? = null

    private fun load(ctx: Context): Map<String, Entry> {
        index?.let { return it }
        val map = HashMap<String, Entry>(4096)
        try {
            ctx.assets.open("musique/gb2mid_jeux.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    if (line.startsWith("#") || line.isBlank()) return@forEach
                    val c = line.split('\t')
                    if (c.size < 5) return@forEach
                    // banques : hexa, numérotées à partir de 1 dans GB2MID -> numéro réel = valeur - 1
                    val banks = c[2].split(',').mapNotNull { it.trim().toIntOrNull(16)?.minus(1) }.filter { it >= 0 }
                    map.putIfAbsent(c[0].lowercase(), Entry(c[1], banks, c[4]))   // 1re partie = musique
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
