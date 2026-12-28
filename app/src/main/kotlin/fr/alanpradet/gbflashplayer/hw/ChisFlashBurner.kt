package fr.alanpradet.gbflashplayer.hw

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Driver ChisFlash Burner (beggar_socket / STM32F103 CDC).
 * VID 0x0483, PID 0x0721, 115200 8N1, little-endian.
 * Protocole: https://github.com/tautcony/beggar_socket
 *
 * Important: le bank-switching (GBC ET GBA) est fait par l'hote.
 *
 * Changements de cette version :
 *  - GBA Flash 64/128 Ko : bank switching (AA@5555, 55@2AAA, B0@5555, bank@0000),
 *    effacement avant ecriture, verification apres ecriture.
 *  - GBC : diagnostic detaille de la lecture de save (stats par banque, test RAM
 *    activee/desactivee, double lecture comparee), refus d'enregistrer une save
 *    entierement a 0xFF (RAM non lue).
 *  - GBC : verification apres ecriture de save.
 *  - GBC : masque de banque RAM correct pour MBC5 + vibration.
 *  - GBC : dump ROM MBC1 correct pour les banques 0x20 / 0x40 / 0x60.
 *  - Lecture d'en-tete : petit delai de stabilisation.
 */
class ChisFlashBurner(private val link: UsbLink) {

    class ChisException(message: String) : Exception(message)

    private object Cmd {
        const val GBA_READ_ID = 0xF0
        const val GBA_ERASE_CHIP = 0xF1
        const val GBA_PROGRAM = 0xF4
        const val GBA_READ = 0xF6
        const val GBA_RAM_WRITE = 0xF7
        const val GBA_RAM_READ = 0xF8
        const val GBA_RAM_FLASH = 0xF9
        const val GBC_DIRECT_WRITE = 0xFA
        const val GBC_READ = 0xFB
        const val GBC_PROGRAM = 0xFC
    }

    var onProgress: ((done: Long, total: Long) -> Unit)? = null
    var onLog: ((String) -> Unit)? = null
    @Volatile var cancelled = false

    val deviceName: String = "ChisFlash Burner"
    val firmwareLabel: String = "beggar_socket"

    private var mode: CartMode = CartMode.DMG

    fun open() {
        link.setBaud(115200)
        hardReset()
        experimentalCartPower?.let { sendCartPower(it) }
    }

    /**
     * EXPERIMENTAL : commande 0xA0 "cart power" (taille 6, 1 octet de donnee).
     * La signification de l'octet (3,3 V / 5 V) n'est pas documentee ici : a verifier dans le
     * client web (tautcony/beggar_socket) ou le fork FlashGBX de Rai.
     * ATTENTION : sur le firmware public, 0xA0 est inconnu et BLOQUE le lecteur
     * jusqu'au debranchement/rebranchement USB. Desactive par defaut.
     */
    private fun sendCartPower(value: Int) {
        onLog?.invoke("[experimental] cart power 0xA0 = $value")
        write(packet(0xA0, byteArrayOf(value.toByte())))
        Thread.sleep(100)
        link.drain()
    }

    /** Reset DTR + purge complete du buffer RX. */
    private fun hardReset() {
        try {
            link.setDtr(true)
            Thread.sleep(80)   // cfb v0.5.0 : le firmware a besoin d'un DTR haut >= 60 ms pour voir le reset
            link.setDtr(false)
            Thread.sleep(80)
        } catch (_: Exception) {}
        link.drain()
        Thread.sleep(30)
        link.drain()
    }

    /** Avant chaque commande : s'assurer qu'il ne reste rien en RX. */
    private fun syncBus() {
        link.drain()
        Thread.sleep(5)
    }

    fun close() {
        // Rend le lecteur en 3,3 V (defaut) avant de fermer, au mieux (echoue sans effet si debranche).
        if (burnerAt5v) {
            try { write(packet(0xA0, byteArrayOf(1))); burnerAt5v = false; power5v = false } catch (_: Exception) {}
        }
        try { link.close() } catch (_: Exception) {}
    }

    fun identify() {
        onLog?.invoke("ChisFlash Burner pret (115200 baud).")
    }

    fun setMode(m: CartMode) {
        mode = m
        if (m == CartMode.AGB) {
            // GBA = 3,3 V : si le lecteur est encore en 5 V (cet objet OU un precedent), on revient en 3,3 V.
            if (burnerAt5v || power5v) switchCartPower(1)
        } else {
            if (burnerAt5v) power5v = true                                   // deja en 5 V (objet precedent)
            else if (gbPower5V && !power5v) switchCartPower(2)               // option « forcer le 5 V »
        }
    }

    fun powerOff(force: Boolean = false) {
        link.drain()
    }

    // ------------------------------------------------------------------ alimentation cartouche (0xA0)

    /** true quand la cartouche GB est alimentee en 5 V (0xA0, mode 2). */
    private var power5v = false

    /** Reponse minimale du lecteur ? (lit 1 octet en 0x0134). false = lecteur muet / bloque. */
    private fun cartPing(timeoutMs: Int = 1500): Boolean = try {
        link.drain()
        write(packet(Cmd.GBC_READ, u32(0x0134) + u16(1)))
        link.readExact(3, timeoutMs) != null
    } catch (_: Exception) { false }

    /**
     * Commande 0xA0 du client web officiel : 0 = coupee, 1 = 3,3 V (defaut), 2 = 5 V.
     * Le client pulse DTR et RTS apres un changement d'alimentation.
     * ATTENTION : sur un firmware sans cette commande, le lecteur se bloque jusqu'au
     * debranchement / rebranchement USB -> on le detecte avec cartPing() et on renvoie false.
     */
    private fun switchCartPower(modeValue: Int): Boolean {
        val label = when (modeValue) { 0 -> "coupee"; 1 -> "3,3 V"; else -> "5 V" }
        onLog?.invoke("Alimentation cartouche : $label (0xA0)...")
        try { write(packet(0xA0, byteArrayOf(modeValue.toByte()))) } catch (_: Exception) { return false }
        Thread.sleep(200)
        try {
            link.setDtr(true); link.setRts(true)
            Thread.sleep(80)
            link.setDtr(false); link.setRts(false)
            Thread.sleep(80)
        } catch (_: Exception) {}
        link.drain()
        Thread.sleep(300)
        val alive = cartPing()
        if (alive) { power5v = (modeValue == 2); burnerAt5v = power5v }
        return alive
    }

    // ------------------------------------------------------------------ protocole

    private fun packet(cmd: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val size = 2 + 1 + payload.size + 2
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(size.toShort())
            .put(cmd.toByte())
            .put(payload)
            .putShort(0)
            .array()
    }

