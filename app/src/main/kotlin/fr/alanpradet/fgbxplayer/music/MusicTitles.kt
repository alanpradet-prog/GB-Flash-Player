package fr.alanpradet.fgbxplayer.music

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

/**
 * [GB Flash Player] Titres des morceaux, lus sur la fiche du jeu chez Zophar's Domain (section Game Boy GBS).
 * On ne lit QUE le texte de la page (numéro, titre, durée) : aucun fichier de musique n'est téléchargé, rien n'est
 * inclus dans l'appli. Les titres sont enregistrés sur l'appareil de la personne (dans le fichier du jeu).
 *
 * Sécurité : les titres ne sont appliqués que si la fiche correspond à NOS pistes (même nombre de morceaux, à une près,
 * et les jingles — morceaux courts — aux mêmes places). Sinon on garde « Piste NN ». Hors ligne : rien ne change, on
 * réessaiera plus tard.
 */
object MusicTitles {
    private const val BASE = "https://www.zophar.net/music/gameboy-gbs"
    private const val UA = "GBFlashPlayer (Android; titres des pistes uniquement)"

    data class Row(val number: Int, val title: String, val seconds: Int)

    /** Résultat : titres par numéro de piste (1 = première), null = pas de fiche ou pas de correspondance, exception = réseau. */
    suspend fun fetch(ctx: Context, gameTitle: String, tracks: List<MusicTrack>): Map<Int, String>? = withContext(Dispatchers.IO) {
        val slug = findSlug(ctx, gameTitle) ?: return@withContext null
        val html = get("$BASE/$slug") ?: return@withContext null
        val rows = parseRows(html)
        if (rows.isEmpty() || !matches(rows, tracks)) return@withContext null
        rows.associate { it.number to it.title }
    }

    // ------------------------------------------------------------ fiche du jeu
    internal fun parseRows(html: String): List<Row> {
        val out = ArrayList<Row>()
        // Découpage sur chaque « <tr » (pas besoin de « </tr> » : une ligne d'en-tête mal fermée avalait la piste 1)
        val trStart = Regex("<tr[\\s>]", RegexOption.IGNORE_CASE)
        val num = Regex("^(\\d{1,3})\\.?$")
        val time = Regex("^(\\d{1,2}):(\\d{2})$")
        val starts = trStart.findAll(html).map { it.range.first }.toList()
        for ((k, st) in starts.withIndex()) {
            val chunk = html.substring(st, if (k + 1 < starts.size) starts[k + 1] else html.length)
            val cells = Regex("<t[dh][^>]*>(.*?)(?=</t[dh]>|<t[dh][\\s>]|</tr>|$)", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .findAll(chunk).map { clean(it.groupValues[1]) }.toList()
            if (cells.size < 3) continue
            val n = num.find(cells[0])?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val t = cells.firstNotNullOfOrNull { c -> time.find(c) } ?: continue
            val title = cells[1].ifBlank { continue }
            out.add(Row(n, title, t.groupValues[1].toInt() * 60 + t.groupValues[2].toInt()))
        }
        return out
    }

    /** Même nombre de pistes (à une près) et jingles aux mêmes places (au moins 70 % en commun). */
    internal fun matches(rows: List<Row>, tracks: List<MusicTrack>): Boolean {
        val maxNum = rows.maxOf { it.number }
        if (kotlin.math.abs(maxNum - tracks.size) > 1) return false
        val ourShort = tracks.filter { it.jingle }.map { it.number }.toSet()
        val theirShort = rows.filter { it.seconds in 1..20 }.map { it.number }.toSet()
        if (ourShort.isEmpty() && theirShort.isEmpty()) return true
        val union = (ourShort + theirShort).size
        val common = (ourShort intersect theirShort).size
        return union > 0 && common * 10 >= union * 7
    }

    // ------------------------------------------------------------ trouver la fiche du jeu
    private fun slugify(s: String): String {
        val n = Normalizer.normalize(s.substringBefore(" (").lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return n.replace("&", " and ").replace("'", "").replace(Regex("[^a-z0-9]+"), "-").trim('-')
    }

    /** 1) adresse devinée d'après le nom ; 2) sinon, index des fiches (téléchargé une fois, gardé 30 jours). */
    private fun findSlug(ctx: Context, gameTitle: String): String? {
        val guess = slugify(gameTitle)
        if (guess.isBlank()) return null
        if (head("$BASE/$guess")) return guess
        val index = loadIndex(ctx) ?: return null
        val alt = guess.replace(Regex("-2$"), "-ii").replace(Regex("-3$"), "-iii").replace(Regex("-4$"), "-iv")
        if (index.containsKey(alt)) return alt
        return index.keys.firstOrNull { it.startsWith("$guess-") }
    }

    private fun loadIndex(ctx: Context): Map<String, String>? {
        val f = File(ctx.filesDir, "musique/zophar_index.json")
        if (f.isFile && System.currentTimeMillis() - f.lastModified() < 30L * 24 * 3600 * 1000) {
            try {
                val o = JSONObject(f.readText())
                return o.keys().asSequence().associateWith { o.getString(it) }
            } catch (_: Exception) {}
        }
        val map = LinkedHashMap<String, String>()
        val link = Regex("href=\"(?:https?://www\\.zophar\\.net)?/music/gameboy-gbs/([a-z0-9\\-]+)\"[^>]*>([^<]{1,120})<", RegexOption.IGNORE_CASE)
        for (page in 1..12) {
            val html = get("$BASE?page=$page") ?: break
            val before = map.size
            for (m in link.findAll(html)) map.putIfAbsent(m.groupValues[1].lowercase(), clean(m.groupValues[2]))
            if (map.size == before) break
        }
        if (map.isEmpty()) return null
        f.parentFile?.mkdirs()
        f.writeText(JSONObject(map as Map<*, *>).toString())
        return map
    }

    // ------------------------------------------------------------ réseau / texte
    private fun open(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000; readTimeout = 12000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
        }

    /** Page HTML, null si absente ; une coupure réseau lève une exception (on réessaiera). */
    private fun get(url: String): String? {
        val c = open(url, "GET")
        try {
            if (c.responseCode != 200) return null
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun head(url: String): Boolean {
        val c = open(url, "HEAD")
        try { return c.responseCode == 200 } finally { c.disconnect() }
    }

    private fun clean(s: String): String {
        val noTags = s.replace(Regex("<[^>]+>"), " ")
        return android.text.Html.fromHtml(noTags, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("\\s+"), " ").trim()
    }
}
