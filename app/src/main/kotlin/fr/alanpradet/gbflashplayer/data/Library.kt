package fr.alanpradet.gbflashplayer.data

import android.content.Context
import java.io.File

/** [save] = la save ACTIVE du jeu (celle qu'utilisent « Jouer », l'émulateur et la cartouche). */
data class GameEntry(val name: String, val rom: File, val save: File)

/** Une sauvegarde d'un jeu (un fichier .srm dans son sous-dossier). */
data class SaveSlot(val name: String, val file: File, val exists: Boolean, val active: Boolean)

/**
 * Dossiers de l'application :
 *  roms/                       les ROM
 *  saves/<jeu>/<nom>.srm       un sous-dossier par jeu, plusieurs sauvegardes
 *  saves/<jeu>/.active         nom de la save active (celle utilisée par « Jouer »)
 *  saves/<jeu>/states/slotN.state   save states de l'émulateur (plusieurs emplacements)
 *  system/
 *
 * Les ROM de chaque console (GB / GBC / GBA) peuvent être lues dans un autre dossier, choisi dans Paramètres →
 * Dossiers des ROM (ex. ceux de RetroArch) : voir [romDirFor]. Les saves restent toujours dans saves/ de l'appli.
 *
 * Les anciennes saves à plat (saves/<jeu>.srm / .state) sont migrées automatiquement.
 */
class Library(ctx: Context) {
    /** Dossier des ROM de l'appli (par défaut pour les 3 consoles ; sauvegarde .zip, ROM lues sur la cartouche…). */
    val romsDir = File(ctx.filesDir, "roms").apply { mkdirs() }
    private val prefs = Prefs(ctx)
    val savesDir = File(ctx.filesDir, "saves").apply { mkdirs() }
    val systemDir = File(ctx.filesDir, "system").apply { mkdirs() }

    private val exts = setOf("gb", "gbc", "gba")

    companion object {
        const val DEFAULT_SAVE = "Save 1"
        /** Marque d'un ancien dossier saves/<nom>/ gardé par un jeu GBA (voir [gameDir]). */
        private const val GBA_MARK = ".gba"
        const val STATE_SLOTS = 10
        /** Extensions reconnues comme sauvegardes à l'import. */
        val SAVE_EXTS = setOf("sav", "srm", "sa1", "ram", "dsv", "bak")

        /**
         * Extensions LUES dans le dossier d'une console. Game Boy et Game Boy Color sont la même famille : le dossier
         * GB accepte aussi les .gbc et le dossier GBC les .gb (beaucoup de collections, dont celles de RetroArch,
         * les mélangent). La GBA est à part : seulement les .gba. L'ÉCRITURE reste stricte (romWriteDirFor) :
         * une cartouche lue en .gb va dans le dossier GB, en .gbc dans le dossier GBC.
         */
        fun readExtsFor(ext: String): Set<String> =
            if (ext.equals("gba", true)) setOf("gba") else setOf("gb", "gbc")
    }

    // ------------------------------------------------------------------ dossiers des ROM
    /** Dossier choisi par l'utilisateur pour cette extension (gb / gbc / gba), ou null = dossier de l'appli. */
    fun customRomDir(ext: String): File? = prefs.romDir(ext.lowercase())?.let { File(it) }

    /** Dossier où lire les ROM de cette extension : celui choisi s'il est lisible, sinon celui de l'appli. */
    fun romDirFor(ext: String): File = customRomDir(ext)?.takeIf { it.isDirectory && it.canRead() } ?: romsDir

    /** Dossier où ÉCRIRE une ROM de cette extension (lecture de cartouche, import) : celui choisi s'il accepte
     *  l'écriture (ex. pas une carte SD en lecture seule), sinon celui de l'appli. */
    fun romWriteDirFor(ext: String): File = romDirFor(ext).takeIf { it == romsDir || it.canWrite() } ?: romsDir

    /** Tous les dossiers lus (sans doublon). */
    fun romDirs(): List<File> = exts.map { romDirFor(it) }.distinctBy { it.absolutePath }

    /**
     * Les ROM de tous les dossiers. Un fichier est pris s'il est dans le dossier d'une console de sa famille :
     * un .gb ou un .gbc dans le dossier GB ou GBC, un .gba seulement dans le dossier GBA (voir [readExtsFor]).
     */
    fun romFiles(): List<File> = romDirs().flatMap { dir ->
        (dir.listFiles() ?: emptyArray()).filter { f ->
            val e = f.extension.lowercase()
            f.isFile && e in exts && readExtsFor(e).any { romDirFor(it).absolutePath == dir.absolutePath }
        }
    }.distinctBy { it.absolutePath }

