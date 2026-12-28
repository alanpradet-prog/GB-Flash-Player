package fr.alanpradet.gbflashplayer.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import java.io.File

/**
 * [GB Flash Player] Accès aux dossiers de ROM choisis par l'utilisateur (ex. ceux de RetroArch), en dehors des
 * dossiers de l'appli. Toute l'appli (bibliothèque, émulateur, musique) lit les ROM comme des fichiers : il faut donc
 * l'accès aux fichiers de l'appareil.
 *  - Android 11+ : « Accès à tous les fichiers » (MANAGE_EXTERNAL_STORAGE), donné dans les réglages Android ;
 *  - Android 8–10 : permission « Stockage » classique.
 */
object StorageAccess {
    fun hasAccess(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ctx.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Permissions à demander avant Android 11. */
    val legacyPermissions = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)

    /** Écran des réglages Android où l'on donne « Accès à tous les fichiers » à l'appli (Android 11+). */
    fun settingsIntents(ctx: Context): List<Intent> = if (Build.VERSION.SDK_INT >= 30) listOf(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName)),
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
    ) else emptyList()

    /**
     * Chemin d'un dossier choisi avec le sélecteur de dossiers d'Android (« primary:RetroArch/roms »
     * → /storage/emulated/0/RetroArch/roms ; carte SD « 1234-ABCD:roms » → /storage/1234-ABCD/roms).
     * Null si le dossier ne correspond pas à un chemin du stockage (ex. Google Drive).
     */
    fun treeUriToPath(uri: Uri): String? {
        val id = try { DocumentsContract.getTreeDocumentId(uri) } catch (_: Exception) { return null }
        if (id.startsWith("raw:")) return id.removePrefix("raw:")   // Téléchargements, sur certains appareils
        if (uri.authority != "com.android.externalstorage.documents") return null
        val volume = id.substringBefore(':')
        val rel = id.substringAfter(':', "")
        val root = if (volume.equals("primary", true)) Environment.getExternalStorageDirectory() else File("/storage/$volume")
        return (if (rel.isEmpty()) root else File(root, rel)).absolutePath
    }
}
