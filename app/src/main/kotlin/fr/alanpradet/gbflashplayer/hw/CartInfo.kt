package fr.alanpradet.gbflashplayer.hw

import fr.alanpradet.gbflashplayer.R
import fr.alanpradet.gbflashplayer.i18n.tr

/** [label] : texte du journal (français) ; [uiLabel] : texte affiché, traduit (strings.xml). */
enum class CartMode(val label: String, @androidx.annotation.StringRes private val uiRes: Int) {
    DMG("Game Boy / Color", R.string.cartmode_dmg), AGB("Game Boy Advance", R.string.cartmode_agb);
    val uiLabel: String get() = tr(uiRes)
}

enum class Mbc { NONE, MBC1, MBC2, MBC3, MBC5, UNSUPPORTED }

enum class GbaSave(val label: String, val size: Int, val readable: Boolean, val writable: Boolean) {
    NONE("Aucune", 0, false, false),
    SRAM("SRAM 32 Ko", 0x8000, true, true),
    SRAM64("SRAM 64 Ko", 0x10000, true, true),
    FLASH64("Flash 64 Ko", 0x10000, true, true),
    FLASH128("Flash 128 Ko", 0x20000, true, true),
    EEPROM("EEPROM 512 o / 8 Ko", 0x2000, false, false); // protocole bit-banging : à venir

    /** Texte affiché, traduit (strings.xml) ; [label] reste en français pour le journal. */
    val uiLabel: String get() = when (this) {
        NONE -> tr(R.string.gbasave_none)
        SRAM -> tr(R.string.gbasave_sram)
        SRAM64 -> tr(R.string.gbasave_sram64)
        FLASH64 -> tr(R.string.gbasave_flash64)
        FLASH128 -> tr(R.string.gbasave_flash128)
        EEPROM -> tr(R.string.gbasave_eeprom)
    }
}

data class CartInfo(
    val mode: CartMode,
    val title: String,
    val code: String,            // code jeu GBA ou "CGB"/"DMG"
    val mapperName: String,
    val mbc: Mbc,
    val romSize: Int,
    val saveSize: Int,
    val hasBattery: Boolean,
    val headerOk: Boolean,
    val gbaSave: GbaSave = GbaSave.NONE,
    val romChecksum: Int = 0,
    val cgb: Boolean = false,
    /** SHA1 hex des octets 0x000–0x17F (même clé que db_DMG / db_AGB FlashGBX). */
    val headerSha1: String = "",
    /**
     * En-tête conforme à TOUS les contrôles d'une cartouche Nintendo (plus strict que [headerOk]) :
     * GB : logo Nintendo complet (48 octets), somme de contrôle, type de cartouche et taille ROM connus.
     * GBA : instruction de démarrage, octet fixe 0x96, code unité, codes jeu / éditeur, somme de contrôle.
     */
    val strictHeaderOk: Boolean = false,
) {
    val fileBase: String get() =
        title.ifBlank { "jeu" }.replace(Regex("[^A-Za-z0-9 _.-]"), "").trim().replace(' ', '_') +
                "_" + "%04X".format(romChecksum and 0xFFFF)

    val romExtension: String get() = when {
        mode == CartMode.AGB -> "gba"
        cgb -> "gbc"
        else -> "gb"
    }
}

object CartHeaders {
    private val nameByType = mapOf(
        0x00 to "ROM seule", 0x01 to "MBC1", 0x02 to "MBC1+RAM", 0x03 to "MBC1+RAM+PILE",
        0x05 to "MBC2", 0x06 to "MBC2+PILE", 0x08 to "ROM+RAM", 0x09 to "ROM+RAM+PILE",
        0x0F to "MBC3+RTC+PILE", 0x10 to "MBC3+RTC+RAM+PILE", 0x11 to "MBC3", 0x12 to "MBC3+RAM",
        0x13 to "MBC3+RAM+PILE", 0x19 to "MBC5", 0x1A to "MBC5+RAM", 0x1B to "MBC5+RAM+PILE",
        0x1C to "MBC5+Rumble", 0x1D to "MBC5+Rumble+RAM", 0x1E to "MBC5+Rumble+RAM+PILE",
        0x0B to "MMM01", 0x0C to "MMM01+RAM", 0x0D to "MMM01+RAM+PILE", 0x20 to "MBC6",
        0x22 to "MBC7", 0xFC to "Game Boy Camera", 0xFD to "TAMA5", 0xFE to "HuC3", 0xFF to "HuC1"
    )
    private val battery = setOf(0x03, 0x06, 0x09, 0x0F, 0x10, 0x13, 0x1B, 0x1E, 0x22, 0xFF, 0xFE, 0xFD)

