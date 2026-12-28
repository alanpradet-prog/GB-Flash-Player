package fr.alanpradet.gbflashplayer.data

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Export / import de la bibliothèque complète (ROM, saves, jaquettes, métadonnées perso).
 */
object Backup {
    private const val TAG = "GBFlash-Backup"

    private fun addDir(zos: ZipOutputStream, dir: File, prefix: String) {
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { f ->
            if (f.isFile) {
                val entry = ZipEntry("$prefix/${f.name}")
                zos.putNextEntry(entry)
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            } else if (f.isDirectory) {
                addDir(zos, f, "$prefix/${f.name}")
            }
        }
    }

    private fun addFile(zos: ZipOutputStream, file: File, entryName: String) {
        if (!file.isFile) return
        zos.putNextEntry(ZipEntry(entryName))
        file.inputStream().use { it.copyTo(zos) }
        zos.closeEntry()
    }

    /**
     * Écrit un ZIP dans [uri] contenant :
     * roms/, saves/, boxart/, custom_boxart/, custom_meta.json
     */
    fun exportTo(ctx: Context, uri: Uri): Result<Int> = runCatching {
        val lib = Library(ctx)
        var count = 0
        ctx.contentResolver.openOutputStream(uri)?.use { os ->
            ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                // ROM du dossier de l'appli seulement : celles d'un dossier choisi (ex. RetroArch) restent où elles sont
                lib.romsDir.listFiles()?.forEach { f ->
                    if (f.isFile) {
                        addFile(zos, f, "roms/${f.name}")
                        count++
                    }
                }
                // saves + sous-dossiers (anciennes)
                addDir(zos, lib.savesDir, "saves")
                addDir(zos, File(ctx.filesDir, "boxart"), "boxart")
                addDir(zos, File(ctx.filesDir, "custom_boxart"), "custom_boxart")
                addFile(zos, File(ctx.filesDir, "custom_meta.json"), "custom_meta.json")
            }
        } ?: error("Impossible d'ouvrir le fichier de destination")
        Log.i(TAG, "Export OK ($count ROM)")
        count
    }

    /**
     * Restaure un ZIP créé par [exportTo]. Fusionne avec les données existantes
     * (écrase les fichiers du même nom).
     */
    fun importFrom(ctx: Context, uri: Uri): Result<Int> = runCatching {
        val lib = Library(ctx)
        var count = 0
        ctx.contentResolver.openInputStream(uri)?.use { ins ->
            ZipInputStream(BufferedInputStream(ins)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name.trimStart('/')
                        val dest = when {
                            name.startsWith("roms/") -> {
                                count++
                                File(lib.romsDir, name.removePrefix("roms/"))
                            }
                            name.startsWith("saves/") ->
                                File(lib.savesDir, name.removePrefix("saves/"))
                            name.startsWith("boxart/") ->
                                File(File(ctx.filesDir, "boxart").apply { mkdirs() }, name.removePrefix("boxart/"))
                            name.startsWith("custom_boxart/") ->
                                File(File(ctx.filesDir, "custom_boxart").apply { mkdirs() }, name.removePrefix("custom_boxart/"))
                            name == "custom_meta.json" ->
                                File(ctx.filesDir, "custom_meta.json")
                            else -> null
                        }
                        if (dest != null) {
                            // sécurité : pas de path traversal
                            val parent = dest.parentFile
                            if (parent != null && (parent.canonicalPath.startsWith(ctx.filesDir.canonicalPath))) {
                                parent.mkdirs()
                                dest.outputStream().use { zis.copyTo(it) }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Impossible d'ouvrir le fichier ZIP")
        Log.i(TAG, "Import OK ($count ROM)")
        count
    }
}
