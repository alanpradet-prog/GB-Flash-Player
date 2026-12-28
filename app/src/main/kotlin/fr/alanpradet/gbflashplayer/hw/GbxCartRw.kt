package fr.alanpradet.gbflashplayer.hw

import kotlin.math.min

class GbxException(message: String) : Exception(message)

/**
 * Port Kotlin du protocole GBxCart RW (firmware « L » de Lesserkuma, FlashGBX — GPL v3).
 * Version 1 : lecture ROM / sauvegarde, écriture de sauvegarde (Game Boy / Color et GBA SRAM/Flash).
 *
 * Correctifs Android (OTG / alimentation faible) :
 *  - ackOrThrow : masque 0xFF (évite 0xFFFFFF80)
 *  - powerOnCart : plus tolérant, retry power-cycle, délais OTG
 *  - maxRead = 64 (1 paquet CH340 — le plus fiable sur OTG téléphone)
 *  - détection auto du type de save GBA (table codes + signatures)
 */
class GbxCartRw(private val link: UsbLink) {

    private object C {
        const val QUERY_FW_INFO = 0xA1
        const val SET_MODE_AGB = 0xA2
        const val SET_MODE_DMG = 0xA3
        const val SET_VOLTAGE_3_3V = 0xA4
        const val SET_VOLTAGE_5V = 0xA5
        const val SET_VARIABLE = 0xA6
        const val SET_FLASH_CMD = 0xA7
        const val SET_ADDR_AS_INPUTS = 0xA8
        const val DMG_CART_READ = 0xB1
        const val DMG_CART_WRITE = 0xB2
        const val DMG_CART_WRITE_SRAM = 0xB3
        const val DMG_MBC_RESET = 0xB4
        const val DMG_SET_BANK_CHANGE_CMD = 0xB8
        const val AGB_CART_READ = 0xC1
        const val AGB_CART_WRITE = 0xC2
        const val AGB_CART_READ_SRAM = 0xC3
        const val AGB_CART_WRITE_SRAM = 0xC4
        const val AGB_BOOTUP_SEQUENCE = 0xC9
        const val DMG_FLASH_WRITE_BYTE = 0xD1
        const val AGB_FLASH_WRITE_SHORT = 0xD2
        const val FLASH_PROGRAM = 0xD3
        const val CART_WRITE_FLASH_CMD = 0xD4
        const val CART_PWR_ON = 0xF2
        const val CART_PWR_OFF = 0xF3
        const val QUERY_CART_PWR = 0xF4
        const val OFW_FW_VER = 0x56
        const val OFW_PCB_VER = 0x68
    }

    /** (taille en octets, clé) des variables du firmware — aligné sur FlashGBX LK_Device */
    private enum class V(val size: Int, val key: Int) {
        ADDRESS(4, 0x00), CART_MODE(1, 0x00), TRANSFER_SIZE(2, 0x00),
        DMG_ACCESS_MODE(1, 0x01), FLASH_COMMAND_SET(1, 0x02), FLASH_METHOD(1, 0x03),
        FLASH_WE_PIN(1, 0x04), DMG_READ_CS_PULSE(1, 0x08), DMG_WRITE_CS_PULSE(1, 0x09),
        DMG_READ_METHOD(1, 0x0B), AGB_READ_METHOD(1, 0x0C), AGB_IRQ_ENABLED(1, 0x10),
        DMG_AUDIO_ENABLED(1, 0x11),
        BUFFER_SIZE(2, 0x01), DMG_ROM_BANK(2, 0x02), STATUS_REGISTER_MASK(2, 0x05),
        STATUS_REGISTER_VALUE(2, 0x06), FLASH_PULSE_RESET(1, 0x05), FLASH_COMMANDS_BANK_1(1, 0x06),
        FLASH_SHARP_VERIFY_SR(1, 0x07), FLASH_DOUBLE_DIE(1, 0x0A), PULLUPS_ENABLED(1, 0x0E)
    }

    var pcbVersion = 0; private set
    var fwVersion = 0; private set
    var fwId = ""; private set
    var deviceName = "GBxCart RW"; private set
    /** Lecteur BennVenn Joey Jr (firmware FlashGBX). */
    var isJoey = false; private set
    /** Joey Jr V2 : tension réglée par interrupteur, pas par logiciel. */
    private val voltageBySwitch: Boolean get() = isJoey && (pcbVersion and 0x7F) == 1
    private var cartPowerCtrl = false
    var mode: CartMode? = null; private set

    @Volatile var cancelled = false
    var onProgress: ((done: Long, total: Long) -> Unit)? = null
    var onLog: ((String) -> Unit)? = null
    private var progDone = 0L
    private var progTotal = 0L

    /** Firmware « L » anterieur a L12 : lecture OK, ecriture ROM/flash bloquee (protocole non verifie). */
    val isOldFirmware: Boolean get() = fwId == "L" && fwVersion in 1..11

    private fun requireModernFirmware(action: String) {
        if (isOldFirmware && !unlockOldFirmware) throw GbxException(
            "$action refuse avec le firmware $fwId$fwVersion (trop ancien pour l'ecriture) : " +
                    "mets-le a jour avec FlashGBX (PC). La lecture reste possible."
        )
    }

    companion object {
        /**
         * MODE TEST : true = autorise aussi le flash de ROM sur les firmwares « L » anciens (< L12).
         * Protocole non verifie sur ces versions : a essayer sur une cartouche flash sans importance.
         * Remettre a false pour retrouver le blocage.
         */
        @Volatile var unlockOldFirmware: Boolean = true
    }

    val firmwareLabel: String get() = "$fwId$fwVersion (PCB ${pcbVersion})"

