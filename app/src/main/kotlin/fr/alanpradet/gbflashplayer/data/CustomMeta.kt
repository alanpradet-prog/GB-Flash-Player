package fr.alanpradet.gbflashplayer.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File

/**
 * Métadonnées perso (jeux hors db No-Intro / FlashGBX) :
 * nom affiché + jaquette, indexés par header SHA1 → stable à chaque branchement.
 */
object CustomMeta {
    private const val FILE = "custom_meta.json"

    data class Entry(val name: String, val imageFile: String?, val region: String = "")

    private fun storeFile(ctx: Context) = File(ctx.filesDir, FILE)

    private fun imgDir(ctx: Context) = File(ctx.filesDir, "custom_boxart").apply { mkdirs() }

    private fun loadAll(ctx: Context): JSONObject {
        val f = storeFile(ctx)
        if (!f.isFile) return JSONObject()
        return try {
            JSONObject(f.readText())
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveAll(ctx: Context, o: JSONObject) {
        storeFile(ctx).writeText(o.toString())
    }

    fun get(ctx: Context, sha1: String): Entry? {
        if (sha1.isBlank()) return null
        val o = loadAll(ctx)
        if (!o.has(sha1)) return null
        return try {
            val e = o.getJSONObject(sha1)
            val name = e.optString("name", "")
            val img = e.optString("image", "").ifBlank { null }
            val region = e.optString("region", "")
            if (name.isBlank() && img == null && region.isBlank()) null
            else Entry(name, img, region)
        } catch (_: Exception) {
            null
        }
    }

    fun imageFile(ctx: Context, sha1: String): File? {
        val path = get(ctx, sha1)?.imageFile ?: return null
        val f = File(path)
        return if (f.isFile) f else null
    }

    fun setName(ctx: Context, sha1: String, name: String) {
        if (sha1.isBlank()) return
        val all = loadAll(ctx)
        val e = if (all.has(sha1)) all.getJSONObject(sha1) else JSONObject()
        e.put("name", name.trim())
        all.put(sha1, e)
        saveAll(ctx, all)
    }

    fun setRegion(ctx: Context, sha1: String, region: String) {
        if (sha1.isBlank()) return
        val all = loadAll(ctx)
        val e = if (all.has(sha1)) all.getJSONObject(sha1) else JSONObject()
        e.put("region", region.trim())
        all.put(sha1, e)
        saveAll(ctx, all)
    }

    fun setNameAndRegion(ctx: Context, sha1: String, name: String, region: String) {
        if (sha1.isBlank()) return
        val all = loadAll(ctx)
        val e = if (all.has(sha1)) all.getJSONObject(sha1) else JSONObject()
        e.put("name", name.trim())
        e.put("region", region.trim())
        all.put(sha1, e)
        saveAll(ctx, all)
    }

    /** Copie l'image choisie dans le stockage app et l'associe au SHA1. */
    fun setImage(ctx: Context, sha1: String, uri: Uri): File? {
        if (sha1.isBlank()) return null
        return try {
            // Nom unique à chaque changement : sinon l'affichage garde l'ancienne image en cache (même chemin)
            val dest = File(imgDir(ctx), "${sha1}_${System.currentTimeMillis()}.png")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            if (android.graphics.BitmapFactory.decodeFile(dest.absolutePath) == null) { dest.delete(); return null }
            val all = loadAll(ctx)
            val e = if (all.has(sha1)) all.getJSONObject(sha1) else JSONObject()
            val old = e.optString("image", "")
            if (old.isNotBlank() && old != dest.absolutePath) File(old).delete()
            e.put("image", dest.absolutePath)
            if (!e.has("name")) e.put("name", "")
            all.put(sha1, e)
            saveAll(ctx, all)
            dest
        } catch (_: Exception) {
            null
        }
    }

    fun clear(ctx: Context, sha1: String) {
        if (sha1.isBlank()) return
        val all = loadAll(ctx)
        if (all.has(sha1)) {
            val img = all.getJSONObject(sha1).optString("image", "")
            if (img.isNotBlank()) File(img).delete()
            all.remove(sha1)
            saveAll(ctx, all)
        }
    }
}