    /** Nom lisible du type de cartouche (octet 0x147). */
    fun mapperNameOf(type: Int): String = nameByType[type] ?: "Inconnu (0x%02X)".format(type)
    fun hasBatteryType(type: Int): Boolean = type in battery

    fun mbcOf(type: Int): Mbc = when (type) {
        0x00, 0x08, 0x09 -> Mbc.NONE
        0x01, 0x02, 0x03 -> Mbc.MBC1
        0x05, 0x06 -> Mbc.MBC2
        0x0F, 0x10, 0x11, 0x12, 0x13 -> Mbc.MBC3
        in 0x19..0x1E -> Mbc.MBC5
        else -> Mbc.UNSUPPORTED
    }

    private val logo = intArrayOf(0xCE, 0xED, 0x66, 0x66, 0xCC, 0x0D, 0x00, 0x0B)

    /** Logo Nintendo Game Boy complet (0x104–0x133), identique sur toutes les cartouches officielles. */
    private val fullLogo = intArrayOf(
        0xCE, 0xED, 0x66, 0x66, 0xCC, 0x0D, 0x00, 0x0B, 0x03, 0x73, 0x00, 0x83, 0x00, 0x0C, 0x00, 0x0D,
        0x00, 0x08, 0x11, 0x1F, 0x88, 0x89, 0x00, 0x0E, 0xDC, 0xCC, 0x6E, 0xE6, 0xDD, 0xDD, 0xD9, 0x99,
        0xBB, 0xBB, 0x67, 0x63, 0x6E, 0x0E, 0xEC, 0xCC, 0xDD, 0xDC, 0x99, 0x9F, 0xBB, 0xB9, 0x33, 0x3E
    )