    /** PCB < 5 = v1.3 / v1.2 / clones AliExpress. PCB >= 5 = v1.4 / v1.4a/b/c officiels. */
    val isLegacyHardware: Boolean get() = !isJoey && pcbVersion > 0 && pcbVersion < 5

    /** Libellé lisible pour l'UI. */
    val friendlyName: String
        get() = when {
            isJoey -> when (pcbVersion and 0x7F) {
                1 -> "Joey Jr V2"; 2 -> "Joey Jr V2C"; 3 -> "Joey Jr V2CC / V2++"
                else -> deviceName.ifBlank { "Joey Jr" }
            }
            pcbVersion >= 6 -> "GBxCart RW v1.4a/b/c"
            pcbVersion == 5 -> "GBxCart RW v1.4"
            pcbVersion == 4 -> "GBxCart RW v1.3 (ou clone)"
            pcbVersion in 1..3 -> "GBxCart RW v1.1/v1.2 (ou clone)"
            else -> "GBxCart RW"
        }

    // ------------------------------------------------------------------ bas niveau
    private fun u8(): Int = (link.readExact(1) ?: throw GbxException("Pas de réponse du lecteur."))[0].toInt() and 0xFF

    private var warnedNoAck = false
    private var strayBytes = 0

    private fun ackOrThrow() {
        // Firmware « L » ancien (< L12) : les accusés de réception n'existent pas (ou pas partout).
        // On attend brièvement ; s'il n'y en a pas, on continue au lieu de bloquer (v1.3 / L1).
        if (isOldFirmware) {
            val a = link.readExact(1, 150)
            if (a == null) {
                if (!warnedNoAck) {
                    warnedNoAck = true
                    onLog?.invoke("Firmware $fwId$fwVersion : pas d'accusé de réception, on continue sans (mode ancien).")
                }
                Thread.sleep(3)
                return
            }
            val av = a[0].toInt() and 0xFF
            if (av != 1 && av != 3) {
                // Octet parasite : le reste du tampon est sans doute décalé lui aussi -> on vide la liaison
                link.drain()
                if (++strayBytes <= 3) onLog?.invoke("Firmware ancien : octet inattendu 0x%02X (tampon vidé).".format(av))
                else if (strayBytes == 4) onLog?.invoke("Firmware ancien : autres octets parasites ignorés (non affichés).")
            }
            return
        }
        val b = link.readExact(1) ?: throw GbxException("Délai dépassé : nettoyez les contacts de la cartouche, rebranchez le lecteur et recommencez.")
        // IMPORTANT : masque 0xFF — sans ça un octet ≥ 0x80 devient 0xFFFFFF80 en Kotlin
        val v = b[0].toInt() and 0xFF
        if (v != 1 && v != 3) throw GbxException("Erreur renvoyée par le lecteur (0x%02X).".format(v))
    }

    private fun cmd(c: Int, wait: Boolean = false) { link.write(c); if (wait) ackOrThrow() }

    private fun setVar(v: V, value: Int) {
        val buf = ByteArray(10)
        buf[0] = C.SET_VARIABLE.toByte(); buf[1] = v.size.toByte()
        putU32(buf, 2, v.key); putU32(buf, 6, value)
        var tries = 3
        while (true) {
            link.write(buf)
            if (fwVersion < 12) return
            try { ackOrThrow(); return } catch (e: GbxException) { if (--tries == 0) throw e; link.drain() }
        }
    }

    private fun putU32(b: ByteArray, o: Int, v: Int) {
        b[o] = (v ushr 24).toByte(); b[o + 1] = (v ushr 16).toByte(); b[o + 2] = (v ushr 8).toByte(); b[o + 3] = v.toByte()
    }

    private fun checkCancel() { if (cancelled) throw GbxException("Opération annulée.") }

    // ------------------------------------------------------------------ connexion
    fun identify() {
        link.drain()
        link.write(C.OFW_PCB_VER)
        val pcb = (link.readExact(1, 400) ?: throw GbxException("Le lecteur ne répond pas. Rebranchez-le."))[0].toInt() and 0xFF
        link.write(C.OFW_FW_VER)
        val ofw = u8()
        if (pcb >= 5 && ofw == 0) throw GbxException("Ce périphérique n'est pas un GBxCart RW.")
        if (pcb < 5 && ofw > 0) throw GbxException("Firmware d'origine trop ancien : mets-le à jour avec FlashGBX sur PC.")
        queryFwInfo()
    }

    /**
     * [GB Flash Player] BennVenn Joey Jr (V2, V2C, V2CC, V2++) avec le firmware « L » de Lesserkuma (FlashGBX) :
     * même protocole que le GBxCart RW (LK_Device), seule la poignée de main change (cf. FlashGBX hw_JoeyJr.py).
     */
    fun identifyJoey() {
        isJoey = true
        link.drain()
        var id = ByteArray(0)
        for (attempt in 1..3) {
            link.write(byteArrayOf(0x55, 0xAA.toByte()))
            id = link.readAvailable(600)
            if (id.isNotEmpty()) break
            Thread.sleep(150)
            link.drain()
        }
        val txt = String(id, Charsets.ISO_8859_1)
        onLog?.invoke(
            "Joey Jr : réponse d'accueil « ${txt.filter { it.code in 32..126 }.take(48)} » (${id.size} octets : " +
                id.take(12).joinToString(" ") { "%02X".format(it) } + ")"
        )
        if (!txt.contains("Joey")) throw GbxException("Ce périphérique (0483:5740) ne s'est pas présenté comme un Joey Jr.")
        if (!txt.contains("FW L")) {
            throw GbxException(
                "Joey Jr détecté, mais pas avec le firmware FlashGBX (Lesserkuma). Installe-le depuis FlashGBX sur PC " +
                    "(mise à jour du firmware du Joey Jr), puis rebranche-le."
            )
        }
        if (id.isNotEmpty() && id[0].toInt() == 0) {
            link.write(byteArrayOf('L'.code.toByte(), 'K'.code.toByte()))   // active le mode LK
            val r = link.readExact(1, 400)
            if (r == null || (r[0].toInt() and 0xFF) != 0xFF) throw GbxException("Joey Jr : activation du mode FlashGBX refusée.")
        }
        queryFwInfo()
        if ((pcbVersion and 0x7F) == 1) {
            onLog?.invoke("⚠ Joey Jr V2 : la tension se règle avec l'interrupteur. Mets-le sur la bonne position " +
                "(5 V pour GB/GBC, 3,3 V pour GBA) AVANT d'insérer la cartouche.")
        }
    }

