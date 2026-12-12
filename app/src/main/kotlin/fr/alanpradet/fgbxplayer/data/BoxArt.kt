package fr.alanpradet.fgbxplayer.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Jaquettes Libretro Thumbnails — même logique que GB Flash Player PC.
 *
 * 1. SHA1 du header ROM (0x000–0x180, comme FlashGBX)
 * 2. Entrée dans db_DMG.json / db_AGB.json → champs "gn" + "ne" (No-Intro)
 * 3. URL Named_Boxarts sur thumbnails.libretro.com
 */
object BoxArt {
    private const val TAG = "GBFlashPlayer-BoxArt"
    private const val LIBRETRO_BASE = "https://thumbnails.libretro.com"
    private const val GITHUB_RAW = "https://raw.githubusercontent.com/libretro-thumbnails"
    private const val TIMEOUT_MS = 12_000
    private const val MISS_RETRY_MS = 7L * 24 * 3600 * 1000
    private const val HEADER_LEN = 0x180

    private val FORBIDDEN = Regex("""[&*/:`<>?\\|"]""")

    @Volatile private var dbDmg: JSONObject? = null
    @Volatile private var dbAgb: JSONObject? = null

    private fun loadDb(ctx: Context, assetName: String): JSONObject? {
        return try {
            ctx.assets.open(assetName).use { input ->
                val text = input.bufferedReader(Charsets.UTF_8).readText()
                JSONObject(text)
            }
        } catch (e: Exception) {
            Log.e(TAG, "DB $assetName introuvable dans assets/ : ${e.message}")
            null
        }
    }

    private fun dbFor(ctx: Context, ext: String): JSONObject? {
        return if (ext.equals("gba", true)) {
            if (dbAgb == null) dbAgb = loadDb(ctx, "db_AGB.json")
            dbAgb
        } else {
            if (dbDmg == null) dbDmg = loadDb(ctx, "db_DMG.json")
            dbDmg
        }
    }

    /** SHA1 hex du header (octets 0..0x180), comme RomFileDMG / RomFileAGB. */
    fun headerSha1(rom: File): String? {
        if (!rom.isFile || rom.length() < HEADER_LEN) return null
        return try {
            val buf = ByteArray(HEADER_LEN)
            rom.inputStream().use { it.read(buf) }
            val md = MessageDigest.getInstance("SHA-1")
            md.digest(buf).joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            Log.w(TAG, "headerSha1: ${e.message}")
            null
        }
    }

    data class DbEntry(val gn: String, val ne: String, val region: String = "") {
        val fullName: String get() = if (ne.isBlank()) gn else "$gn $ne".trim()
        val displayName: String get() = gn.ifBlank { fullName }
    }

    /** Recherche par SHA1 header (cartouche branchée ou fichier ROM). */
    fun lookupBySha1(ctx: Context, sha1: String, gba: Boolean): DbEntry? {
        if (sha1.isBlank()) return null
        val db = dbFor(ctx, if (gba) "gba" else "gb") ?: return null
        if (!db.has(sha1)) {
            Log.d(TAG, "Pas d'entrée DB pour sha1=$sha1")
            return null
        }
        return try {
            val o = db.getJSONObject(sha1)
            DbEntry(o.optString("gn", ""), o.optString("ne", ""), o.optString("rg", ""))
        } catch (e: Exception) {
            null
        }
    }

    /** Référence No-Intro de la ROM complète (CRC32, taille en octets) pour une empreinte d'en-tête, ou null. */
    fun referenceFor(ctx: Context, sha1: String, gba: Boolean): Pair<Long, Int>? {
        if (sha1.isBlank()) return null
        val db = dbFor(ctx, if (gba) "gba" else "gb") ?: return null
        if (!db.has(sha1)) return null
        return try {
            val o = db.getJSONObject(sha1)
            if (!o.has("rc") || !o.has("rs")) null else (o.getLong("rc") and 0xFFFFFFFFL) to o.getInt("rs")
        } catch (_: Exception) { null }
    }