    fun list(): List<GameEntry> =
        romFiles()
            .sortedBy { it.nameWithoutExtension.lowercase() }
            .map { GameEntry(it.nameWithoutExtension, it, saveFile(it)) }

    // ------------------------------------------------------------------ sous-dossier du jeu
    /**
     * Dossier des saves d'un jeu. GB et GBC partagent saves/<nom>/ (même cartouche, voulu). La GBA a le sien,
     * saves/<nom> (GBA)/, sinon Tetris.gb et Tetris.gba écraseraient la save l'un de l'autre (relevé par Smalink).
     * Saves déjà existantes : rien n'est déplacé. Un ancien dossier saves/<nom>/ est gardé par la GBA seulement s'il
     * n'y a aucune ROM GB / GBC du même nom ; il est alors marqué « .gba » et un futur jeu GB du même nom prend
     * saves/<nom> (GB)/. Dans le doute, chacun garde ce qu'il avait.
     */
    fun gameDir(rom: File): File = File(savesDir, gameDirName(rom)).apply { mkdirs() }

    private fun gameDirName(rom: File): String {
        val base = rom.nameWithoutExtension
        val shared = File(savesDir, base)
        val gbaMark = File(shared, GBA_MARK)
        if (!rom.extension.equals("gba", true)) {
            // GB / GBC : le dossier commun, sauf s'il appartient déjà à un jeu GBA du même nom
            return if (gbaMark.isFile) "$base (GB)" else base
        }
        val own = "$base (GBA)"
        if (File(savesDir, own).isDirectory) return own
        if (gbaMark.isFile) return base
        val hasOld = (shared.listFiles() ?: emptyArray()).any { it.isFile && it.extension.equals("srm", true) } ||
            (File(shared, "states").listFiles()?.isNotEmpty() == true)
        if (hasOld && !hasGbRomNamed(base)) {
            // ancienne save de ce jeu GBA (aucun jeu GB / GBC du même nom) : on la garde là, marquée GBA
            try { gbaMark.writeText("gba") } catch (_: Exception) {}
            return base
        }
        return own
    }

    /** Une ROM GB ou GBC porte ce nom (dans le dossier de l'appli ou les dossiers choisis) ? */
    private fun hasGbRomNamed(base: String): Boolean =
        (romFiles() + (romsDir.listFiles()?.toList() ?: emptyList())).any { f ->
            f.isFile && f.nameWithoutExtension == base && f.extension.lowercase() in setOf("gb", "gbc")
        }

    private fun marker(rom: File) = File(gameDir(rom), ".active")

    private fun srmFiles(rom: File): List<File> =
        (gameDir(rom).listFiles() ?: emptyArray())
            .filter { it.isFile && it.extension.equals("srm", true) }
            .sortedBy { it.nameWithoutExtension.lowercase() }

    /** Migre les fichiers à plat d'avant (saves/<jeu>.srm et .state) vers le sous-dossier. */
    private fun migrateLegacy(rom: File) {
        val dir = gameDir(rom)
        val oldSrm = File(savesDir, rom.nameWithoutExtension + ".srm")
        if (oldSrm.isFile && srmFiles(rom).isEmpty()) moveFile(oldSrm, File(dir, "$DEFAULT_SAVE.srm"))
        val oldState = File(savesDir, rom.nameWithoutExtension + ".state")
        if (oldState.isFile) {
            val target = stateFile(rom, 1)
            if (!target.exists()) moveFile(oldState, target)
        }
    }

    private fun moveFile(from: File, to: File) {
        to.parentFile?.mkdirs()
        if (!from.renameTo(to)) {
            try { from.copyTo(to, overwrite = true); from.delete() } catch (_: Exception) {}
        }
    }

    // ------------------------------------------------------------------ saves
    /** Nom (sans .srm) de la save active : marqueur, sinon la plus récente, sinon « Save 1 ». */
    fun activeSaveName(rom: File): String {
        migrateLegacy(rom)
        val m = marker(rom)
        val fromMarker = if (m.isFile) runCatching { m.readText().trim() }.getOrDefault("") else ""
        if (fromMarker.isNotBlank()) return fromMarker
        return srmFiles(rom).maxByOrNull { it.lastModified() }?.nameWithoutExtension ?: DEFAULT_SAVE
    }

    /** Fichier de la save ACTIVE (peut ne pas exister encore). Remplace l'ancien saves/<jeu>.srm. */
    fun saveFile(rom: File): File = File(gameDir(rom), activeSaveName(rom) + ".srm")