    private fun queryFwInfo() {
        link.write(C.QUERY_FW_INFO)
        val size = u8()
        if (size != 8) throw GbxException("Réponse firmware inattendue.")
        val d = link.readExact(8) ?: throw GbxException("Réponse firmware incomplète.")
        fwId = (d[0].toInt() and 0xFF).toChar().toString()
        fwVersion = ((d[1].toInt() and 0xFF) shl 8) or (d[2].toInt() and 0xFF)
        pcbVersion = d[3].toInt() and 0xFF
        if (fwId == "L" && fwVersion >= 12) {
            val n = u8()
            val name = link.readExact(n) ?: ByteArray(0)
            if (name.isNotEmpty()) deviceName = String(name, Charsets.UTF_8).replace("\u0000", "").trim()
            cartPowerCtrl = (u8() and 1) == 1
            u8() // reset bootloader
        }
        // Firmware « L » ancien (< L12) : accepté en LECTURE seule (setVar ne lit pas d'ACK pour ces versions,
        // c'est deja gere plus haut). Tout autre identifiant / version 0 reste refuse.
        if (fwId != "L" || fwVersion <= 0) {
            throw GbxException("Firmware « $fwId$fwVersion » non reconnu : installe le firmware L avec FlashGBX (PC).")
        }
        // Sur matériel v1.3 / clones : lectures un peu plus prudentes
        if (isLegacyHardware) {
            maxRead = 64
            readMethod = 1
        }
    }

    fun setMode(m: CartMode) {
        when (m) {
            CartMode.DMG -> {
                cmd(C.SET_MODE_DMG, true)
                if (!voltageBySwitch) cmd(C.SET_VOLTAGE_5V, true)
                setVar(V.DMG_READ_METHOD, readMethod)
                setVar(V.CART_MODE, 1)
            }
            CartMode.AGB -> {
                cmd(C.SET_MODE_AGB, true)
                if (!voltageBySwitch) cmd(C.SET_VOLTAGE_3_3V, true)
                setVar(V.AGB_READ_METHOD, 0)
                setVar(V.CART_MODE, 2)
                setVar(V.AGB_IRQ_ENABLED, 0)
            }
        }
        mode = m
        setVar(V.ADDRESS, 0)
        powerOnCart()
    }

    /**
     * Mise sous tension de la cartouche.
     * Plus tolérant que la version précédente :
     *  - sleep long pour OTG
     *  - drain + dernier octet comme ACK
     *  - un retry complet (power off → on)
     *  - en dernier recours : warning et on continue (ne bloque plus toute l'appli)
     */
    private fun powerOnCart() {
        if (!cartPowerCtrl) {
            if (mode == CartMode.AGB) cmd(C.AGB_BOOTUP_SEQUENCE, true)
            return
        }

        // Déjà alimentée ?
        link.drain()
        link.write(C.QUERY_CART_PWR)
        val already = link.readExact(1, 300)
        if (already != null && (already[0].toInt() and 0xFF) != 0) {
            if (mode == CartMode.DMG) {
                cmd(C.DMG_MBC_RESET, true)
                if (deviceName == "GBxCart RW") cartWrite(0, 0xFF)
            } else {
                cmd(C.AGB_BOOTUP_SEQUENCE, true)
            }
            return
        }

        var powered = tryPowerOn()
        if (!powered) {
            onLog?.invoke("1er essai d'alimentation échoué → power-cycle…")
            try {
                link.write(C.CART_PWR_OFF)
                Thread.sleep(300)
                link.drain()
            } catch (_: Exception) {}
            try {
                cmd(if (mode == CartMode.DMG) C.SET_MODE_DMG else C.SET_MODE_AGB, true)
                cmd(if (mode == CartMode.DMG) C.SET_VOLTAGE_5V else C.SET_VOLTAGE_3_3V, true)
            } catch (_: Exception) {}
            powered = tryPowerOn()
        }

        if (!powered) {
            // Ne plus planter toute l'opération — sur OTG l'ACK peut ne jamais arriver
            // alors que la cartouche est quand même alimentée.
            onLog?.invoke("⚠ ACK d'alimentation non reçu — on continue quand même (OTG fragile).")
        }

        try {
            if (mode == CartMode.DMG) {
                cmd(C.DMG_MBC_RESET, true)
                if (deviceName == "GBxCart RW") cartWrite(0, 0xFF)
            } else {
                cmd(C.AGB_BOOTUP_SEQUENCE, true)
            }
        } catch (e: Exception) {
            onLog?.invoke("Post-power (MBC reset / bootup) : ${e.message}")
        }
        // Clones / v1.3 : laisse un peu plus de temps à l'alimentation de stabiliser
        if (isLegacyHardware) Thread.sleep(80)
    }