    /** Empreinte d'en-tête d'une ROM en mémoire (même calcul que [headerSha1]). */
    fun headerSha1Of(rom: ByteArray): String {
        if (rom.size < HEADER_LEN) return ""
        val md = MessageDigest.getInstance("SHA-1")
        md.update(rom, 0, HEADER_LEN)
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Recherche dans la base FlashGBX (même clé que le PC). */
    fun lookup(ctx: Context, rom: File): DbEntry? {
        val sha = headerSha1(rom) ?: return null
        return lookupBySha1(ctx, sha, rom.extension.equals("gba", true))
    }

    /** Nom affiché : base No-Intro si trouvée, sinon nom de fichier nettoyé. */
    fun displayName(ctx: Context, rom: File, fallbackFileName: String): String {
        val entry = lookup(ctx, rom)
        if (entry != null && entry.gn.isNotBlank()) return entry.gn
        return fallbackDisplayName(fallbackFileName)
    }

    fun fallbackDisplayName(raw: String): String {
        var n = raw.trim()
        n = n.replace(Regex("""\.(gb|gbc|gba)$""", RegexOption.IGNORE_CASE), "")
        n = n.replace(Regex("""_[0-9A-Fa-f]{4}$"""), "")
        n = n.replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return n.ifBlank { raw }
    }

    private fun libretroFilename(entry: DbEntry): String =
        FORBIDDEN.replace(entry.fullName, "_")

    private fun systemsFor(ext: String, ne: String): List<String> = when {
        ext.equals("gba", true) -> listOf("Nintendo - Game Boy Advance")
        "CGB" in ne.uppercase() -> listOf("Nintendo - Game Boy Color", "Nintendo - Game Boy")
        ext.equals("gbc", true) -> listOf("Nintendo - Game Boy Color", "Nintendo - Game Boy")
        else -> listOf("Nintendo - Game Boy", "Nintendo - Game Boy Color")
    }

    private fun cacheKey(shaOrName: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        return md.digest(shaOrName.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(20)
    }

    private fun cacheDir(ctx: Context): File =
        File(ctx.filesDir, "boxart").apply { mkdirs() }

    fun cachedPath(ctx: Context, rom: File): File? {
        val sha = headerSha1(rom) ?: return null
        val png = File(cacheDir(ctx), "${cacheKey(sha)}.png")
        return if (png.isFile && png.length() > 200) png else null
    }

    private fun encodePath(s: String): String =
        java.net.URLEncoder.encode(s, Charsets.UTF_8.name()).replace("+", "%20")

    private fun tryDownload(urlStr: String): ByteArray? {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", "GB-Flash-Player-Android")
                instanceFollowRedirects = true
            }
            conn.connect()
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val data = conn.inputStream.use { it.readBytes() }
            conn.disconnect()
            if (data.size > 200 && data[0] == 0x89.toByte()) data else null
        } catch (e: Exception) {
            Log.d(TAG, "download: ${e.message}")
            null
        }
    }

    fun cachedPathBySha1(ctx: Context, sha1: String): File? {
        if (sha1.isBlank()) return null
        val png = File(cacheDir(ctx), "${cacheKey(sha1)}.png")
        return if (png.isFile && png.length() > 200) png else null
    }

    /**
     * Télécharge la jaquette à partir du SHA1 header (cartouche branchée, sans dump).
     */
    suspend fun getOrFetchBySha1(ctx: Context, sha1: String, gba: Boolean): File? = withContext(Dispatchers.IO) {
        if (sha1.isBlank()) return@withContext null
        val key = cacheKey(sha1)
        val dir = cacheDir(ctx)
        val png = File(dir, "$key.png")
        if (png.isFile && png.length() > 200) return@withContext png

        val miss = File(dir, "$key.miss")
        if (miss.isFile && System.currentTimeMillis() - miss.lastModified() < MISS_RETRY_MS) {
            return@withContext null
        }

        val entry = lookupBySha1(ctx, sha1, gba)
        if (entry == null || entry.gn.isBlank()) {
            Log.i(TAG, "Pas de DB pour sha1=$sha1")
            return@withContext null
        }

        val fname = encodePath(libretroFilename(entry) + ".png")
        val systems = systemsFor(if (gba) "gba" else "gb", entry.ne)
        var reached = false

        for (system in systems) {
            val urls = listOf(
                "$LIBRETRO_BASE/${encodePath(system)}/Named_Boxarts/$fname",
                "$GITHUB_RAW/${system.replace(" ", "_")}/master/Named_Boxarts/$fname"
            )
            for (url in urls) {
                val data = tryDownload(url)
                if (data != null) {
                    val tmp = File(dir, "$key.png.part")
                    tmp.writeBytes(data)
                    tmp.renameTo(png)
                    Log.i(TAG, "Boxart OK: ${entry.fullName}")
                    return@withContext png
                }
                reached = true
            }
        }

        if (reached) {
            try { miss.writeText(entry.fullName) } catch (_: Exception) {}
            Log.i(TAG, "Boxart 404: ${entry.fullName}")
        }
        null
    }