    private fun u32(v: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    private fun u16(v: Int): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()

    private fun write(data: ByteArray) {
        link.write(data)
        // Laisse le MCU demarrer le traitement (CDC USB)
        Thread.sleep(2)
    }

    private fun readExact(n: Int, timeoutMs: Int = 5000): ByteArray {
        // 2 tentatives : parfois un octet parasite desynchronise le flux
        var lastErr: Exception? = null
        repeat(2) { attempt ->
            try {
                val data = link.readExact(n, timeoutMs)
                    ?: throw ChisException("Timeout lecture ($n o attendus). Rebranche le lecteur.")
                return data
            } catch (e: Exception) {
                lastErr = e
                if (attempt == 0) {
                    link.drain()
                    Thread.sleep(20)
                }
            }
        }
        throw lastErr ?: ChisException("Timeout lecture")
    }

    private fun expectOk(timeoutMs: Int = 10000) {
        val b = readExact(1, timeoutMs)[0].toInt() and 0xFF
        if (b != 0xAA) {
            // Possible desync : purger et signaler
            link.drain()
            throw ChisException("Erreur lecteur (0x%02X)".format(b))
        }
    }

    private fun checkCancel() {
        if (cancelled) throw ChisException("Operation annulee.")
    }

    // ------------------------------------------------------------------ diagnostic

    private fun hex(b: ByteArray, n: Int = 8): String =
        b.take(n).joinToString(" ") { "%02X".format(it) }

    private fun shortSha(b: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(b).take(4).joinToString("") { "%02x".format(it) }

    private fun logStats(label: String, b: ByteArray) {
        val ff = b.count { it == 0xFF.toByte() }
        val z = b.count { it == 0.toByte() }
        onLog?.invoke("$label : ${b.size} o, FF=$ff, 00=$z, sha=${shortSha(b)}, debut=${hex(b)}")
    }

    private fun allFf(b: ByteArray): Boolean = b.all { it == 0xFF.toByte() }

    // ------------------------------------------------------------------ GBC bas niveau

    /** Ecrit 1 octet sur le bus GBC (ex: registres MBC). */
    private fun gbcWriteByte(address: Int, value: Int) {
        write(packet(Cmd.GBC_DIRECT_WRITE, u32(address) + byteArrayOf(value.toByte())))
        expectOk()
    }

    /** Selectionne une banque ROM selon le MBC. */
    private fun selectRomBank(mbc: Mbc, bank: Int) {
        when (mbc) {
            Mbc.MBC1 -> {
                // mode 16/8
                gbcWriteByte(0x6000, 0)
                gbcWriteByte(0x2000, bank and 0x1F)
                gbcWriteByte(0x4000, (bank shr 5) and 0x03)
            }
            Mbc.MBC2 -> gbcWriteByte(0x2100, bank and 0x0F)
            Mbc.MBC3 -> gbcWriteByte(0x2000, bank and 0x7F)
            Mbc.MBC5 -> {
                gbcWriteByte(0x2000, bank and 0xFF)
                gbcWriteByte(0x3000, (bank shr 8) and 0x01)
            }
            else -> {
                // fallback MBC5-like (ChisFlash MBC5)
                gbcWriteByte(0x2000, bank and 0xFF)
                gbcWriteByte(0x3000, (bank shr 8) and 0x01)
            }
        }
    }

    /**
     * Selectionne une banque RAM.
     * [rumble] : sur MBC5 + vibration, le bit 3 commande le moteur -> seulement 3 bits de banque.
     */
    private fun selectRamBank(mbc: Mbc, bank: Int, rumble: Boolean = false) {
        when (mbc) {
            Mbc.MBC1 -> {
                gbcWriteByte(0x6000, 1) // mode 4/32
                Thread.sleep(1)
                gbcWriteByte(0x4000, bank and 0x03)
            }
            Mbc.MBC3 -> gbcWriteByte(0x4000, bank and 0x03)
            // Mode flashcart : le logiciel d'origine ecrit le numero de banque sur 8 bits (multi-jeux : jeu N = banques 4N..4N+3)
            Mbc.MBC5 -> gbcWriteByte(0x4000, bank and (if (rumble) 0x07 else if (mbc5StandardRam) 0xFF else 0x0F))
            else -> gbcWriteByte(0x4000, bank and 0x0F)
        }
        Thread.sleep(3)
    }

    /**
     * OBSERVATION (journaux Pokemon Bleu) : sur ce lecteur, une ecriture dans les registres du mapper a une
     * adresse < 0x4000 (activation / desactivation de la RAM) est AUSSI ecrite dans la SRAM de la cartouche,
     * a l'offset (adresse & 0x1FFF) de la banque selectionnee : l'octet 0 de la RAM valait 0x0A (la valeur
     * d'activation) et changeait d'une lecture a l'autre. Les ecritures en 0x4000+ (choix de banque) n'ont rien
     * abime dans les journaux.
     * => on ecrit ces registres a une adresse alias (0x1FFF au lieu de 0x0000), on choisit la banque 0 AVANT
     * d'activer (seul l'octet [banque 0][0x1FFF] est sacrifie) et on choisit la valeur de desactivation pour
     * qu'elle soit identique a l'octet deja present (aucun degat supplementaire).
     */
    private var ramRegAddr = 0x1FFF
    private val ramAlias get() = ramRegAddr and 0x1FFF

    /**
     * false = comportement « logiciel d'origine ChisFlash » (MBC5) : activation de la RAM par 0x0A en 0x0000,
     * desactivation par 0x00 en 0x0000, aucun octet sacrifie / masque / « restaure ».
     * L'astuce d'alias (0x1FFF + valeur de desactivation = octet de donnees) a ete inventee pour une
     * cartouche OFFICIELLE MBC3 ; sur une flashcart a CPLD elle ecrit des valeurs quelconques dans la zone
     * des registres du mapper, ce que le logiciel d'origine ne fait jamais.
     */
    private var aliasActive = true
    private val NO_ALIAS = 1 shl 28

    private fun configureRamAlias(info: CartInfo) {
        when (effectiveMbc(info)) {
            Mbc.MBC2 -> { ramRegAddr = 0x0000; aliasActive = true }
            // Par defaut (false) : comportement historique, inchange. Active pour une flashcart a CPLD.
            Mbc.MBC5 ->
                if (mbc5StandardRam) { ramRegAddr = 0x0000; aliasActive = false }
                else { ramRegAddr = 0x1FFF; aliasActive = true }
            else -> { ramRegAddr = 0x1FFF; aliasActive = true }
        }
    }

    /** Offset (dans une banque) de l'octet touche par les ecritures de registre. */
    private fun aliasOffset(bankSize: Int): Int =
        if (!aliasActive) NO_ALIAS
        else if (bankSize > 0 && (bankSize and (bankSize - 1)) == 0) ramAlias and (bankSize - 1) else ramAlias % bankSize.coerceAtLeast(1)

    private fun enableRam() {
        // Plusieurs écritures + délai : certains MBC3 officiels (Pokémon Blue) sont lents à sortir du standby
        repeat(if (aliasActive) 3 else 1) {
            gbcWriteByte(ramRegAddr, 0x0A)
            Thread.sleep(2)
        }
        Thread.sleep(10)
    }

    /** [value] : ne doit pas valoir 0x0A (quartet bas) sinon la RAM resterait activee. */
    private fun disableRam(value: Int = 0x00) {
        val v = if (!aliasActive || (value and 0x0F) == 0x0A) 0x00 else (value and 0xFF)
        gbcWriteByte(ramRegAddr, v)
        Thread.sleep(2)
    }

    /** Taille de bloc de lecture GBC. Adaptative : retombe a 512 si le firmware n'accepte pas plus. */
    private var gbcChunk = 2048

    /**
     * Lecture brute GBC (pas de bank switch).
     * Avant : purge du tampon (15 ms de timeout) + pause a CHAQUE bloc de 512 o => ~22 ms perdues
     * par bloc, soit ~45 s de pur temps mort pour 1 Mo. Maintenant : une seule purge au debut,
     * blocs plus gros, detection d'octets parasites via link.pending(), repli automatique a 512 o.
     */
    private fun gbcReadRaw(address: Int, size: Int): ByteArray {
        val out = ByteArray(size)
        var off = 0
        syncBus()
        while (off < size) {
            checkCancel()
            var done = false
            var lastErr: Exception? = null
            for (attempt in 0 until 4) {
                val n = minOf(gbcChunk, size - off)
                try {
                    write(packet(Cmd.GBC_READ, u32(address + off) + u16(n)))
                    val r = readExact(2 + n, 6000)
                    if (link.pending() > 0) {
                        syncBus()
                        lastErr = ChisException("Flux desynchronise a l'offset $off")
                        if (gbcChunk > 512) gbcChunk = 512
                        continue
                    }
                    System.arraycopy(r, 2, out, off, n)
                    off += n
                    done = true
                    break
                } catch (e: Exception) {
                    if (cancelled) throw e
                    lastErr = e
                    syncBus()
                    if (gbcChunk > 512) {
                        gbcChunk = 512
                        onLog?.invoke("Lecture GBC : blocs reduits a 512 o (le lecteur n'accepte pas plus).")
                    }
                }
            }
            if (!done) throw lastErr ?: ChisException("Lecture GBC impossible a l'offset $off")
        }
        return out
    }

    private fun effectiveMbc(info: CartInfo): Mbc =
        if (info.mbc == Mbc.NONE || info.mbc == Mbc.UNSUPPORTED) Mbc.MBC5 else info.mbc

    private fun isRumble(info: CartInfo): Boolean =
        info.mapperName.contains("Rumble", ignoreCase = true)

    /**
     * Lit toute la RAM GBC une fois.
     * [verbose] : log des stats par banque (utile pour diagnostiquer une RAM non lue).
     */
    private fun readSaveGbcOnce(
        info: CartInfo,
        size: Int,
        verbose: Boolean,
        expected: ByteArray? = null,   // fourni apres une ecriture : permet de restaurer l'octet sacrifie
        keepEnabled: Boolean = false,  // true : ne pas desactiver la RAM a la fin (comme le logiciel d'origine)
    ): ByteArray {
        configureRamAlias(info)
        val mbc = effectiveMbc(info)
        val rumble = isRumble(info)
        val bankSize = minOf(size, 0x2000)
        val banks = if (size <= 0x2000) 1 else (size + 0x1FFF) / 0x2000
        val aliasOff = aliasOffset(bankSize)
        val out = ByteArray(size)
        // Banque 0 AVANT d'activer : le seul octet sacrifie est [banque 0][alias].
        if (banks > 1) selectRamBank(mbc, 0, rumble)
        enableRam()
        Thread.sleep(12)   // laisse la SRAM se stabiliser (critique sur MBC3 officiels)
        var finalValue = 0x00
        try {
            for (b in 0 until banks) {
                checkCancel()
                if (banks > 1) selectRamBank(mbc, b, rumble)
                val len = minOf(bankSize, size - b * bankSize)
                val chunk = gbcReadRaw(0xA000, len)
                System.arraycopy(chunk, 0, out, b * bankSize, len)
                if (verbose) logStats("  Banque RAM $b", chunk)
                onProgress?.invoke(((b + 1) * bankSize).toLong().coerceAtMost(size.toLong()), size.toLong())
            }
            if (expected != null && expected.size == size && aliasOff < size) {
                // Restaure [banque 0][alias] avec la valeur attendue (ecriture SRAM normale en 0xA000+)
                if (banks > 1) selectRamBank(mbc, 0, rumble)
                val want = expected[aliasOff].toInt() and 0xFF
                gbcWriteByte(0xA000 + aliasOff, want)
                Thread.sleep(2)
                finalValue = want
            } else {
                // La derniere banque reste selectionnee : desactiver avec SA valeur => aucun degat.
                val lastIdx = (banks - 1) * bankSize + aliasOff
                finalValue = if (lastIdx < size) out[lastIdx].toInt() and 0xFF else 0x00
            }
        } finally {
            if (!keepEnabled) try { disableRam(finalValue) } catch (_: Exception) {}
        }
        return out
    }

    private fun logDiff(expected: ByteArray, got: ByteArray, max: Int = 8) {
        var shown = 0
        for (k in expected.indices) {
            if (k < got.size && expected[k] != got[k]) {
                onLog?.invoke("    @%05X attendu %02X, lu %02X".format(k, expected[k].toInt() and 0xFF, got[k].toInt() and 0xFF))
                if (++shown >= max) break
            }
        }
    }

    private enum class RamProbe { ACCESSIBLE, NOT_ACCESSIBLE, UNKNOWN }

    /**
     * Test NON destructif de la RAM, a n'appeler que si toute la RAM lue vaut deja 0xFF
     * (rien a perdre) : ecrit 0x55 puis 0xAA en 0xA000, relit, puis remet l'octet d'origine.
     *  - ACCESSIBLE     : la RAM repond => elle est vraiment vide (pile HS / aucune partie).
     *  - NOT_ACCESSIBLE : la valeur ecrite n'est pas relue => RAM non selectionnee (CS/alim/mapper).
     */
    private fun probeRamAccess(info: CartInfo): RamProbe {
        configureRamAlias(info)
        val mbc = effectiveMbc(info)
        val rumble = isRumble(info)
        return try {
            if (info.saveSize > 0x2000) selectRamBank(mbc, 0, rumble)
            enableRam()
            Thread.sleep(10)
            val orig = gbcReadRaw(0xA000, 1)[0].toInt() and 0xFF
            var ok = true
            for (v in intArrayOf(0x55, 0xAA)) {
                gbcWriteByte(0xA000, v)
                Thread.sleep(2)
                val r = gbcReadRaw(0xA000, 1)[0].toInt() and 0xFF
                onLog?.invoke("  Sonde RAM : ecrit %02X, relu %02X".format(v, r))
                if (r != v) ok = false
            }
            gbcWriteByte(0xA000, orig)
            if (ok) RamProbe.ACCESSIBLE else RamProbe.NOT_ACCESSIBLE
        } catch (e: Exception) {
            onLog?.invoke("  Sonde RAM impossible : ${e.message}")
            RamProbe.UNKNOWN
        } finally {
            try { disableRam() } catch (_: Exception) {}
        }
    }

    // ------------------------------------------------------------------ GBA bas niveau

    /**
     * Lecture ROM GBA rapide : gros blocs (4096 o, max protocole 5000), purge du tampon UNE
     * fois au debut (et seulement en cas d'erreur) au lieu d'une purge de 15+ ms par bloc.
     * Un octet parasite desynchroniserait le flux : on detecte cela via link.pending()
     * (octets en trop apres la reponse attendue) et on relit le bloc.
     */
    private fun readRomGbaRaw(address: Int, size: Int): ByteArray {
        require(size % 2 == 0) { "Taille ROM GBA doit etre paire" }
        val out = ByteArray(size)
        var off = 0
        val chunk = 4096
        syncBus()
        while (off < size) {
            checkCancel()
            var n = minOf(chunk, size - off)
            if (n % 2 != 0) n -= 1
            if (n <= 0) break
            var resp: ByteArray? = null
            var lastErr: Exception? = null
            for (attempt in 0 until 3) {
                try {
                    write(packet(Cmd.GBA_READ, u32(address + off) + u16(n)))
                    val r = readExact(2 + n)
                    if (link.pending() > 0) {
                        // octets en trop : flux desynchronise -> on purge et on relit ce bloc
                        syncBus()
                        lastErr = ChisException("Flux desynchronise a l'offset $off")
                        continue
                    }
                    resp = r
                    break
                } catch (e: Exception) {
                    if (cancelled) throw e
                    lastErr = e
                    syncBus()
                }
            }
            if (resp == null) throw lastErr ?: ChisException("Lecture ROM GBA impossible a l'offset $off")
            System.arraycopy(resp, 2, out, off, n)
            off += n
            onProgress?.invoke(off.toLong(), size.toLong())
        }
        return out
    }

    /**
     * Lecture RAM GBA. [progressBase]/[progressTotal] permettent une barre de progression
     * continue quand on lit plusieurs banques ; [report]=false coupe les callbacks.
     */
    private fun readRamGbaRaw(
        address: Int,
        size: Int,
        progressBase: Long = 0L,
        progressTotal: Long = size.toLong(),
        report: Boolean = true,
    ): ByteArray {
        val out = ByteArray(size)
        var off = 0
        val chunk = 1024
        while (off < size) {
            checkCancel()
            val n = minOf(chunk, size - off)
            var resp: ByteArray? = null
            var lastErr: Exception? = null
            // Comme pour la ROM : un octet parasite (reste d'une commande precedente) decale
            // tout le flux -> on detecte les octets en trop et on relit le bloc.
            for (attempt in 0 until 4) {
                try {
                    if (attempt > 0) syncBus()
                    write(packet(Cmd.GBA_RAM_READ, u32(address + off) + u16(n)))
                    val r = readExact(2 + n)
                    Thread.sleep(1)
                    if (link.pending() > 0) {
                        syncBus()
                        lastErr = ChisException("Flux desynchronise (lecture SRAM, offset $off)")
                        continue
                    }
                    resp = r
                    break
                } catch (e: Exception) {
                    if (cancelled) throw e
                    lastErr = e
                    syncBus()
                }
            }
            if (resp == null) throw lastErr ?: ChisException("Lecture SRAM GBA impossible a l'offset $off")
            System.arraycopy(resp, 2, out, off, n)
            off += n
            if (report) onProgress?.invoke(progressBase + off, progressTotal)
        }
        return out
    }

    /**
     * Lecture SRAM GBA FIABLE : purge du flux, lecture « de reveil » jetee (certaines cartouches
     * renvoient n'importe quoi au premier acces apres une lecture ROM), puis lectures successives
     * jusqu'a obtenir deux resultats identiques. En dernier recours : vote majoritaire octet par octet.
     */
    private fun readRamGbaStable(address: Int, size: Int): ByteArray {
        syncBus()
        Thread.sleep(40)
        try { readRamGbaRaw(address, 16, report = false) } catch (_: ChisException) { /* reveil */ }
        val reads = ArrayList<ByteArray>()
        for (attempt in 0 until 6) {
            checkCancel()
            if (attempt == 3) { onLog?.invoke("  Lectures instables : reinitialisation du lecteur..."); hardReset() }
            val cur = readRamGbaRaw(address, size, report = attempt == 0)
            val prev = reads.lastOrNull()
            reads.add(cur)
            if (prev != null) {
                if (prev.contentEquals(cur)) {
                    if (attempt > 1) onLog?.invoke("  Lecture stabilisee apres ${attempt + 1} passes.")
                    return cur
                }
                val bad = size.let { n -> (0 until n).count { prev[it] != cur[it] } }
                onLog?.invoke("  Lecture ${attempt + 1} differente de la precedente ($bad octet(s))...")
                if (bad <= 8) logDiff(prev, cur)
            }
        }
        // Vote majoritaire
        onLog?.invoke("  Pas de lecture stable : vote majoritaire sur ${reads.size} lectures.")
        val out = ByteArray(size)
        var unsure = 0
        for (i in 0 until size) {
            val counts = IntArray(256)
            for (r in reads) counts[r[i].toInt() and 0xFF]++
            var best = 0
            for (v in 1..255) if (counts[v] > counts[best]) best = v
            if (counts[best] * 2 <= reads.size) unsure++
            out[i] = best.toByte()
        }
        if (unsure > 0) {
            throw ChisException(
                "Lecture de la sauvegarde instable ($unsure octet(s) incertains). " +
                        "Nettoie les contacts de la cartouche / reessaie. Rien n'a ete enregistre."
            )
        }
        return out
    }

    private fun writeRamGbaRaw(address: Int, data: ByteArray) {
        var off = 0
        val chunk = 2048
        while (off < data.size) {
            checkCancel()
            val n = minOf(chunk, data.size - off)
            write(packet(Cmd.GBA_RAM_WRITE, u32(address + off) + data.copyOfRange(off, off + n)))
            expectOk()
            off += n
            onProgress?.invoke(off.toLong(), data.size.toLong())
        }
    }

    private fun writeRamFlashGbaRaw(
        address: Int,
        data: ByteArray,
        progressBase: Long = 0L,
        progressTotal: Long = data.size.toLong(),
    ) {
        var off = 0
        val chunk = 1024
        while (off < data.size) {
            checkCancel()
            val n = minOf(chunk, data.size - off)
            write(packet(Cmd.GBA_RAM_FLASH, u32(address + off) + data.copyOfRange(off, off + n)))
            expectOk(10_000)
            off += n
            onProgress?.invoke(progressBase + off, progressTotal)
        }
    }

    // ---- GBA : commandes Flash de sauvegarde (bank switching, effacement)

    /** Ecrit 1 octet dans la RAM/Flash de sauvegarde GBA (commandes). */
    private fun gbaRamWriteByte(addr: Int, v: Int) {
        write(packet(Cmd.GBA_RAM_WRITE, u32(addr) + byteArrayOf(v.toByte())))
        expectOk()
    }

    /** Bank switching Flash 128 Ko : AA@5555, 55@2AAA, B0@5555, bank@0000. */
    private fun gbaFlashSelectBank(bank: Int) {
        gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0xAA)
        gbaRamWriteByte(GBA_RAM_BASE + 0x2AAA, 0x55)
        gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0xB0)
        gbaRamWriteByte(GBA_RAM_BASE + 0x0000, bank and 0x01)
        Thread.sleep(5)
    }