    /** Un essai de mise sous tension. Retourne true si ACK reçu. */
    private fun tryPowerOn(): Boolean {
        try {
            cmd(if (mode == CartMode.DMG) C.SET_MODE_DMG else C.SET_MODE_AGB, true)
        } catch (_: Exception) {}

        link.drain()
        link.write(C.CART_PWR_ON)
        Thread.sleep(500)

        var hp = 15
        while (hp-- > 0) {
            val pending = link.pending()
            if (pending > 0) {
                val data = link.readExact(pending, 100) ?: continue
                if (data.isNotEmpty()) {
                    val last = data.last().toInt() and 0xFF
                    if (last == 1 || last == 3) return true
                    onLog?.invoke("ACK inattendu après CART_PWR_ON : 0x%02X".format(last))
                }
            } else {
                Thread.sleep(80)
            }
            if (hp % 3 == 0) {
                link.write(C.QUERY_CART_PWR)
                Thread.sleep(40)
            }
        }

        link.drain()
        link.write(C.QUERY_CART_PWR)
        val st = link.readExact(1, 400)
        return st != null && (st[0].toInt() and 0xFF) != 0
    }

    var autoPowerOff = false

    fun powerOff(force: Boolean = false) {
        if (!force && !autoPowerOff && cartPowerCtrl) return
        try {
            if (cartPowerCtrl) cmd(C.CART_PWR_OFF, true)
            else cmd(C.SET_ADDR_AS_INPUTS, true)
        } catch (_: Exception) {}
    }

    // ------------------------------------------------------------------ accès cartouche
    private fun cartWrite(address: Int, value: Int) {
        val b = ByteArray(6)
        b[0] = C.DMG_CART_WRITE.toByte(); putU32(b, 1, address); b[5] = value.toByte()
        var tries = 3
        while (true) {
            link.write(b)
            try { ackOrThrow(); return } catch (e: GbxException) { if (--tries == 0) throw e; link.drain() }
        }
    }

    /**
     * 64 = un paquet USB CH340. 128 (deux paquets) a été testé sur le matériel : il ne passe pas.
     * FlashGBX utilise aussi 64 pour le GBxCart RW de base. Valeur fixe, plus fiable en OTG.
     */
    private var maxRead = 64
    private val safeRead = 64
    private var readMethod = 1
    private var logBase = 0

    private fun readStream(out: ByteArray, off: Int, length: Int, command: Int, init: (Int) -> Unit) {
        var done = 0
        var cur = min(maxRead, length)
        var lives = 8
        var ready = false
        while (done < length) {
            checkCancel()
            val n = min(cur, length - done)
            if (!ready || n != cur) {
                setVar(V.TRANSFER_SIZE, n)
                init(done)
                cur = n
                ready = true
                // [GB Flash Player] Firmware ancien (< L12) : des accusés arrivent parfois en retard (ou en trop) après
                // les commandes de préparation. Restés dans le tampon, ils seraient pris pour les premiers octets
                // des données -> tout serait décalé (ex. titre « 3>GB TAMAGOTCH »). On les jette avant de lire.
                if (isOldFirmware) {
                    Thread.sleep(5)
                    link.drain()
                }
            }
            link.write(command)
            // 1500 ms de base ; UsbLink prolonge si des octets arrivent déjà
            // Bloc d'essai (> 64) : délai court, un échec n'est pas une erreur, on redescend à 64 aussitôt.
            val d = link.readExact(n, if (n > safeRead) 400 else 1500)
            if (d == null && n > safeRead) {
                maxRead = safeRead
                cur = safeRead
                ready = false
                onLog?.invoke("Blocs de $n octets non fiables ici → retour à $safeRead octets.")
                try { Thread.sleep(30) } catch (_: InterruptedException) {}
                link.drain()
                continue
            }
            if (d == null) {
                val got = link.pending()
                if (--lives == 0) throw GbxException(
                    "Lecture interrompue à 0x%X (bloc %d o, reçu %d).".format(logBase + done, n, got))
                onLog?.invoke("Échec : bloc de $n octets à 0x%X, reçu $got/$n (essais : $lives).".format(logBase + done))
                try { Thread.sleep(80) } catch (_: InterruptedException) {}
                link.drain()
                if (lives == 6 && mode == CartMode.DMG && readMethod != 0) {
                    readMethod = 0
                    setVar(V.DMG_READ_METHOD, 0)
                    onLog?.invoke("Bascule lecture cartouche : méthode RD.")
                }
                ready = false
                continue
            }
            System.arraycopy(d, 0, out, off + done, n)
            done += n
            lives = 8
            if (progTotal > 0) { progDone += n; onProgress?.invoke(progDone, progTotal) }
        }
    }

    private fun probe() {
        if (!cartPowerCtrl) {
            onLog?.invoke("Diagnostic : ce lecteur n'a pas de contrôle d'alimentation de la cartouche.")
            return
        }
        try {
            link.drain()
            link.write(C.QUERY_CART_PWR)
            val b = link.readExact(1, 500)
            onLog?.invoke(when {
                b == null -> "Diagnostic : le lecteur ne répond PLUS du tout (liaison USB coupée ou lecteur bloqué/redémarré)."
                (b[0].toInt() and 0xFF) == 0 -> "Diagnostic : alimentation de la cartouche COUPÉE par le lecteur (chute de tension ou surintensité ?)."
                else -> "Diagnostic : lecteur vivant et cartouche alimentée → c'est la lecture qui échoue (contacts / bus)."
            })
        } catch (e: Exception) {
            onLog?.invoke("Diagnostic impossible : ${e.message}")
        }
    }