    private fun sha1Hex(data: ByteArray, len: Int = data.size): String {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        md.update(data, 0, minOf(len, data.size))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * [h] = octets 0x000..0x17F de la ROM Game Boy (0x180 octets),
     * pour calculer le même header_sha1 que FlashGBX / db_DMG.json.
     */
    fun parseDmg(h: ByteArray): CartInfo {
        fun b(addr: Int) = h[addr].toInt() and 0xFF
        val logoOk = logo.indices.all { b(0x104 + it) == logo[it] }
        var sum = 0
        for (a in 0x134..0x14C) sum = (sum - b(a) - 1) and 0xFF
        val hdrOk = logoOk && sum == b(0x14D)

        val cgbFlag = b(0x143)
        val cgb = cgbFlag == 0x80 || cgbFlag == 0xC0
        val tlen = if (cgbFlag == 0x80 || cgbFlag == 0xC0) 15 else 16
        val title = buildString {
            for (i in 0 until tlen) { val c = b(0x134 + i); if (c in 0x20..0x7E) append(c.toChar()) else if (c == 0) break }
        }.trim()

        val type = b(0x147)
        val mbc = mbcOf(type)
        val romCode = b(0x148)
        val romSize = if (romCode <= 8) 0x8000 shl romCode else 0x8000
        val ramCode = b(0x149)
        var ram = when (ramCode) { 2 -> 0x2000; 3 -> 0x8000; 4 -> 0x20000; 5 -> 0x10000; 1 -> 0x800; else -> 0 }
        if (mbc == Mbc.MBC2) ram = 0x200
        val chk = (b(0x14E) shl 8) or b(0x14F)
        val sha = if (h.size >= 0x180) sha1Hex(h, 0x180) else ""
        val strict = hdrOk &&
            fullLogo.indices.all { b(0x104 + it) == fullLogo[it] } &&
            nameByType.containsKey(type) && romCode <= 8 && ramCode <= 5
        return CartInfo(
            mode = CartMode.DMG, title = title, code = if (cgb) "CGB" else "DMG",
            mapperName = nameByType[type] ?: "Inconnu (0x%02X)".format(type), mbc = mbc,
            romSize = romSize, saveSize = ram, hasBattery = type in battery && ram > 0,
            headerOk = hdrOk, romChecksum = chk, cgb = cgb, headerSha1 = sha, strictHeaderOk = strict
        )
    }

    /**
     * [h] = octets 0x00.. de la ROM GBA (idéalement ≥ 0x180 pour le SHA1 DB).
     */
    fun parseGba(h: ByteArray, romSize: Int): CartInfo {
        fun str(o: Int, n: Int) = String(h, o, n, Charsets.US_ASCII).filter { it.code in 0x20..0x7E }.trim()
        val ok = (h[0xB2].toInt() and 0xFF) == 0x96
        var sum = 0
        for (a in 0xA0..0xBC) sum -= (h[a].toInt() and 0xFF)
        sum = (sum - 0x19) and 0xFF
        val hdrOk = ok && sum == (h[0xBD].toInt() and 0xFF)
        val sha = if (h.size >= 0x180) sha1Hex(h, 0x180) else if (h.size >= 0x100) sha1Hex(h, 0x100) else ""
        fun alnumUpper(o: Int, n: Int) = (o until o + n).all { val c = h[it].toInt() and 0xFF; c in 0x30..0x39 || c in 0x41..0x5A }
        val strict = hdrOk &&
            (h[3].toInt() and 0xFF) == 0xEA &&           // instruction de saut ARM au démarrage
            (h[0xB3].toInt() and 0xFF) == 0x00 &&         // code unité
            alnumUpper(0xAC, 4) && alnumUpper(0xB0, 2)    // code jeu (ex. BPRF) et code éditeur (ex. 01)
        return CartInfo(
            mode = CartMode.AGB, title = str(0xA0, 12), code = str(0xAC, 4),
            mapperName = "GBA", mbc = Mbc.NONE, romSize = romSize, saveSize = 0,
            hasBattery = false, headerOk = hdrOk, strictHeaderOk = strict,
            romChecksum = ((h[0xBD].toInt() and 0xFF) shl 8) or (h[0xAC].toInt() and 0xFF),
            headerSha1 = sha
        )
    }

    /** Cherche les signatures de bibliothèque de sauvegarde dans la ROM GBA. */
    fun detectGbaSave(rom: ByteArray): GbaSave {
        val sigs = listOf(
            "FLASH1M_V" to GbaSave.FLASH128, "FLASH512_V" to GbaSave.FLASH64, "FLASH_V" to GbaSave.FLASH64,
            "EEPROM_V" to GbaSave.EEPROM, "SRAM_V" to GbaSave.SRAM, "SRAM_F_V" to GbaSave.SRAM
        )
        val firsts = sigs.map { it.first[0].code.toByte() }.toSet()
        var i = 0
        val n = rom.size - 16
        while (i < n) {
            if (rom[i] in firsts) {
                for ((s, t) in sigs) {
                    if (s.indices.all { rom[i + it] == s[it].code.toByte() }) return t
                }
            }
            i += 4 // les chaînes sont alignées sur 4 octets
        }
        return GbaSave.NONE
    }

    /**
     * Table code jeu → type de save (équivalent du header GB qui donne la taille RAM).
     * Couvre les titres les plus dumpés ; le scan signature complète le reste.
     */
    fun gbaSaveByCode(code: String): GbaSave {
        val c = code.uppercase()
        // Pokémon main series → Flash 128 Ko
        if (c in setOf(
                "BPEE", "BPEF", "BPES", "BPED", "BPEI", "BPEJ", // Emerald
                "AXVE", "AXVF", "AXVS", "AXVD", "AXVI", "AXVJ", // Ruby
                "AXPE", "AXPF", "AXPS", "AXPD", "AXPI", "AXPJ", // Sapphire
                "BPRE", "BPRF", "BPRS", "BPRD", "BPRI", "BPRJ", // FireRed
                "BPGE", "BPGF", "BPGS", "BPGD", "BPGI", "BPGJ"  // LeafGreen
            )) return GbaSave.FLASH128
        return GbaSave.NONE
    }

    /** Liste des types de save GBA proposés dans l'UI (ordre d'affichage). */
    fun gbaSaveChoices(): List<GbaSave> = listOf(
        GbaSave.SRAM, GbaSave.SRAM64, GbaSave.FLASH64, GbaSave.FLASH128, GbaSave.EEPROM, GbaSave.NONE
    )
}