    /** Efface toute la puce de sauvegarde Flash, puis attend que la lecture renvoie 0xFF. */
    private fun gbaFlashEraseChip() {
        onLog?.invoke("Effacement de la Flash de sauvegarde...")
        gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0xAA)
        gbaRamWriteByte(GBA_RAM_BASE + 0x2AAA, 0x55)
        gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0x80)
        gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0xAA)
        gbaRamWriteByte(GBA_RAM_BASE + 0x2AAA, 0x55)
        gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0x10)
        val deadline = System.currentTimeMillis() + 15_000
        var okCount = 0
        while (System.currentTimeMillis() < deadline) {
            checkCancel()
            Thread.sleep(60)
            val b = readRamGbaRaw(GBA_RAM_BASE, 2, report = false)
            if (b[0] == 0xFF.toByte() && b[1] == 0xFF.toByte()) {
                okCount++
                if (okCount >= 3) return
            } else {
                okCount = 0
            }
        }
        throw ChisException("Effacement de la Flash de sauvegarde : delai depasse.")
    }

    /** Repasse la Flash en mode lecture (sortie ID / etat inconnu). */
    private fun gbaFlashResetReadMode() {
        try {
            gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0xAA)
            gbaRamWriteByte(GBA_RAM_BASE + 0x2AAA, 0x55)
            gbaRamWriteByte(GBA_RAM_BASE + 0x5555, 0xF0)
        } catch (_: Exception) {}
    }

    private fun readGbaFlashSave(size: Int): ByteArray {
        gbaFlashResetReadMode()
        if (size <= 0x10000) {
            return readRamGbaStable(GBA_RAM_BASE, size)
        }
        val out = ByteArray(size)
        val banks = (size + 0xFFFF) / 0x10000
        try {
            for (bank in 0 until banks) {
                gbaFlashSelectBank(bank)
                val len = minOf(0x10000, size - bank * 0x10000)
                val part = readRamGbaStable(GBA_RAM_BASE, len)
                System.arraycopy(part, 0, out, bank * 0x10000, len)
                onLog?.invoke("  Banque Flash $bank : sha=${shortSha(part)}, debut=${hex(part)}")
            }
        } finally {
            try { gbaFlashSelectBank(0) } catch (_: Exception) {}
        }
        if (banks == 2) {
            val a = out.copyOfRange(0, 0x10000)
            val b = out.copyOfRange(0x10000, 0x20000)
            if (a.contentEquals(b)) {
                onLog?.invoke("⚠ Les 2 banques Flash sont identiques : bank switching sans effet, ou puce 64 Ko.")
            }
        }
        return out
    }

    private fun writeGbaFlashSave(data: ByteArray, size: Int) {
        val padded = ByteArray(size) { 0xFF.toByte() }
        System.arraycopy(data, 0, padded, 0, minOf(data.size, size))

        gbaFlashResetReadMode()
        gbaFlashEraseChip()
        val banks = (size + 0xFFFF) / 0x10000
        try {
            for (bank in 0 until banks) {
                if (size > 0x10000) gbaFlashSelectBank(bank)
                val len = minOf(0x10000, size - bank * 0x10000)
                val part = padded.copyOfRange(bank * 0x10000, bank * 0x10000 + len)
                writeRamFlashGbaRaw(GBA_RAM_BASE, part, (bank * 0x10000).toLong(), size.toLong())
            }
        } finally {
            if (size > 0x10000) try { gbaFlashSelectBank(0) } catch (_: Exception) {}
        }

        onLog?.invoke("Verification de la Flash de sauvegarde...")
        val back = readGbaFlashSave(size)
        if (!back.contentEquals(padded)) {
            throw ChisException(
                "Verification echouee : la Flash de sauvegarde ne contient pas les donnees ecrites " +
                        "(attendu sha=${shortSha(padded)}, lu sha=${shortSha(back)})."
            )
        }
    }

    // ------------------------------------------------------------------ API

    fun readHeader(): CartInfo {
        // Jusqu'a 3 essais : la liaison CDC se desynchronise parfois
        var best: CartInfo? = null
        repeat(3) { attempt ->
            if (attempt > 0) {
                onLog?.invoke("Relecture en-tete (essai ${attempt + 1}/3)...")
                hardReset()
            } else {
                syncBus()
            }
            // Laisse le bus / la cartouche se stabiliser (1ere lecture parfois illisible)
            Thread.sleep(if (attempt == 0) 60L else 120L)
            val info = readHeaderOnce()
            if (info.headerOk) return info
            best = info
            Thread.sleep(40)
        }
        return best!!
    }

    private fun readHeaderOnce(): CartInfo {
        return when (mode) {
            CartMode.AGB -> {
                val h = readRomGbaRaw(0, 0x200)
                val allFf = h.all { it == 0xFF.toByte() }
                if (allFf) {
                    onLog?.invoke("Lecture GBA = 0xFF (cartouche vide, mal inseree ou mauvais mode ?)")
                }
                val romSize = 16 * 1024 * 1024
                val info = CartHeaders.parseGba(h, romSize)
                // Ne PAS forcer SRAM : les jeux officiels sont souvent EEPROM/Flash.
                // La detection fine se fait apres dump (signatures dans la ROM).
                val save = CartHeaders.gbaSaveByCode(info.code)
                info.copy(
                    gbaSave = save,
                    saveSize = if (save != GbaSave.NONE) save.size else 0
                )
            }
            CartMode.DMG -> {
                val h = gbcReadRaw(0x0000, 0x180)
                val allFf = h.all { it == 0xFF.toByte() }
                val allZero = h.all { it == 0.toByte() }
                if (allFf || allZero) {
                    onLog?.invoke("Lecture GBC vide (0xFF/0x00) — verifie mode, cartouche et contacts.")
                }
                CartHeaders.parseDmg(h)
            }
        }
    }

    fun dumpRom(info: CartInfo): ByteArray {
        onLog?.invoke("Lecture ROM (${info.romSize / 1024} Ko)...")
        return when (info.mode) {
            CartMode.AGB -> {
                val size = info.romSize.coerceIn(0x4000, 32 * 1024 * 1024).let {
                    if (it % 2 != 0) it + 1 else it
                }
                val rom = readRomGbaRaw(0, size)
                val detected = CartHeaders.detectGbaSave(rom)
                if (detected != GbaSave.NONE) {
                    onLog?.invoke("Type de sauvegarde detecte : ${detected.label}")
                }
                rom
            }
            CartMode.DMG -> dumpRomGbc(info)
        }
    }

    /** Dump GBC avec bank-switching (sinon ROM corrompue). */
    private fun dumpRomGbc(info: CartInfo): ByteArray {
        val romSize = info.romSize.coerceAtLeast(0x8000)
        val out = ByteArray(romSize)
        val bankSize = 0x4000
        val banks = (romSize + bankSize - 1) / bankSize
        val mbc = effectiveMbc(info)

        // Banque 0 : 0x0000-0x3FFF
        val b0 = gbcReadRaw(0x0000, minOf(bankSize, romSize))
        System.arraycopy(b0, 0, out, 0, b0.size)
        onProgress?.invoke(b0.size.toLong(), romSize.toLong())

        // Banques 1..N-1 : mappees en 0x4000-0x7FFF
        for (b in 1 until banks) {
            checkCancel()
            val len = minOf(bankSize, romSize - b * bankSize)
            val chunk: ByteArray
            if (mbc == Mbc.MBC1 && (b and 0x1F) == 0) {
                // MBC1 : les banques 0x20/0x40/0x60 ne sont pas adressables en 0x4000
                // (remappees en +1). On les lit en 0x0000 via le mode 1.
                gbcWriteByte(0x6000, 1)
                gbcWriteByte(0x4000, (b shr 5) and 0x03)
                Thread.sleep(3)
                chunk = gbcReadRaw(0x0000, len)
                gbcWriteByte(0x6000, 0)
            } else {
                selectRomBank(mbc, b)
                Thread.sleep(3) // laisser le mapper stabiliser
                chunk = gbcReadRaw(0x4000, len)
            }
            System.arraycopy(chunk, 0, out, b * bankSize, len)
            onProgress?.invoke(((b + 1) * bankSize).toLong().coerceAtMost(romSize.toLong()), romSize.toLong())
        }
        return out
    }

    fun readSave(info: CartInfo, gba: GbaSave = info.gbaSave): ByteArray {
        when (info.mode) {
            CartMode.AGB -> {
                val st = if (gba != GbaSave.NONE) gba else info.gbaSave
                when (st) {
                    GbaSave.NONE -> return ByteArray(0)
                    GbaSave.EEPROM -> throw ChisException(
                        "Backup impossible de la save : cette cartouche utilise de l'EEPROM " +
                                "(non supportée par le ChisFlash Burner)."
                    )
                    GbaSave.FLASH64, GbaSave.FLASH128 -> {
                        val size = st.size
                        onLog?.invoke("Lecture sauvegarde Flash ($size o)...")
                        return readGbaFlashSave(size)
                    }
                    else -> {
                        if (!st.readable) throw ChisException("Lecture '${st.label}' non supportee.")
                        val size = st.size.coerceAtLeast(0x2000)
                        onLog?.invoke("Lecture sauvegarde SRAM ($size o)...")
                        val data = readRamGbaStable(GBA_RAM_BASE, size)
                        logStats("  Save lue", data)
                        if (allFf(data) || data.all { it == 0.toByte() }) {
                            throw ChisException(
                                "La SRAM de la cartouche est entierement vide (0xFF/0x00) : aucune partie " +
                                        "enregistree, pile de sauvegarde HS, ou type de save mal detecte. " +
                                        "Rien n'a ete enregistre."
                            )
                        }
                        return data
                    }
                }
            }
            CartMode.DMG -> {
                val size = info.saveSize.coerceAtLeast(0)
                if (size <= 0) return ByteArray(0)
                onLog?.invoke("Lecture sauvegarde GB/GBC (${info.mapperName}, $size o)...")

                // --- Diagnostic A : l'en-tete ROM est-il lisible ?
                val hdr = gbcReadRaw(0x0134, 16)
                onLog?.invoke(
                    "  Titre ROM : " + hdr.take(15).map { if (it in 32..126) it.toInt().toChar() else '.' }
                        .joinToString("")
                )

                // --- Diagnostic B renforcé : activation multiple + hard-reset si besoin
                configureRamAlias(info)
                try {
                    if (size > 0x2000) selectRamBank(effectiveMbc(info), 0, isRumble(info))
                    disableRam()
                    Thread.sleep(5)
                    val off = gbcReadRaw(0xA000, 8)

                    enableRam()
                    Thread.sleep(12)
                    val on1 = gbcReadRaw(0xA000, 8)

                    // Deuxième essai d activation
                    enableRam()
                    Thread.sleep(15)
                    val on2 = gbcReadRaw(0xA000, 8)

                    onLog?.invoke("  RAM désactivée @A000 : ${hex(off)}")
                    onLog?.invoke("  RAM activée #1      : ${hex(on1)}")
                    onLog?.invoke("  RAM activée #2      : ${hex(on2)}")

                    if (allFf(off) && allFf(on1) && allFf(on2)) {
                        onLog?.invoke("  ⚠ RAM toujours à 0xFF → hard-reset + nouvel essai…")
                        hardReset()
                        Thread.sleep(100)
                        enableRam()
                        Thread.sleep(20)
                        val on3 = gbcReadRaw(0xA000, 8)
                        onLog?.invoke("  RAM après hard-reset : ${hex(on3)}")
                    }
                } catch (e: ChisException) {
                    throw e
                } catch (_: Exception) {}

                // --- Lecture 1 (detaillee) + lecture 2 (comparaison)
                val first = readSaveGbcOnce(info, size, verbose = true)
                logStats("  Lecture 1", first)
                val second = readSaveGbcOnce(info, size, verbose = false)
                logStats("  Lecture 2", second)

                if (!first.contentEquals(second)) {
                    val bankSz = minOf(size, 0x2000)
                    val aOff = aliasOffset(bankSz)
                    var other = 0
                    for (k in first.indices) if (first[k] != second[k] && (k % bankSz) != aOff) other++
                    if (other > 0) {
                        throw ChisException(
                            "Deux lectures successives de la sauvegarde sont differentes ($other octets) " +
                                    "(liaison ou alimentation instable). Rien n'a ete enregistre."
                        )
                    }
                    onLog?.invoke("  Lectures identiques sauf l'octet d'alias (0x%04X) : accepte.".format(aOff))
                }
                if (allFf(first)) {
                    onLog?.invoke("  RAM entierement a 0xFF : sonde d'ecriture/relecture...")
                    var probe = probeRamAccess(info)
                    if (probe == RamProbe.NOT_ACCESSIBLE && !power5v) {
                        onLog?.invoke("  RAM muette en 3,3 V : essai en 5 V (cartouches GB d'origine)...")
                        if (!switchCartPower(2)) {
                            throw ChisException(
                                "Le lecteur ne repond plus apres la commande 5 V (0xA0) : son firmware ne la gere " +
                                        "probablement pas. Debranche puis rebranche le lecteur."
                            )
                        }
                        Thread.sleep(100)
                        val again = readSaveGbcOnce(info, size, verbose = false)
                        logStats("  Lecture en 5 V", again)
                        if (!allFf(again)) return again
                        probe = probeRamAccess(info)
                    }
                    when (probe) {
                        RamProbe.ACCESSIBLE -> throw ChisException(
                            "La RAM repond (ecriture/relecture OK) mais elle est entierement vide (0xFF) : " +
                                    "aucune partie enregistree sur la cartouche, ou pile de sauvegarde HS. " +
                                    "Rien n'a ete enregistre."
                        )
                        RamProbe.NOT_ACCESSIBLE -> throw ChisException(
                            "La RAM de la cartouche ne repond pas, meme en 5 V : contacts sales, cartouche " +
                                    "de type different du header, ou cablage de la RAM non gere par ce lecteur. " +
                                    "Rien n'a ete enregistre."
                        )
                        RamProbe.UNKNOWN -> throw ChisException(
                            "RAM de la cartouche illisible (tout a 0xFF) et sonde impossible. Rien n'a ete enregistre."
                        )
                    }
                }
                return first
            }
        }
    }

    fun writeSave(info: CartInfo, data: ByteArray, gba: GbaSave = info.gbaSave) {
        if (data.isEmpty()) throw ChisException("Fichier de sauvegarde vide.")
        // Une save entierement a 0xFF (ou 0x00) vient presque toujours d'une lecture ratee.
        // L'ecrire pourrait detruire la vraie sauvegarde de la cartouche, et la
        // verification par relecture ne prouverait rien (FF relu = FF ecrit).
        if (allFf(data) || data.all { it == 0.toByte() }) {
            throw ChisException(
                "Ecriture refusee : le fichier de sauvegarde ne contient que des 0xFF/0x00 " +
                        "(lecture ratee ?). Cartouche non modifiee."
            )
        }
        onLog?.invoke("Ecriture sauvegarde (${data.size} o)...")
        when (info.mode) {
            CartMode.AGB -> {
                val st = if (gba != GbaSave.NONE) gba else info.gbaSave
                when (st) {
                    GbaSave.EEPROM -> throw ChisException(
                        "Écriture (flashage) de la save impossible : cette cartouche utilise de l'EEPROM " +
                                "(non supportée par le ChisFlash Burner)."
                    )
                    GbaSave.FLASH64, GbaSave.FLASH128 -> writeGbaFlashSave(data, st.size)
                    GbaSave.NONE -> throw ChisException("Aucun type de save GBA selectionne.")
                    else -> {
                        writeRamGbaRaw(GBA_RAM_BASE, data)
                        // Verification par relecture (avant : aucune, impossible de savoir si l'ecriture avait pris)
                        onLog?.invoke("Verification de la sauvegarde ecrite...")
                        syncBus()
                        var back = readRamGbaRaw(GBA_RAM_BASE, data.size, report = false)
                        if (!back.contentEquals(data)) {
                            onLog?.invoke("  Ecarts apres ecriture :")
                            logDiff(data, back)
                            // 1) relecture : distingue lecture instable / ecriture non prise en compte
                            back = readRamGbaRaw(GBA_RAM_BASE, data.size, report = false)
                            if (back.contentEquals(data)) {
                                onLog?.invoke("  Relecture OK : la premiere lecture etait instable.")
                            } else {
                                val bad = data.indices.filter { back[it] != data[it] }
                                onLog?.invoke("  Ecart persistant : ${bad.size} octet(s). Reecriture ciblee...")
                                if (bad.size <= 256) {
                                    for (k in bad) writeRamGbaRaw(GBA_RAM_BASE + k, byteArrayOf(data[k]))
                                    back = readRamGbaRaw(GBA_RAM_BASE, data.size, report = false)
                                }
                                if (!back.contentEquals(data)) {
                                    var diff = 0
                                    for (k in data.indices) if (back[k] != data[k]) diff++
                                    logStats("  Attendu", data)
                                    logStats("  Lu     ", back)
                                    logDiff(data, back)
                                    throw ChisException(
                                        "Verification echouee : $diff octet(s) different(s) apres ecriture SRAM GBA " +
                                                "(type de save mal detecte ? Flash/EEPROM au lieu de SRAM)."
                                    )
                                }
                            }
                        }
                        onLog?.invoke("Verification OK.")
                    }
                }
            }
            CartMode.DMG -> {
                configureRamAlias(info)
                onLog?.invoke(
                    "  RAM : registre d'activation en 0x%04X (%s).".format(
                        ramRegAddr, if (aliasActive) "alias, cartouche officielle" else "standard, comme le logiciel d'origine"
                    )
                )
                val mbc = effectiveMbc(info)
                val rumble = isRumble(info)
                val bankSize = 0x2000
                val banks = if (data.size <= bankSize) 1 else (data.size + bankSize - 1) / bankSize
                val aliasOff = aliasOffset(minOf(data.size, bankSize))
                // Mode « fidele au logiciel d'origine » (flashcart MBC5) : paquets de 4096 octets et la RAM
                // reste activee a la fin (le logiciel d'origine ne la desactive jamais).
                val faithful = !aliasActive && mbc == Mbc.MBC5
                if (faithful) onLog?.invoke("  Mode fidele au logiciel d'origine : paquets de 4096 o, RAM laissee activee.")
                if (banks > 1) selectRamBank(mbc, 0, rumble)
                enableRam()
                try {
                    for (b in 0 until banks) {
                        checkCancel()
                        if (banks > 1) selectRamBank(mbc, b, rumble)
                        val off = b * bankSize
                        val len = minOf(bankSize, data.size - off)
                        var pos = 0
                        val chunk = if (faithful) 4096 else 1024
                        while (pos < len) {
                            val n = minOf(chunk, len - pos)
                            write(
                                packet(
                                    Cmd.GBC_DIRECT_WRITE,
                                    u32(0xA000 + pos) + data.copyOfRange(off + pos, off + pos + n)
                                )
                            )
                            expectOk()
                            pos += n
                        }
                        onProgress?.invoke((off + len).toLong(), data.size.toLong())
                    }
                } finally {
                    // Derniere banque selectionnee : desactiver avec SA valeur => la RAM reste exactement = data.
                    val lastIdx = (banks - 1) * bankSize + aliasOff
                    val v = if (lastIdx < data.size) data[lastIdx].toInt() and 0xFF else 0x00
                    if (!faithful) try { disableRam(v) } catch (_: Exception) {}
                }

                // Verification : relire et comparer ([banque 0][alias] est restaure par la lecture elle-meme)
                onLog?.invoke("Verification de la sauvegarde ecrite...")
                val back = readSaveGbcOnce(info, data.size, verbose = false, expected = data, keepEnabled = faithful)
                val cmp = back.copyOf()
                if (aliasOff < cmp.size) cmp[aliasOff] = data[aliasOff]
                if (!cmp.contentEquals(data)) {
                    var diff = 0
                    for (k in cmp.indices) if (cmp[k] != data[k]) diff++
                    logStats("  Attendu", data)
                    logStats("  Lu     ", back)
                    logDiff(data, cmp)
                    throw ChisException(
                        "Verification echouee : $diff octet(s) different(s) entre la RAM de la cartouche et les donnees ecrites."
                    )
                }
                onLog?.invoke("Verification OK.")
                // Empreintes pour diagnostic : apres avoir debranche / rebranche la cartouche, une nouvelle
                // lecture doit donner EXACTEMENT ces sha (sinon la SRAM ne garde pas ses donnees : pile).
                logStats("  Save ecrite ", data)
                logStats("  Save relue  ", back)
            }
        }
    }

    /** Lit [total] octets de ROM GB en changeant de banque (fenetre fixe 0x0000 pour la banque 0, 0x4000 ensuite). */
    private fun readRomRangeGbc(total: Int, progressBase: Long, progressTotal: Long): ByteArray {
        val out = ByteArray(total)
        var off = 0
        while (off < total) {
            checkCancel()
            val bank = off ushr 14
            val n = minOf(0x4000, total - off)
            selectRomBank(Mbc.MBC5, bank)
            val addr = if (bank == 0) 0x0000 else 0x4000
            System.arraycopy(gbcReadRaw(addr, n), 0, out, off, n)
            off += n
            onProgress?.invoke(progressBase + off, progressTotal)
        }
        return out
    }

    /**
     * Flash ChisFlash MBC5 (profil FlashGBX « ChisFlash-MBC5 PLUS » : AMD, 3,3 V, commandes 0xAAA/0x555).
     * Avant : adresses lineaires sans changement de banque ni effacement => seuls les 32 premiers Ko
     * pouvaient etre programmes. Maintenant : test de blancheur, chip erase si besoin, programmation
     * banque par banque, verification par relecture.
     */
    private fun flashRomGbc(rom: ByteArray) {
        val total = rom.size
        val progTotal = total.toLong() * 3          // blank check + programmation + verification
        // Les cartouches ChisFlash MBC5 sont en 3,3 V : ne pas rester en 5 V (reglage pris pour une cartouche d'origine)
        if (burnerAt5v) switchCartPower(1)

        selectRomBank(Mbc.MBC5, 0)
        gbcWriteByte(0x0000, 0xF0)                  // reset flash
        Thread.sleep(5)

        onLog?.invoke("Test de blancheur de la zone a ecrire...")
        val current = readRomRangeGbc(total, 0, progTotal)
        val blank = current.all { it == 0xFF.toByte() }
        if (!blank) {
            onLog?.invoke("Cartouche non vide : effacement complet de la puce (jusqu'a 2 min)...")
            selectRomBank(Mbc.MBC5, 0)
            for ((a, v) in listOf(0xAAA to 0xAA, 0x555 to 0x55, 0xAAA to 0x80, 0xAAA to 0xAA, 0x555 to 0x55, 0xAAA to 0x10)) {
                gbcWriteByte(a, v)
            }
            val t0 = System.currentTimeMillis()
            var okCount = 0
            var lastLog = t0
            while (okCount < 3) {
                checkCancel()
                Thread.sleep(250)
                val b = gbcReadRaw(0x0000, 1)[0].toInt() and 0xFF
                okCount = if (b == 0xFF) okCount + 1 else 0
                val now = System.currentTimeMillis()
                if (now - lastLog > 15_000) { onLog?.invoke("  effacement en cours (${(now - t0) / 1000} s)..."); lastLog = now }
                if (now - t0 > 180_000) throw ChisException("Effacement de la puce trop long (> 3 min) : abandon.")
            }
            gbcWriteByte(0x0000, 0xF0)
            Thread.sleep(5)
            onLog?.invoke("Effacement termine (${(System.currentTimeMillis() - t0) / 1000} s).")
        } else {
            onLog?.invoke("Zone deja vierge : pas d'effacement.")
        }

        onLog?.invoke("Programmation...")
        val bufSize = 256
        var off = 0
        var curBank = -1
        while (off < total) {
            checkCancel()
            val bank = off ushr 14
            val inBank = off and 0x3FFF
            if (bank != curBank) { selectRomBank(Mbc.MBC5, bank); curBank = bank }
            val n = minOf(bufSize, total - off, 0x4000 - inBank)
            val addr = (if (bank == 0) 0x0000 else 0x4000) + inBank
            // Champ « buffer size » du protocole 0xFC : 0 = programmation octet par octet (AA/55/A0),
            // compatible avec toutes les puces. Une valeur > 0 active le « write buffer » (0x25),
            // que beaucoup de puces n'ont pas : le lecteur attend alors indefiniment (timeout).
            write(packet(Cmd.GBC_PROGRAM, u32(addr) + u16(gbcProgramBuffer) + rom.copyOfRange(off, off + n)))
            try {
                expectOk(if (off == 0) 60_000 else 15_000)
            } catch (e: ChisException) {
                throw ChisException(
                    "Programmation interrompue a l'offset 0x%06X : %s La puce a ete effacee mais pas reprogrammee ".format(off, e.message) +
                            "(debranche/rebranche le lecteur puis relance le flash)."
                )
            }
            off += n
            onProgress?.invoke(total.toLong() + off, progTotal)
            if (off == n) onLog?.invoke("  Premier bloc programme OK (mode ${if (gbcProgramBuffer == 0) "octet par octet" else "tampon $gbcProgramBuffer o"}).")
        }
        selectRomBank(Mbc.MBC5, 0)
        gbcWriteByte(0x0000, 0xF0)
        Thread.sleep(5)

        onLog?.invoke("Verification de la ROM ecrite...")
        val back = readRomRangeGbc(total, total.toLong() * 2, progTotal)
        if (!back.contentEquals(rom)) {
            var diff = 0
            for (k in rom.indices) if (rom[k] != back[k]) diff++
            logDiff(rom, back)
            throw ChisException("Verification du flash echouee : $diff octet(s) different(s).")
        }
        onLog?.invoke("Verification OK.")
    }

    fun flashRom(rom: ByteArray) {
        if (rom.isEmpty()) throw ChisException("ROM vide.")
        onLog?.invoke("Flash ${rom.size / 1024} Ko (${mode.label})...")
        when (mode) {
            CartMode.AGB -> {
                onLog?.invoke("Effacement de la puce...")
                write(packet(Cmd.GBA_ERASE_CHIP))
                expectOk(180_000)
                onLog?.invoke("Programmation...")
                var off = 0
                val bufSize = 256
                while (off < rom.size) {
                    checkCancel()
                    var n = minOf(bufSize, rom.size - off)
                    if (n % 2 != 0) n -= 1
                    if (n <= 0) break
                    write(
                        packet(
                            Cmd.GBA_PROGRAM,
                            u32(off) + u16(bufSize) + rom.copyOfRange(off, off + n)
                        )
                    )
                    expectOk(15_000)
                    off += n
                    onProgress?.invoke(off.toLong(), rom.size.toLong())
                }
            }
            CartMode.DMG -> flashRomGbc(rom)
        }
        onLog?.invoke("Flash termine")
    }

    /**
     * Y a-t-il une puce flash (réinscriptible) dans la cartouche ? Même principe que pour le GBxCart RW :
     * commande d'identification, la puce flash change ce qu'elle renvoie puis revient à l'identique après
     * remise à zéro ; une ROM Nintendo ne réagit pas. Aucune donnée écrite dans la puce ni dans la sauvegarde.
     */
    fun hasFlashChip(): Boolean? {
        fun blank(b: ByteArray) = b.all { it == 0xFF.toByte() } || b.all { it == 0x00.toByte() }
        return when (mode) {
            CartMode.AGB -> {
                val before = readRomGbaRaw(0, 8)
                // Lecture instable (contacts) ou pas de cartouche : on ne conclut rien
                if (!before.contentEquals(readRomGbaRaw(0, 8)) || blank(before)) return null
                val id = try { readFlashId() } catch (_: Exception) { before }
                val after = readRomGbaRaw(0, 8)
                val found = !id.copyOf(8).contentEquals(before) && after.contentEquals(before)
                if (found) onLog?.invoke("Puce flash détectée.")
                found
            }
            CartMode.DMG -> {
                val before = gbcReadRaw(0, 8)
                if (!before.contentEquals(gbcReadRaw(0, 8)) || blank(before)) return null
                // AMD (deux brochages d'adresses courants) et Intel/Sharp
                val sequences = listOf(
                    listOf(0x5555 to 0xAA, 0x2AAA to 0x55, 0x5555 to 0x90),
                    listOf(0x0AAA to 0xAA, 0x0555 to 0x55, 0x0AAA to 0x90),
                    listOf(0x0000 to 0x90),
                )
                var found = false
                for (seq in sequences) {
                    try {
                        seq.forEach { (a, v) -> gbcWriteByte(a, v) }
                        val id = gbcReadRaw(0, 8)
                        gbcWriteByte(0x0000, 0xF0)   // retour lecture normale (AMD)
                        gbcWriteByte(0x0000, 0xFF)   // retour lecture normale (Intel / Sharp)
                        gbcWriteByte(0x0000, 0xF0)
                        val after = gbcReadRaw(0, 8)
                        if (!id.contentEquals(before) && after.contentEquals(before)) { found = true; break }
                    } catch (_: Exception) { }
                }
                try { gbcWriteByte(0x0000, 0x00) } catch (_: Exception) {}   // RAM de sauvegarde désactivée
                if (found) onLog?.invoke("Puce flash détectée.")
                found
            }
        }
    }

    fun readFlashId(): ByteArray {
        write(packet(Cmd.GBA_READ_ID))
        val resp = readExact(2 + 8)
        return resp.copyOfRange(2, 10)
    }

    companion object {
        const val VID = 0x0483
        const val PID = 0x0721

        /**
         * Taille du tampon d'ecriture envoyee avec GBC_PROGRAM (0xFC). 0 = octet par octet (sur).
         * Mettre 32/64/256 uniquement pour une puce qui gere le « write buffer » (plus rapide).
         */
        @Volatile var gbcProgramBuffer: Int = 0

        /**
         * true (DEFINITIF) = cartouches MBC5 : registres RAM standards (0x0A / 0x00 en 0x0000), comme le logiciel
         * d'origine ChisFlash ; fonctionne aussi sur les cartouches officielles. false = ancien alias 0x1FFF.
         */
        @Volatile var mbc5StandardRam: Boolean = true

        /** null = ne rien envoyer (comportement normal). Voir sendCartPower(). */
        @Volatile var experimentalCartPower: Int? = null

        /** true = alimente les cartouches GB/GBC en 5 V d'emblee (commande 0xA0). Defaut : essai auto si la RAM est muette. */
        @Volatile var gbPower5V: Boolean = false

        /**
         * Etat REEL du lecteur (survit a la recreation de l'objet : l'app se reconnecte sans debrancher l'USB).
         * Indispensable pour ne JAMAIS laisser une cartouche GBA en 5 V.
         */
        @Volatile private var burnerAt5v: Boolean = false

        /** Base d'adresse RAM GBA utilisee par ton code (le firmware masque les bits hauts). */
        private const val GBA_RAM_BASE = 0x0E000000
    }
}