    private fun recover() {
        val m = mode ?: return
        try {
            Thread.sleep(150)
            link.drain()
            when (m) {
                CartMode.DMG -> {
                    cmd(C.SET_MODE_DMG, true)
                    cmd(C.SET_VOLTAGE_5V, true)
                    setVar(V.DMG_READ_METHOD, readMethod)
                    setVar(V.CART_MODE, 1)
                }
                CartMode.AGB -> {
                    cmd(C.SET_MODE_AGB, true)
                    cmd(C.SET_VOLTAGE_3_3V, true)
                    setVar(V.AGB_READ_METHOD, 0)
                    setVar(V.CART_MODE, 2)
                }
            }
            setVar(V.ADDRESS, 0)
            if (cartPowerCtrl) {
                try {
                    link.write(C.CART_PWR_OFF)
                    Thread.sleep(200)
                    link.drain()
                } catch (_: Exception) {}
                tryPowerOn()
                if (m == CartMode.DMG) {
                    try { cmd(C.DMG_MBC_RESET, true) } catch (_: Exception) {}
                    try { if (deviceName == "GBxCart RW") cartWrite(0, 0xFF) } catch (_: Exception) {}
                } else {
                    try { cmd(C.AGB_BOOTUP_SEQUENCE, true) } catch (_: Exception) {}
                }
            }
            onLog?.invoke("Lecteur réinitialisé (mode, tension, alimentation).")
        } catch (e: Exception) {
            onLog?.invoke("Réinitialisation impossible : ${e.message}")
        }
    }

    private fun readRom(address: Int, length: Int, out: ByteArray = ByteArray(length), off: Int = 0, tick: ((Int) -> Unit)? = null, prepare: (() -> Unit)? = null): ByteArray {
        var pos = 0
        while (pos < length) {
            val n = min(length - pos, 0x4000)
            val base = address + pos
            logBase = base
            if (mode == CartMode.DMG) {
                readStream(out, off + pos, n, C.DMG_CART_READ) { o ->
                    prepare?.invoke()
                    setVar(V.ADDRESS, base + o)
                    setVar(V.DMG_ACCESS_MODE, 1)
                }
            } else {
                readStream(out, off + pos, n, C.AGB_CART_READ) { o ->
                    setVar(V.ADDRESS, (base + o) ushr 1)
                }
            }
            pos += n
            tick?.invoke(n)
        }
        return out
    }

    // ------------------------------------------------------------------ Game Boy / Color
    fun readHeader(): CartInfo = when (mode) {
        // 0x180 octets = même plage que FlashGBX pour header_sha1 / db_DMG.json
        CartMode.DMG -> readDmgHeaderChecked()
        CartMode.AGB -> {
            val h = readRom(0, 0x180)
            val romSize = detectGbaRomSize(h)
            // Détection save comme sur GB : d'abord table par code jeu, sinon scan signatures
            val code = String(h, 0xAC, 4, Charsets.US_ASCII).filter { it.code in 0x20..0x7E }
            var save = CartHeaders.gbaSaveByCode(code)
            if (save == GbaSave.NONE) {
                // Scan rapide : début de ROM (1 Mo) — beaucoup de libs save y sont
                try {
                    val probe = min(romSize, 0x100000)
                    val sample = readRom(0, probe)
                    save = CartHeaders.detectGbaSave(sample)
                    if (save == GbaSave.NONE && romSize > 0x100000) {
                        // Fin de ROM (dernier Mo) — parfois les chaînes y sont
                        val tail = readRom(romSize - 0x100000, 0x100000)
                        save = CartHeaders.detectGbaSave(tail)
                    }
                } catch (e: Exception) {
                    onLog?.invoke("Scan save GBA interrompu : ${e.message}")
                }
            }
            if (save != GbaSave.NONE) onLog?.invoke("Save GBA détectée : ${save.label}")
            CartHeaders.parseGba(h, romSize).copy(gbaSave = save, saveSize = save.size, hasBattery = save != GbaSave.NONE)
        }
        else -> throw GbxException("Mode non défini.")
    }

    /**
     * En-tête GB/GBC. Firmware ancien : si le logo Nintendo est faux (lecture décalée), on vide la liaison et on
     * relit (2 fois max). Si c'est toujours faux, on garde la lecture : certains homebrews n'ont pas le logo.
     */
    private fun readDmgHeaderChecked(): CartInfo {
        var h = CartHeaders.parseDmg(readRom(0, 0x180))
        var tries = 0
        while (isOldFirmware && !h.headerOk && tries < 2) {
            tries++
            onLog?.invoke("En-tête douteux (lecture décalée ?) : nouvelle lecture ($tries/2)…")
            try { Thread.sleep(150) } catch (_: InterruptedException) {}
            link.drain()
            h = CartHeaders.parseDmg(readRom(0, 0x180))
        }
        return h
    }

    private fun detectGbaRomSize(header: ByteArray): Int {
        val ref = header.copyOfRange(0xA0, 0xB0)
        var cur = 0x10000
        while (cur < 0x2000000) {
            val s = readRom(cur + 0xA0, 64).copyOf(16)
            if (s.contentEquals(ref)) break
            cur *= 2
        }
        return cur
    }

    private fun selectRomBank(mbc: Mbc, n: Int): Int {
        when (mbc) {
            Mbc.NONE -> {}
            Mbc.MBC1 -> {
                if (n and 0x1F == 0) {
                    cartWrite(0x6000, 1); cartWrite(0x4000, n shr 5); cartWrite(0x2000, 0)
                    return 0x0000
                }
                cartWrite(0x6000, 0); cartWrite(0x4000, (n shr 5) and 3); cartWrite(0x2000, n and 0x1F)
            }
            Mbc.MBC2 -> cartWrite(0x2100, n and 0x0F)
            Mbc.MBC3 -> cartWrite(0x2000, n and 0x7F)
            Mbc.MBC5 -> { cartWrite(0x2000, n and 0xFF); cartWrite(0x3000, (n shr 8) and 1) }
            Mbc.UNSUPPORTED -> throw GbxException("Type de cartouche non pris en charge.")
        }
        return 0x4000
    }

