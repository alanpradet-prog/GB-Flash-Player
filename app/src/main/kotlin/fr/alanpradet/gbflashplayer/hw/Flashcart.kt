package fr.alanpradet.gbflashplayer.hw

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Profils de cartouches flash (fichiers fc_*.json issus de FlashGBX / GB Launcher PC).
 * Détection par Flash ID puis effacement + programmation (jeu de commandes AMD ou INTEL).
 */
data class FlashProfile(
    val type: String,
    val names: List<String>,
    val flashIds: List<List<Int>>,
    val voltage: Double,
    val flashSize: Int,
    val writePin: String,
    val commandSet: String,
    val chipEraseTimeout: Int,
    val commands: Map<String, List<List<Any?>>>,
    val startAddr: Int = 0,
    val sectorSize: Int = 0x1000,
    val bufferSize: Int = 0,
    val mbc: Int? = null,
    val flashCommandsOnBank1: Boolean = false,
    val pulseResetAfterWrite: Boolean = false,
    val audioGatesFlashWrite: Boolean = false,
    val setAudioHigh: Boolean? = null,
    val enablePullupWr: Boolean = false,
    val doubleDie: Boolean = false,
    val setIrqHigh: Boolean = false,
    val statusRegisterMask: Int? = null,
    val statusRegisterValue: Int? = null,
    val flashBankSelectType: Int = 0,
) {
    val displayName: String get() = names.firstOrNull() ?: "Cartouche flash"
}

object FlashProfiles {
    @Volatile private var cache: List<FlashProfile>? = null

    fun all(ctx: Context): List<FlashProfile> {
        cache?.let { return it }
        val list = mutableListOf<FlashProfile>()
        val am = ctx.assets
        val files = try { am.list("flashcarts")?.toList().orEmpty() } catch (_: Exception) { emptyList() }
        for (f in files) {
            if (!f.endsWith(".json")) continue
            try {
                val raw = am.open("flashcarts/$f").bufferedReader().use { it.readText() }
                list += parse(raw)
            } catch (_: Exception) { }
        }
        cache = list
        return list
    }

    fun forMode(ctx: Context, mode: CartMode): List<FlashProfile> {
        val t = if (mode == CartMode.AGB) "AGB" else "DMG"
        return all(ctx).filter { it.type.equals(t, true) }
    }

    private fun parse(raw: String): FlashProfile {
        val o = JSONObject(raw)
        val names = o.optJSONArray("names")?.toStringList() ?: listOf("Inconnu")
        val ids = mutableListOf<List<Int>>()
        val idArr = o.optJSONArray("flash_ids")
        if (idArr != null) {
            for (i in 0 until idArr.length()) {
                val row = idArr.optJSONArray(i) ?: continue
                ids += (0 until row.length()).map { row.optInt(it) }
            }
        }
        val cmds = mutableMapOf<String, List<List<Any?>>>()
        val cObj = o.optJSONObject("commands")
        if (cObj != null) {
            for (key in cObj.keys()) {
                val arr = cObj.optJSONArray(key) ?: continue
                val seq = mutableListOf<List<Any?>>()
                for (i in 0 until arr.length()) {
                    val pair = arr.optJSONArray(i) ?: continue
                    val row = mutableListOf<Any?>()
                    for (j in 0 until pair.length()) {
                        if (pair.isNull(j)) row += null
                        else {
                            val v = pair.get(j)
                            row += when (v) {
                                is Number -> v.toInt()
                                is String -> v
                                else -> v.toString()
                            }
                        }
                    }
                    seq += row
                }
                cmds[key] = seq
            }
        }
        return FlashProfile(
            type = o.optString("type", "DMG"),
            names = names,
            flashIds = ids,
            voltage = o.optDouble("voltage", 5.0),
            flashSize = o.optInt("flash_size", 0),
            writePin = o.optString("write_pin", if (o.optString("type", "DMG").equals("AGB", true)) "" else "WR"),
            commandSet = o.optString("command_set", "AMD"),
            chipEraseTimeout = o.optInt("chip_erase_timeout", 60),
            commands = cmds,
            startAddr = o.optInt("start_addr", 0),
            sectorSize = o.optInt("sector_size", 0x1000),
            bufferSize = o.optInt("buffer_size", 0),
            mbc = (o.opt("mbc") as? Number)?.toInt(),
            flashCommandsOnBank1 = o.optBoolean("flash_commands_on_bank_1", false),
            pulseResetAfterWrite = o.optBoolean("pulse_reset_after_write", false),
            audioGatesFlashWrite = o.optBoolean("audio_gates_flash_write", false),
            setAudioHigh = if (o.has("set_audio_high")) o.optBoolean("set_audio_high", false) else null,
            enablePullupWr = o.optBoolean("enable_pullup_wr", false),
            doubleDie = o.optBoolean("double_die", false),
            setIrqHigh = o.has("set_irq_high"),
            statusRegisterMask = if (o.has("status_register_mask")) o.optInt("status_register_mask") else null,
            statusRegisterValue = if (o.has("status_register_value")) o.optInt("status_register_value") else null,
            flashBankSelectType = o.optInt("flash_bank_select_type", 0),
        )
    }

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).map { optString(it) }
}