    fun setActiveSave(rom: File, name: String) {
        runCatching { marker(rom).writeText(name) }
    }

    /** Toutes les saves du jeu ; si la save active n'existe pas encore (nouvelle partie), elle est listée « vide ». */
    fun saveSlots(rom: File): List<SaveSlot> {
        val active = activeSaveName(rom)
        val slots = srmFiles(rom).map { SaveSlot(it.nameWithoutExtension, it, true, it.nameWithoutExtension == active) }
            .toMutableList()
        if (slots.none { it.name == active }) {
            slots.add(0, SaveSlot(active, File(gameDir(rom), "$active.srm"), false, true))
        }
        return slots
    }

    private fun safeName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trim('.').ifBlank { "Save" }.take(60)

    private fun uniqueName(rom: File, wanted: String): String {
        val base = safeName(wanted)
        val taken = saveSlots(rom).map { it.name.lowercase() }.toSet()
        if (base.lowercase() !in taken) return base
        var i = 2
        while ("$base ($i)".lowercase() in taken) i++
        return "$base ($i)"
    }

    /** Ajoute une save importée au jeu (nom unique) et la rend active. */
    fun addSave(rom: File, wantedName: String, data: ByteArray): File {
        val name = uniqueName(rom, wantedName.substringBeforeLast('.'))
        val f = File(gameDir(rom), "$name.srm")
        f.writeBytes(data)
        setActiveSave(rom, name)
        return f
    }

    /** « Nouvelle partie » : une save vide qui devient la save active (le fichier naît au 1er enregistrement). */
    fun newEmptySave(rom: File): String {
        val name = uniqueName(rom, "Save ${saveSlots(rom).size + 1}")
        setActiveSave(rom, name)
        return name
    }

    fun deleteSave(rom: File, name: String) {
        File(gameDir(rom), "$name.srm").delete()
        if (activeSaveName(rom) == name) {
            val next = srmFiles(rom).firstOrNull()?.nameWithoutExtension
            if (next != null) setActiveSave(rom, next) else marker(rom).delete()
        }
    }

    fun renameSave(rom: File, oldName: String, newName: String): Boolean {
        val src = File(gameDir(rom), "$oldName.srm")
        if (!src.isFile) return false
        val wanted = safeName(newName)
        if (wanted.equals(oldName, true)) return true
        if (saveSlots(rom).any { it.name.equals(wanted, true) }) return false
        val ok = src.renameTo(File(gameDir(rom), "$wanted.srm"))
        if (ok && activeSaveName(rom) == oldName) setActiveSave(rom, wanted)
        return ok
    }

    /**
     * Retrouve le jeu auquel appartient un fichier de save d'après son nom
     * (« Pokemon Rouge.sav » → « Pokemon Rouge.gb »). Null si aucun jeu ne correspond clairement.
     */
    fun matchGameForSave(fileName: String, games: List<GameEntry>): GameEntry? {
        fun norm(s: String) = s.lowercase().replace(Regex("\\(.*?\\)|\\[.*?]"), "").replace(Regex("[^a-z0-9]"), "")
        val n = norm(fileName.substringBeforeLast('.'))
        if (n.length < 3) return null
        games.firstOrNull { norm(it.name) == n }?.let { return it }
        // « Pokemon Rouge_2024-05-01 » ou « Pokemon Rouge backup » : le nom du jeu est un préfixe
        return games.filter { norm(it.name).length >= 4 && (n.startsWith(norm(it.name)) || norm(it.name).startsWith(n)) }
            .maxByOrNull { norm(it.name).length }
    }

    // ------------------------------------------------------------------ save states (émulateur)
    fun statesDir(rom: File): File = File(gameDir(rom), "states").apply { mkdirs() }
    fun stateFile(rom: File, slot: Int): File = File(statesDir(rom), "slot$slot.state")

    // ------------------------------------------------------------------ suppression
    fun delete(e: GameEntry) {
        e.rom.delete()   // (dossier choisi en lecture seule : la ROM reste, seules les saves de l'appli partent)
        gameDir(e.rom).deleteRecursively()
        File(savesDir, e.rom.nameWithoutExtension + ".srm").delete()
        File(savesDir, e.rom.nameWithoutExtension + ".state").delete()
    }

    /** Copie la sauvegarde existante avant de l'écraser (filet de sécurité). */
    fun backupSave(f: File) {
        if (!f.exists()) return
        val dir = File(savesDir, "anciennes").apply { mkdirs() }
        f.copyTo(File(dir, "${f.nameWithoutExtension}_${System.currentTimeMillis()}.srm"), overwrite = true)
    }
}