    fun dumpRom(info: CartInfo): ByteArray {
        val out = ByteArray(info.romSize)
        progDone = 0; progTotal = info.romSize.toLong()
        onLog?.invoke("Début de lecture : ${info.romSize / 1024} Ko, blocs de $maxRead octets, firmware $firmwareLabel.")
        try {
            if (info.mode == CartMode.AGB) {
                readRom(0, info.romSize, out, 0)
                return out
            }
            if (info.mbc == Mbc.UNSUPPORTED) throw GbxException("« ${info.mapperName} » n'est pas encore pris en charge.")
            val banks = info.romSize / 0x4000
            readRom(0, 0x4000, out, 0)
            onLog?.invoke("Banque 0 lue.")
            for (b in 1 until banks) {
                checkCancel()
                val base = if (info.mbc == Mbc.MBC1 && (b and 0x1F) == 0) 0x0000 else 0x4000
                if (b <= 2) onLog?.invoke("Banque $b : lecture à 0x%X…".format(base))
                readRom(base, 0x4000, out, b * 0x4000, prepare = { selectRomBank(info.mbc, b) })
                if (b <= 2) onLog?.invoke("Banque $b lue.")
            }
            if (info.mbc == Mbc.MBC1) cartWrite(0x6000, 0)
            return out
        } finally {
            progTotal = 0
        }
    }

    private fun ramBankSize(info: CartInfo) = min(info.saveSize, 0x2000)
    private fun ramBanks(info: CartInfo) = if (info.saveSize <= 0x2000) 1 else info.saveSize / 0x2000

    private fun selectRamBank(info: CartInfo, bank: Int) {
        val v = if (info.mapperName.contains("Rumble")) bank and 7 else bank and 0x0F
        if (info.mbc == Mbc.MBC1 || info.mbc == Mbc.MBC3 || info.mbc == Mbc.MBC5) cartWrite(0x4000, v)
    }

    /** Écriture 16 bits sur le bus GBA (nécessaire pour les commandes Flash). */
    private fun cartWriteAgb(address: Int, value: Int) {
        val b = ByteArray(6)
        b[0] = C.AGB_CART_WRITE.toByte()
        putU32(b, 1, address ushr 1) // adresses GBA en halfwords côté firmware
        b[5] = (value and 0xFF).toByte()
        // Certains firmwares attendent la valeur sur 16 bits via un 2e octet — on envoie aussi via SRAM path si besoin
        var tries = 3
        while (true) {
            link.write(b)
            try { ackOrThrow(); return } catch (e: GbxException) { if (--tries == 0) throw e; link.drain() }
        }
    }

    /**
     * Bascule de banque Flash 128 Ko (FLASH1M).
     * Séquence standard : 0x5555=AA, 0x2AAA=55, 0x5555=B0, 0x0000=bank
     * On utilise AGB_CART_WRITE_SRAM car le flash save est mappé comme la SRAM.
     */
    private fun selectFlashBank(bank: Int) {
        fun w(addr: Int, v: Int) {
            setVar(V.ADDRESS, addr)
            setVar(V.TRANSFER_SIZE, 1)
            link.write(C.AGB_CART_WRITE_SRAM)
            link.write(byteArrayOf(v.toByte()))
            ackOrThrow()
        }
        w(0x5555, 0xAA)
        w(0x2AAA, 0x55)
        w(0x5555, 0xB0)
        w(0x0000, bank and 1)
        Thread.sleep(5)
    }

    fun readSave(info: CartInfo, gba: GbaSave = info.gbaSave): ByteArray {
        if (info.mode == CartMode.AGB) {
            if (!gba.readable) throw GbxException("Lecture « ${gba.label} » pas encore disponible dans cette version.")
            val out = ByteArray(gba.size)
            if (gba == GbaSave.FLASH128) {
                // 2 banques de 64 Ko
                for (bank in 0..1) {
                    checkCancel()
                    selectFlashBank(bank)
                    val off = bank * 0x10000
                    readStream(out, off, 0x10000, C.AGB_CART_READ_SRAM) { o -> setVar(V.ADDRESS, o) }
                    onProgress?.invoke(((bank + 1) * 0x10000L), out.size.toLong())
                }
                selectFlashBank(0)
            } else {
                readStream(out, 0, out.size, C.AGB_CART_READ_SRAM) { o -> setVar(V.ADDRESS, o) }
                onProgress?.invoke(out.size.toLong(), out.size.toLong())
            }
            return out
        }
        if (info.saveSize == 0) throw GbxException("Cette cartouche n'a pas de sauvegarde.")
        if (info.mbc == Mbc.UNSUPPORTED) throw GbxException("« ${info.mapperName} » n'est pas encore pris en charge.")
        val out = ByteArray(info.saveSize)
        cartWrite(0x0000, 0x0A)
        if (info.mbc == Mbc.MBC1 && ramBanks(info) > 1) cartWrite(0x6000, 1)
        try {
            val bs = ramBankSize(info)
            for (b in 0 until ramBanks(info)) {
                selectRamBank(info, b)
                readStream(out, b * bs, bs, C.DMG_CART_READ) { o ->
                    setVar(V.ADDRESS, 0xA000 + o); setVar(V.DMG_ACCESS_MODE, 3); setVar(V.DMG_READ_CS_PULSE, 1)
                }
                setVar(V.DMG_READ_CS_PULSE, 0)
                onProgress?.invoke(((b + 1) * bs).toLong(), out.size.toLong())
            }
        } finally {
            setVar(V.DMG_READ_CS_PULSE, 0)
            cartWrite(0x0000, 0x00)
        }
        return out
    }