/**
 * Moteur de flash : lit le Flash ID, choisit le profil, efface, programme.
 * Même logique de base que FlashGBX PC (profils + commandes AMD/INTEL).
 */
class FlashEngine(
    private val gbx: GbxCartRw,
    private val profiles: List<FlashProfile>,
) {
    var onLog: ((String) -> Unit)? = null
    var onProgress: ((done: Long, total: Long) -> Unit)? = null

    /** Phase en cours + avancement (0..1, ou -1 = durée inconnue → barre indéterminée). */
    var onPhase: ((label: String, progress: Float) -> Unit)? = null

    /** Relire la ROM après l'écriture et la comparer (désactivé : le firmware contrôle déjà l'écriture). */
    var verifyAfter = false

    /** Réglages cartouche avant toute commande flash : broche WE, pull-up WR, audio, IRQ. */
    private fun prepareEnv(p: FlashProfile) {
        gbx.setWePin(p.writePin)
        if (p.type.equals("AGB", true)) {
            gbx.setFlashVar("AGB_IRQ_ENABLED", if (p.setIrqHigh) 1 else 0)
        } else {
            gbx.setFlashVar("PULLUPS_ENABLED", if (p.enablePullupWr) 2 else 0)
            if (p.setAudioHigh != null && gbx.fwVersion >= 14) {
                gbx.setFlashVar("DMG_AUDIO_ENABLED", if (p.setAudioHigh) 1 else 0)
            }
        }
    }

    private fun mbcFor(p: FlashProfile): Mbc? {
        if (p.type.equals("AGB", true)) return Mbc.NONE
        val m = p.mbc ?: return Mbc.MBC5 // absent ou « manual » → MBC5 par défaut, comme FlashGBX
        return when (m) {
            in 0x19..0x1E -> Mbc.MBC5
            in 1..3 -> Mbc.MBC1
            in 0x0F..0x13 -> Mbc.MBC3
            else -> null
        }
    }

    private fun isBuffered(p: FlashProfile) = p.commands.containsKey("buffer_write") && p.bufferSize > 0

    /** Profils gérés par le firmware (AMD / INTEL / SHARP, sans cas particulier). Les autres : mode lent. */
    private fun fastEligible(p: FlashProfile): Boolean {
        if (p.commandSet.uppercase() !in setOf("AMD", "INTEL", "SHARP")) return false
        if (p.flashCommandsOnBank1 || p.pulseResetAfterWrite || p.audioGatesFlashWrite) return false
        if (p.flashBankSelectType > 0) return false
        if (mbcFor(p) == null) return false
        if (p.commands.containsKey("page_write") && p.bufferSize > 0 && !isBuffered(p)) return false
        return isBuffered(p) || p.commands.containsKey("single_write")
    }

    fun detect(): Pair<FlashProfile, List<Int>>? {
        for (p in profiles) {
            try {
                prepareEnv(p)
                val id = readFlashId(p) ?: continue
                if (matches(p, id)) {
                    onLog?.invoke(
                        "Flash détectée : ${p.displayName} (ID ${id.joinToString(" ") { "%02X".format(it) }})"
                    )
                    return p to id
                }
            } catch (_: Exception) { }
        }
        return null
    }

    /**
     * Y a-t-il une puce flash (réinscriptible) dans la cartouche ? Sert à reconnaître les cartouches officielles.
     *
     * Pour chaque variante de la commande « lire l'identifiant » (dédoublonnées parmi les profils FlashGBX) :
     * lecture normale de l'adresse 0, commande d'identification, relecture, retour en lecture normale.
     * Une puce flash change ce qu'elle renvoie (mode identifiant) puis revient à l'identique ; une ROM masquée
     * Nintendo ne réagit pas. Fonctionne aussi pour une puce absente de la liste (on ne compare pas les ID).
     * Aucune donnée n'est écrite dans la puce ni dans la sauvegarde.
     */
    fun hasFlashChip(): Boolean? {
        val seen = HashSet<String>()
        var readable = false
        for (p in profiles) {
            val seq = p.commands["read_identifier"] ?: continue
            val key = listOf(
                p.type, p.writePin, seq, p.commands["reset"], p.flashCommandsOnBank1,
                p.enablePullupWr, p.setAudioHigh, p.setIrqHigh
            ).toString()
            if (!seen.add(key)) continue
            try {
                prepareEnv(p)
                p.commands["reset"]?.let { runCommands(p, it, 0, 0) }
                val before = gbx.readFlashBytes(0, 8)
                // Lecture instable (contacts) ou bus vide (pas de cartouche) : ce essai ne prouve rien
                if (!before.contentEquals(gbx.readFlashBytes(0, 8)) || isBlank(before)) continue
                readable = true
                runCommands(p, seq, addr = 0, data = 0)
                val id1 = gbx.readFlashBytes(0, 8)
                val id2 = gbx.readFlashBytes(0, 8)
                p.commands["reset"]?.let { runCommands(p, it, 0, 0) }
                val after = gbx.readFlashBytes(0, 8)
                // Réponse stable, différente de la ROM, puis retour exact à la ROM = vraie puce flash
                if (id1.contentEquals(id2) && !id1.contentEquals(before) && after.contentEquals(before)) {
                    onLog?.invoke("Puce flash détectée (ID ${id1.take(4).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }}).")
                    return true
                }
            } catch (_: Exception) { }
        }
        return if (readable) false else null
    }

    private fun isBlank(b: ByteArray) = b.all { it == 0xFF.toByte() } || b.all { it == 0x00.toByte() }

    private fun matches(p: FlashProfile, id: List<Int>): Boolean {
        if (p.flashIds.isEmpty()) return false
        return p.flashIds.any { expected ->
            if (expected.isEmpty()) return@any false
            val n = minOf(expected.size, id.size)
            n > 0 && (0 until n).all { id[it] == expected[it] }
        }
    }

    private fun readFlashId(p: FlashProfile): List<Int>? {
        val seq = p.commands["read_identifier"] ?: return null
        runCommands(p, seq, addr = 0, data = 0)
        val len = p.flashIds.maxOfOrNull { it.size }?.coerceIn(2, 8) ?: 4
        val raw = gbx.readFlashBytes(0, len)
        p.commands["reset"]?.let { runCommands(p, it, 0, 0) }
        return raw.map { it.toInt() and 0xFF }
    }

    fun flash(rom: ByteArray, forced: FlashProfile? = null) {
        val profile = forced ?: detect()?.first
        ?: throw GbxException(
            "Aucune cartouche flash reconnue. Vérifie les contacts, le mode (GB / GBA) " +
                    "et que la cartouche est une flashcart supportée (liste FlashGBX)."
        )
        if (profile.flashSize > 0 && rom.size > profile.flashSize) {
            throw GbxException(
                "ROM trop grande (${rom.size / 1024} Ko) pour cette flash " +
                        "(${profile.flashSize / 1024} Ko) : ${profile.displayName}."
            )
        }
        prepareEnv(profile)
        onLog?.invoke("Profil : ${profile.displayName}")
        onLog?.invoke(
            "Taille flash : ${if (profile.flashSize > 0) "${profile.flashSize / 1024} Ko" else "auto"}, " +
                    "ROM : ${rom.size / 1024} Ko"
        )

        profile.commands["reset"]?.let { runCommands(profile, it, 0, 0) }

        val erase = profile.commands["chip_erase"]
        if (erase != null) {
            onLog?.invoke("Effacement de la puce… (jusqu'à ${profile.chipEraseTimeout} s)")
            onPhase?.invoke("Effacement de la puce…", -1f)
            runCommands(profile, erase, 0, 0)
            waitChipErase(profile)
        } else if (profile.commands.containsKey("sector_erase")) {
            // Certaines puces (ex. M29W640) n'ont pas d'effacement complet : effacement secteur par secteur.
            onLog?.invoke("Ce profil n'a pas d'effacement complet : effacement par secteurs.")
            eraseSectors(profile, rom.size)
        } else {
            throw GbxException("Ce profil ne définit aucun effacement (ni chip_erase ni sector_erase).")
        }
        profile.commands["reset"]?.let { runCommands(profile, it, 0, 0) }

        if (fastEligible(profile)) {
            programFast(profile, rom)
            profile.commands["reset"]?.let { runCommands(profile, it, 0, 0) }
            if (verifyAfter) verifyFast(profile, rom)
        } else {
            if (!profile.commands.containsKey("single_write") && !profile.commands.containsKey("buffer_write")) {
                throw GbxException("Profil sans méthode d'écriture (single_write / buffer_write).")
            }
            onLog?.invoke("⚠ Profil non géré par le mode rapide : écriture lente octet par octet.")
            onPhase?.invoke("Programmation de la ROM (lent)…", 0f)
            programSingle(profile, rom)
            profile.commands["reset"]?.let { runCommands(profile, it, 0, 0) }
        }
        onLog?.invoke("Flash terminé ✓")
    }

    /**
     * Mode rapide (comme FlashGBX PC) : on configure le firmware une fois, puis on lui envoie la ROM
     * par blocs de 1 Ko ; c'est lui qui exécute la séquence d'écriture de la puce et contrôle son état.
     */
    private fun programFast(p: FlashProfile, rom: ByteArray) {
        val isAgb = p.type.equals("AGB", true)
        val buffered = isBuffered(p)
        val seq = (if (buffered) p.commands["buffer_write"] else p.commands["single_write"])!!
        val cs = p.commandSet.uppercase()
        val we = gbx.weCode(p.writePin)
        val template = (0 until 6).map { i ->
            val row = seq.getOrNull(i) ?: return@map null
            val a = (row.getOrNull(0) as? Int) ?: 0
            val v = (row.getOrNull(1) as? Int) ?: 0
            a to v
        }
        onLog?.invoke(
            "Mode rapide : ${if (buffered) "buffer ${p.bufferSize} o" else "octet par octet (firmware)"}, " +
                    "jeu de commandes $cs, WE=${p.writePin.ifEmpty { "-" }}."
        )
        gbx.setFlashVar("FLASH_DOUBLE_DIE", if (p.doubleDie) 1 else 0)
        if (cs == "SHARP") gbx.setFlashVar("FLASH_SHARP_VERIFY_SR", 1)
        else if (cs == "INTEL") gbx.setFlashVar("FLASH_SHARP_VERIFY_SR", 0)
        if (!isAgb) gbx.setFlashVar("FLASH_PULSE_RESET", 0)
        gbx.configureFlashProgram(if (cs == "AMD") 1 else 2, if (buffered) 2 else 1, we, template, isAgb)
        gbx.setFlashVar("FLASH_COMMANDS_BANK_1", 0)
        gbx.clearBankChangeCmd()
        gbx.setFlashVar("STATUS_REGISTER_MASK", p.statusRegisterMask ?: 0x80)
        gbx.setFlashVar("STATUS_REGISTER_VALUE", p.statusRegisterValue ?: 0x80)
        if (we != 0) gbx.setFlashVar("FLASH_WE_PIN", we)

        val mbc = mbcFor(p)!!
        val total = rom.size
        var done = 0
        var lastUi = 0L
        val tick = { n: Int ->
            done += n
            val now = System.currentTimeMillis()
            if (now - lastUi > 300 || done >= total) {
                lastUi = now
                onPhase?.invoke(
                    "Programmation de la ROM… ${minOf(done, total) / 1024} / ${total / 1024} Ko",
                    minOf(done, total).toFloat() / total
                )
            }
        }
        val region = 0x4000
        if (isAgb) {
            var pos = 0
            while (pos < total) {
                gbx.checkCancelPublic()
                val end = minOf(pos + region, total)
                gbx.flashProgramRegion(pos, rom.copyOfRange(pos, end), p.bufferSize, true, tick)
                pos = end
            }
        } else {
            val banks = (total + region - 1) / region
            for (bank in 0 until banks) {
                gbx.checkCancelPublic()
                val natural = gbx.selectBankForFlash(mbc, bank)
                gbx.setFlashVar("DMG_ROM_BANK", bank)
                val start = if (bank == 0) p.startAddr else natural
                val from = bank * region
                gbx.flashProgramRegion(start, rom.copyOfRange(from, minOf(from + region, total)), p.bufferSize, false, tick)
            }
        }
    }

    private fun verifyFast(p: FlashProfile, rom: ByteArray) {
        onLog?.invoke("Vérification (relecture de la ROM)…")
        onPhase?.invoke("Vérification…", 0f)
        var lastUi = 0L
        val bad = gbx.verifyRom(rom, mbcFor(p)!!, p.type.equals("AGB", true)) { pos ->
            val now = System.currentTimeMillis()
            if (now - lastUi > 300 || pos >= rom.size) {
                lastUi = now
                onPhase?.invoke("Vérification… ${pos / 1024} / ${rom.size / 1024} Ko", pos.toFloat() / rom.size)
            }
        }
        if (bad >= 0) throw GbxException(
            "Vérification échouée à 0x%X : la ROM lue ne correspond pas à celle envoyée.".format(bad)
        )
        onLog?.invoke("Vérification OK ✓")
    }

    /**
     * Effacement par secteurs sans connaître la carte des secteurs (uniformes ou « boot » 8 Ko + 64 Ko) :
     * on parcourt la zone par blocs de 8 Ko ; si un bloc n'est pas vierge, on lance l'effacement du secteur
     * qui le contient et on attend qu'il lise 0xFF. Les blocs suivants du même secteur sont alors déjà vierges
     * et sont sautés.
     */
    private fun eraseSectors(p: FlashProfile, romSize: Int) {
        val seq = p.commands["sector_erase"]!!
        val block = 0x2000
        val end = ((romSize + block - 1) / block) * block
        var erased = 0
        var a = 0
        while (a < end) {
            gbx.checkCancelPublic()
            onPhase?.invoke("Effacement des secteurs… ${a / 1024} / ${end / 1024} Ko", a.toFloat() / end)
            val data = gbx.readFlashBytes(a, block)
            if (data.any { it != 0xFF.toByte() }) {
                runCommands(p, seq, a, 0)
                val deadline = System.currentTimeMillis() + 60_000L
                var done = false
                while (System.currentTimeMillis() < deadline) {
                    gbx.checkCancelPublic()
                    Thread.sleep(40)
                    try {
                        if ((gbx.readFlashBytes(a, 1)[0].toInt() and 0xFF) == 0xFF) { done = true; break }
                    } catch (_: Exception) { }
                }
                if (!done) throw GbxException("Timeout lors de l'effacement du secteur à 0x%X.".format(a))
                p.commands["reset"]?.let { runCommands(p, it, 0, 0) }
                val check = gbx.readFlashBytes(a, block)
                if (check.any { it != 0xFF.toByte() }) {
                    throw GbxException("Le bloc à 0x%X n'est pas vierge après effacement (secteur protégé ?).".format(a))
                }
                erased++
            }
            a += block
        }
        onLog?.invoke("Effacement terminé ($erased secteur(s) effacé(s)).")
    }

    private fun waitChipErase(p: FlashProfile) {
        val timeoutMs = p.chipEraseTimeout.coerceAtLeast(5) * 1000L
        val start = System.currentTimeMillis()
        val waitSeq = p.commands["chip_erase_wait_for"]
        var lastSec = -1
        while (System.currentTimeMillis() - start < timeoutMs) {
            gbx.checkCancelPublic()
            val sec = ((System.currentTimeMillis() - start) / 1000).toInt()
            if (sec != lastSec) {
                lastSec = sec
                onPhase?.invoke("Effacement de la puce… $sec s (max ${p.chipEraseTimeout} s)", -1f)
            }
            try {
                val b = gbx.readFlashBytes(0, 1)
                val v = b[0].toInt() and 0xFF
                if (v == 0xFF) return
                if (waitSeq != null) {
                    val last = waitSeq.lastOrNull()
                    if (last != null && last.size >= 3) {
                        val expect = (last[2] as? Number)?.toInt()
                        if (expect != null && v == (expect and 0xFF)) return
                    }
                }
            } catch (_: Exception) { }
            Thread.sleep(50)
        }
        throw GbxException(
            "Timeout lors de l'effacement de la puce flash (${p.chipEraseTimeout} s). Contacts propres ?"
        )
    }

    /**
     * Programmation par blocs : on envoie toutes les commandes d'un bloc en rafale (sans attendre
     * octet par octet), puis on RELIT le bloc et on compare. Seuls les octets faux sont réécrits
     * lentement (avec polling). Beaucoup plus rapide qu'un aller-retour USB par octet.
     */
    private fun programSingle(p: FlashProfile, rom: ByteArray) {
        val seq = p.commands["single_write"]
            ?: throw GbxException(
                "Écriture buffer seule non supportée sur Android pour ce profil ; single_write requis."
            )
        val isAgb = p.type.equals("AGB", true)
        val total = rom.size
        val chunk = 256
        var start = 0
        var lastUi = 0L
        while (start < total) {
            gbx.checkCancelPublic()
            val end = minOf(start + chunk, total)
            val cmds = ArrayList<Pair<Int, Int>>()
            for (a in start until end) {
                val byte = rom[a].toInt() and 0xFF
                if (byte != 0xFF) expand(seq, a, byte, cmds)
            }
            if (cmds.isNotEmpty()) {
                gbx.writeFlashCommands(cmds, isAgb)
                verifyChunk(p, seq, rom, start, end)
            }
            start = end
            val now = System.currentTimeMillis()
            if (now - lastUi > 300 || start == total) {
                lastUi = now
                onPhase?.invoke(
                    "Programmation de la ROM… ${start / 1024} / ${total / 1024} Ko",
                    start.toFloat() / total
                )
            }
        }
        onProgress?.invoke(total.toLong(), total.toLong())
    }

    private fun verifyChunk(p: FlashProfile, seq: List<List<Any?>>, rom: ByteArray, start: Int, end: Int) {
        for (attempt in 0..2) {
            val back = gbx.readFlashBytes(start, end - start)
            val bad = (0 until end - start).filter {
                (back[it].toInt() and 0xFF) != (rom[start + it].toInt() and 0xFF)
            }
            if (bad.isEmpty()) return
            val first = bad.first()
            val addr = start + first
            val want = rom[addr].toInt() and 0xFF
            val got = back[first].toInt() and 0xFF
            val needsErase = bad.any { (rom[start + it].toInt() and 0xFF) == 0xFF }
            if (needsErase || attempt == 2) throw GbxException(
                "Vérification échouée à 0x%X : attendu %02X, lu %02X (%d octets faux dans le bloc)."
                    .format(addr, want, got, bad.size)
            )
            onLog?.invoke("Bloc 0x%X : %d octet(s) à réécrire (essai %d).".format(start, bad.size, attempt + 1))
            for (i in bad) {
                val a = start + i
                val v = rom[a].toInt() and 0xFF
                runCommands(p, seq, a, v)
                pollData(a, v)
            }
        }
    }

    private fun pollData(addr: Int, expected: Int) {
        val deadline = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < deadline) {
            val b = gbx.readFlashBytes(addr, 1)
            if ((b[0].toInt() and 0xFF) == expected) return
        }
    }

    private fun runCommands(p: FlashProfile, seq: List<List<Any?>>, addr: Int, data: Int) {
        val isAgb = p.type.equals("AGB", true)
        val commands = ArrayList<Pair<Int, Int>>()
        expand(seq, addr, data, commands)
        if (commands.isEmpty()) return
        gbx.writeFlashCommands(commands, isAgb)
    }

    /** Traduit une séquence de profil (PA/SA/PD/BS) en paires (adresse, valeur) concrètes. */
    private fun expand(seq: List<List<Any?>>, addr: Int, data: Int, out: MutableList<Pair<Int, Int>>) {
        for (row in seq) {
            if (row.isEmpty()) continue
            val aRaw = row.getOrNull(0)
            val vRaw = row.getOrNull(1)
            if (aRaw == null || vRaw == null) continue
            val a = when (aRaw) {
                is Number -> aRaw.toInt()
                "PA", "SA" -> addr
                else -> aRaw.toString().toIntOrNull() ?: continue
            }
            val v = when (vRaw) {
                is Number -> vRaw.toInt()
                "PD" -> data
                "BS" -> 0
                else -> vRaw.toString().toIntOrNull() ?: continue
            }
            out += a to (v and 0xFFFF)
        }
    }
}