    /**
     * Retourne le fichier image local (cache ou téléchargement), ou null.
     * Utilise la même base et les mêmes URLs que le logiciel PC.
     */
    suspend fun getOrFetch(ctx: Context, rom: File): File? {
        val sha = headerSha1(rom) ?: return null
        return getOrFetchBySha1(ctx, sha, rom.extension.equals("gba", true))
    }
}
/**
 * [GB Flash Player] Écran titre du jeu (Libretro Thumbnails, dossier « Named_Titles »), pour le fond flouté de
 * l'appli quand une cartouche est identifiée. Même base, mêmes noms de fichiers et même cache que les jaquettes
 * (dossier séparé « titres »). null si le jeu est hors base ou sans écran titre.
 */
object TitleArt {
    private const val TIMEOUT_MS = 12_000
    private const val MISS_RETRY_MS = 7L * 24 * 3600 * 1000
    private val FORBIDDEN = Regex("""[&*/:`<>?\\|"]""")

    private fun key(sha1: String): String =
        java.security.MessageDigest.getInstance("SHA-1").digest(sha1.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(20)

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, Charsets.UTF_8.name()).replace("+", "%20")

    private fun download(urlStr: String): ByteArray? = try {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS; readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "GB-Flash-Player-Android")
            instanceFollowRedirects = true
        }
        conn.connect()
        val ok = conn.responseCode in 200..299
        val data = if (ok) conn.inputStream.use { it.readBytes() } else null
        conn.disconnect()
        if (data != null && data.size > 200 && data[0] == 0x89.toByte()) data else null
    } catch (_: Exception) { null }

    suspend fun getOrFetchBySha1(ctx: Context, sha1: String, gba: Boolean): File? = withContext(Dispatchers.IO) {
        if (sha1.isBlank()) return@withContext null
        val dir = File(ctx.filesDir, "titres").apply { mkdirs() }
        val k = key(sha1)
        val png = File(dir, "$k.png")
        if (png.isFile && png.length() > 200) return@withContext png
        val miss = File(dir, "$k.miss")
        if (miss.isFile && System.currentTimeMillis() - miss.lastModified() < MISS_RETRY_MS) return@withContext null
        val entry = BoxArt.lookupBySha1(ctx, sha1, gba) ?: return@withContext null
        if (entry.gn.isBlank()) return@withContext null
        val fname = enc(FORBIDDEN.replace(entry.fullName, "_") + ".png")
        val systems = when {
            gba -> listOf("Nintendo - Game Boy Advance")
            "CGB" in entry.ne.uppercase() -> listOf("Nintendo - Game Boy Color", "Nintendo - Game Boy")
            else -> listOf("Nintendo - Game Boy", "Nintendo - Game Boy Color")
        }
        var reached = false
        for (system in systems) {
            for (url in listOf(
                "https://thumbnails.libretro.com/${enc(system)}/Named_Titles/$fname",
                "https://raw.githubusercontent.com/libretro-thumbnails/${system.replace(" ", "_")}/master/Named_Titles/$fname"
            )) {
                val data = download(url)
                if (data != null) {
                    val tmp = File(dir, "$k.png.part")
                    tmp.writeBytes(data)
                    tmp.renameTo(png)
                    return@withContext png
                }
                reached = true
            }
        }
        if (reached) try { miss.writeText(entry.fullName) } catch (_: Exception) {}
        null
    }
}