    fun writeSave(info: CartInfo, data: ByteArray, gba: GbaSave = info.gbaSave) {
        if (info.mode == CartMode.AGB) {
            if (!gba.writable) throw GbxException("Écriture « ${gba.label} » pas encore disponible dans cette version.")
            // Accepter une taille inférieure (padding) ou exacte
            if (data.size > gba.size) throw GbxException("Taille de sauvegarde trop grande (${data.size} o > ${gba.size} o).")
            val payload = if (data.size == gba.size) data else data.copyOf(gba.size)
            if (gba == GbaSave.FLASH128) {
                // 2 banques de 64 Ko (comme en lecture)
                for (bank in 0..1) {
                    selectFlashBank(bank)
                    setVar(V.TRANSFER_SIZE, 0x100); setVar(V.ADDRESS, 0)
                    var pos = 0
                    val off = bank * 0x10000
                    while (pos < 0x10000) {
                        checkCancel()
                        val n = min(0x100, 0x10000 - pos)
                        if (n != 0x100) setVar(V.TRANSFER_SIZE, n)
                        link.write(C.AGB_CART_WRITE_SRAM)
                        link.write(payload.copyOfRange(off + pos, off + pos + n)); ackOrThrow()
                        pos += n
                        onProgress?.invoke((off + pos).toLong(), payload.size.toLong())
                    }
                }
                selectFlashBank(0)
                setVar(V.ADDRESS, 0)
                return
            }
            // SRAM / SRAM64 / FLASH64 : écriture linéaire
            setVar(V.TRANSFER_SIZE, 0x100); setVar(V.ADDRESS, 0)
            var pos = 0
            while (pos < payload.size) {
                checkCancel()
                val n = min(0x100, payload.size - pos)
                if (n != 0x100) setVar(V.TRANSFER_SIZE, n)
                link.write(C.AGB_CART_WRITE_SRAM)
                link.write(payload.copyOfRange(pos, pos + n)); ackOrThrow()
                pos += n
                onProgress?.invoke(pos.toLong(), payload.size.toLong())
            }
            setVar(V.ADDRESS, 0)
            return
        }
        if (info.saveSize == 0) throw GbxException("Cette cartouche n'a pas de sauvegarde.")
        if (data.size != info.saveSize) throw GbxException("Taille de sauvegarde incorrecte (${data.size} o au lieu de ${info.saveSize} o).")
        cartWrite(0x0000, 0x0A)
        if (info.mbc == Mbc.MBC1 && ramBanks(info) > 1) cartWrite(0x6000, 1)
        try {
            val bs = ramBankSize(info)
            for (b in 0 until ramBanks(info)) {
                selectRamBank(info, b)
                setVar(V.TRANSFER_SIZE, 0x100); setVar(V.ADDRESS, 0xA000)
                setVar(V.DMG_ACCESS_MODE, 4); setVar(V.DMG_WRITE_CS_PULSE, 1)
                var pos = 0
                while (pos < bs) {
                    checkCancel()
                    val n = min(0x100, bs - pos)
                    if (n != 0x100) setVar(V.TRANSFER_SIZE, n)
                    link.write(C.DMG_CART_WRITE_SRAM)
                    link.write(data.copyOfRange(b * bs + pos, b * bs + pos + n)); ackOrThrow()
                    pos += n
                }
                setVar(V.ADDRESS, 0); setVar(V.DMG_WRITE_CS_PULSE, 0)
                onProgress?.invoke(((b + 1) * bs).toLong(), data.size.toLong())
            }
        } finally {
            setVar(V.DMG_WRITE_CS_PULSE, 0)
            cartWrite(0x0000, 0x00)
        }
    }

    // ------------------------------------------------------------------ flash ROM (flashcarts)

    /** Expose l'annulation au moteur de flash. */
    fun checkCancelPublic() = checkCancel()

    /** Code firmware de la broche WE : 1 = WR, 2 = AUDIO, 3 = WR+RESET, 0 = non défini (FlashGBX). */
    fun weCode(pin: String): Int = when (pin.trim().uppercase()) {
        "WR" -> 1
        "AUDIO" -> 2
        "WR+RESET", "WR_RESET" -> 3
        else -> 0
    }

    /** Variable firmware FLASH_WE_PIN. (Avant : 0/1 — mauvaises valeurs : WR=1, AUDIO=2.) */
    fun setWePin(pin: String) {
        val c = weCode(pin)
        if (c != 0) setVar(V.FLASH_WE_PIN, c)
    }

    /** Réglage d'une variable firmware par son nom (FLASH_*, STATUS_REGISTER_*, PULLUPS_ENABLED…). */
    fun setFlashVar(name: String, value: Int) = setVar(V.valueOf(name), value)

    /**
     * Envoie des commandes flash au firmware (CART_WRITE_FLASH_CMD, flag « flashcart » = 1) :
     * une seule trame et un seul ACK pour jusqu'à 100 commandes. Le firmware applique la broche WE
     * du profil (comme FlashGBX). DMG : valeur 8 bits ; AGB : adresse >> 1 et valeur 16 bits.
     */
    fun writeFlashCommands(commands: List<Pair<Int, Int>>, isAgb: Boolean) {
        var i = 0
        while (i < commands.size) {
            checkCancel()
            val n = min(100, commands.size - i)
            val buf = ByteArray(3 + n * 6)
            buf[0] = C.CART_WRITE_FLASH_CMD.toByte(); buf[1] = 1; buf[2] = n.toByte()
            for (k in 0 until n) {
                val (a, v) = commands[i + k]
                val off = 3 + k * 6
                putU32(buf, off, if (isAgb) a ushr 1 else a)
                buf[off + 4] = (v ushr 8).toByte(); buf[off + 5] = v.toByte()
            }
            var tries = 3
            while (true) {
                link.write(buf)
                try { ackOrThrow(); break } catch (e: GbxException) { if (--tries == 0) throw e; link.drain() }
            }
            i += n
        }
    }

    // ---- écriture ROM « rapide » : le firmware programme lui-même la puce (FLASH_PROGRAM) ----

    /**
     * Donne au firmware le jeu de commandes, la méthode (1 = octet par octet, 2 = buffer), la broche WE
     * et le modèle de séquence (6 commandes max ; null = champ dynamique PA/PD/SA/BS → 0).
     */
    fun configureFlashProgram(commandSet: Int, method: Int, we: Int, template: List<Pair<Int, Int>?>, isAgb: Boolean) {
        requireModernFirmware("Flash de ROM")
        val buf = ByteArray(4 + 6 * 6)
        buf[0] = C.SET_FLASH_CMD.toByte(); buf[1] = commandSet.toByte(); buf[2] = method.toByte(); buf[3] = we.toByte()
        for (i in 0 until 6) {
            val t = template.getOrNull(i)
            val off = 4 + i * 6
            val a = t?.first ?: 0
            val v = t?.second ?: 0
            putU32(buf, off, if (isAgb) a ushr 1 else a)
            buf[off + 4] = (v ushr 8).toByte(); buf[off + 5] = v.toByte()
        }
        link.write(buf)
        ackOrThrow()
    }

    /** Désactive la séquence de changement de banque propre au firmware (profils sans « flash_commands_on_bank_1 »). */
    fun clearBankChangeCmd() {
        link.write(C.DMG_SET_BANK_CHANGE_CMD, 0)
        ackOrThrow()
    }

    /** Sélectionne la banque ROM (mapper) et renvoie l'adresse de début de la fenêtre. */
    fun selectBankForFlash(mbc: Mbc, bank: Int): Int = selectRomBank(mbc, bank)

    /**
     * Programme [data] à partir de [address] : blocs de 1 Ko envoyés au firmware, qui exécute la
     * séquence d'écriture et vérifie le registre d'état. Port de LK_Device.WriteROM (FlashGBX).
     */
    fun flashProgramRegion(address0: Int, data: ByteArray, flashBufferSize: Int, isAgb: Boolean, onChunk: (Int) -> Unit) {
        requireModernFirmware("Flash de ROM")
        val length = min(0x400, data.size)
        if (length == 0) return
        val num = (data.size + length - 1) / length
        val numChunks = (flashBufferSize + length - 1) / length
        setVar(V.TRANSFER_SIZE, length)
        setVar(V.BUFFER_SIZE, flashBufferSize)
        var address = address0
        var skipInit = false
        var ret = 0
        for (i in 0 until num) {
            checkCancel()
            val chunk = ByteArray(length) { 0xFF.toByte() }
            val from = i * length
            System.arraycopy(data, from, chunk, 0, min(length, data.size - from))
            val allFF = chunk.all { it == 0xFF.toByte() }
            if ((numChunks == 1 || flashBufferSize == 0) && allFF) {
                skipInit = false          // bloc vide : rien à écrire (la puce est déjà à FF)
            } else {
                if (!skipInit) {
                    setVar(V.ADDRESS, if (isAgb) address ushr 1 else address)
                    skipInit = true
                }
                if (ret != 0x03) link.write(C.FLASH_PROGRAM)
                link.write(chunk)
                val a = link.readExact(1, 10000)
                    ?: throw GbxException("Écriture flash : plus de réponse du lecteur à 0x%X.".format(address))
                ret = a[0].toInt() and 0xFF
                if (ret != 0x01 && ret != 0x03) throw GbxException(
                    "Écriture flash refusée à 0x%X (réponse 0x%02X) : contacts, alimentation OTG ou mauvais profil ?".format(address, ret))
            }
            address += length
            onChunk(length)
        }
    }

    /** Relit la ROM de la cartouche et la compare à [rom]. Renvoie l'offset du 1er octet différent, ou -1. */
    fun verifyRom(rom: ByteArray, mbc: Mbc, isAgb: Boolean, onProgress: (Int) -> Unit): Int {
        val blk = 0x4000
        var pos = 0
        while (pos < rom.size) {
            checkCancel()
            val n = min(blk, rom.size - pos)
            val d: ByteArray
            if (isAgb) {
                d = readRom(pos, n)
            } else {
                val bank = pos / blk
                d = if (bank == 0) readRom(0, n) else {
                    val base = if (mbc == Mbc.MBC1 && (bank and 0x1F) == 0) 0x0000 else 0x4000
                    readRom(base, n, prepare = { selectRomBank(mbc, bank) })
                }
            }
            for (i in 0 until n) if (d[i] != rom[pos + i]) return pos + i
            pos += n
            onProgress(pos)
        }
        return -1
    }

    /**
     * Lecture brute d'octets à une adresse (mode ROM courant) pour Flash ID / polling.
     */
    fun readFlashBytes(address: Int, length: Int): ByteArray {
        return when (mode) {
            CartMode.AGB -> readRom(address, length)
            else -> readRom(address, length)
        }
    }

    fun close() { powerOff(force = true); link.close() }
}