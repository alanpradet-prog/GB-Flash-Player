package fr.alanpradet.fgbxplayer.hw

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbManager

/**
 * Epilogue GB Operator — ÉTAPE 1 : détection + lecture des informations de la cartouche (lecture seule).
 *
 * Sources (rétro-ingénierie publique, recoupées) :
 *  - gbopyrator (N0ciple) : identifiants USB, format des commandes, CRC32-MPEG2, réponse « infos cartouche » ;
 *  - wii-gb-operator (licence MIT) : protocole du firmware 10.x reconstruit depuis des captures USB d'Epilogue
 *    Playback (blocs marqueurs « C0 DE » autour de chaque réponse) ;
 *  - jaames/gb-operator-reverse-engineering : liste des commandes.
 *
 * Identifiants USB : firmware 9.0 et plus récent = 0x16D0:0x123D ; ancien firmware = 0x1D50:0x6018.
 * Commande = 64 octets : 60 octets de contenu (octet 0 = type) + CRC32-MPEG2 sur ces 60 octets (petit-boutiste).
 * Sans CRC valide, le lecteur ne répond que des zéros.
 *
 * Commandes : 00 lire ROM, 01 écrire ROM, 02 lire save, 03 écrire save, 04 infos cartouche,
 * 05 mode DFU (mise à jour du firmware : JAMAIS envoyé ici).
 */
class GbOperator(private val usb: UsbManager, private val device: UsbDevice) {
    class GboException(msg: String) : Exception(msg)

    /** Infos lues par la commande 0x04. Les tailles ne sont fiables que sur l'ancien firmware. */
    data class Info(
        val present: Boolean,
        val gba: Boolean,
        val label: String,        // lettres lisibles du titre / code renvoyé par le lecteur
        val newFirmware: Boolean, // réponse encadrée par les marqueurs « C0 DE » (firmware 10.x)
        val raw: ByteArray,       // 60 octets bruts, pour le journal
    )

    companion object {
        const val VID = 0x16D0          // firmware 9.0+
        const val PID = 0x123D
        const val VID_OLD = 0x1D50      // firmware < 9.0
        const val PID_OLD = 0x6018
        const val PACKET = 64
        const val PAYLOAD = 60

        const val CMD_READ_SIGNATURE = 0x04
        const val GBA_OLD_FW = "GBA avec le GB Operator : firmware récent nécessaire (mets-le à jour avec Epilogue Playback)."
        // 0x05 = DFU : volontairement non défini ici.

        fun matches(d: UsbDevice): Boolean =
            (d.vendorId == VID && d.productId == PID) || (d.vendorId == VID_OLD && d.productId == PID_OLD)

        fun hex(b: ByteArray, from: Int = 0, to: Int = b.size): String =
            (from until minOf(to, b.size)).joinToString(" ") { "%02X".format(b[it].toInt() and 0xFF) }

        /** CRC32-MPEG2 : polynôme 0x04C11DB7, départ 0xFFFFFFFF, sans réflexion ni XOR final. */
        fun crc32Mpeg2(data: ByteArray, len: Int = data.size): Int {
            var crc = -1
            for (i in 0 until len) {
                crc = crc xor ((data[i].toInt() and 0xFF) shl 24)
                repeat(8) { crc = if (crc and Int.MIN_VALUE != 0) (crc shl 1) xor 0x04C11DB7 else crc shl 1 }
            }
            return crc
        }
    }

    var onLog: ((String) -> Unit)? = null

    /**
     * Pour une cartouche GB/GBC, la réponse 0x04 contient des octets de l'en-tête :
     * [13] 1re lettre du titre, [14] type de cartouche (0x147), [15] code taille ROM (0x148),
     * [16] code taille RAM (0x149), [17] somme de contrôle de l'en-tête, [18..19] somme globale.
     */
    fun toCartInfo(i: Info): CartInfo? {
        if (!i.present || i.gba) return null
        val r = i.raw
        fun b(k: Int) = r[k].toInt() and 0xFF
        val type = b(14); val romCode = b(15); val ramCode = b(16)
        if (romCode > 8) return null
        val mbc = CartHeaders.mbcOf(type)
        var ram = when (ramCode) { 2 -> 0x2000; 3 -> 0x8000; 4 -> 0x20000; 5 -> 0x10000; 1 -> 0x800; else -> 0 }
        if (mbc == Mbc.MBC2) ram = 0x200
        val title = if (b(13) in 0x20..0x7E) b(13).toChar().toString() else ""
        return CartInfo(
            mode = CartMode.DMG, title = title, code = "DMG",
            mapperName = CartHeaders.mapperNameOf(type), mbc = mbc,
            romSize = 0x8000 shl romCode, saveSize = ram,
            hasBattery = CartHeaders.hasBatteryType(type) && ram > 0,
            headerOk = true, romChecksum = (b(18) shl 8) or b(19)
        )
    }

    /**
     * [GB Flash Player] Signature de la cartouche renvoyée par la commande 0x04 — mêmes positions que la
     * « cartridge signature » de la documentation officielle d'Epilogue (epilogue.co/developers/wire-protocol),
     * vérifiées sur la capture GBA de Mister Chocos (13 jeux, 10/12/2026) :
     * [2] plateforme (4 bits hauts : 0x20 GB, 0x30 GBA) + drapeaux (4 bits bas), [3] en-tête valide,
     * [5] taille du jeu (2^n), [6] taille de la save (2^n), [7] type détaillé de save, [10] taille codée,
     * [13] 1re lettre du titre, [14..16] code jeu (GBA), [19] somme de contrôle de l'en-tête.
     */
    data class Signature(val platform: Int, val flags: Int, val gameSize: Int, val saveSize: Int, val saveType: Int) {
        /** Code « type de save » à mettre dans les commandes (table de la doc officielle). GBA : 1 EEPROM, 2 SRAM, 3 Flash. */
        val reqCode: Int get() = when (saveType) {
            in 0x10..0x1F -> 1
            in 0x20..0x2F -> 2
            in 0x30..0x3F -> 3
            0x40 -> 0x40
            0x41 -> 2
            0x42 -> 1
            0x43 -> 3
            else -> 0
        }
        /** Câblage réinscriptible signalé par le lecteur (flashcart / repro) : information, jamais un blocage. */
        val flashcart: Boolean get() = (flags and 0x0B) != 0
        /** Somme de contrôle « contrefaçon » reconnue par le lecteur : information, jamais un blocage. */
        val counterfeit: Boolean get() = (flags and 0x04) != 0
    }

    fun signatureOf(i: Info): Signature {
        val r = i.raw
        fun b(k: Int) = r[k].toInt() and 0xFF
        fun pow(e: Int): Long = if (e in 1..31) 1L shl e else 0L
        var game = pow(b(5))
        val enc = b(0x0A)
        if (enc != 0 && (enc shr 2) < 29) {
            val coded = (2L * (enc and 3) + 1) * (1L shl (enc shr 2))
            game = if (game > 0) minOf(game, coded) else coded
        }
        if (game > 0x4000000L) game = 0           // > 64 Mo : valeur incohérente, ignorée
        val save = when {
            b(7) == 0 -> 0L
            b(7) == 0x24 -> 98304L
            else -> pow(b(6))
        }
        return Signature(b(2) and 0xF0, b(2) and 0x0F, game.toInt(), if (save > 0x100000L) 0 else save.toInt(), b(7))
    }

    /** Infos de base d'une cartouche GBA (titre complet et code complet : lus ensuite dans l'en-tête de la ROM). */
    fun toGbaCartInfo(i: Info): CartInfo? {
        if (!i.present || !i.gba) return null
        val r = i.raw
        fun b(k: Int) = r[k].toInt() and 0xFF
        val s = signatureOf(i)
        val code = (14..16).map { b(it) }.filter { it in 0x20..0x7E }.joinToString("") { it.toChar().toString() }
        val title = if (b(13) in 0x20..0x7E) b(13).toChar().toString() else ""
        val gs = when (s.reqCode) {
            1 -> GbaSave.EEPROM
            2 -> if (s.saveSize > 0x8000) GbaSave.SRAM64 else GbaSave.SRAM
            3 -> if (s.saveSize > 0x10000) GbaSave.FLASH128 else GbaSave.FLASH64
            else -> GbaSave.NONE
        }
        return CartInfo(
            mode = CartMode.AGB, title = title, code = code,
            mapperName = "GBA", mbc = Mbc.NONE,
            romSize = s.gameSize, saveSize = if (gs == GbaSave.NONE) 0 else s.saveSize,
            hasBattery = false, headerOk = b(3) != 0, gbaSave = gs,
            romChecksum = (b(19) shl 8) or b(14)
        )
    }

    /** Code « type de save » GBA pour les commandes, d'après le type retenu. */
    fun reqCodeFor(t: GbaSave): Int = when (t) {
        GbaSave.EEPROM -> 1
        GbaSave.SRAM, GbaSave.SRAM64 -> 2
        GbaSave.FLASH64, GbaSave.FLASH128 -> 3
        GbaSave.NONE -> 0
    }

    private var conn: UsbDeviceConnection? = null
    private var epIn: UsbEndpoint? = null
    private var epOut: UsbEndpoint? = null

    val firmwareFamily: String
        get() = if (device.vendorId == VID) "firmware 9.0 ou plus récent" else "ancien firmware (< 9.0)"

    fun open() {
        val c = usb.openDevice(device) ?: throw GboException("Impossible d'ouvrir le GB Operator (permission USB ?).")
        for (i in 0 until device.interfaceCount) {
            val itf = device.getInterface(i)
            var inEp: UsbEndpoint? = null
            var outEp: UsbEndpoint? = null
            for (e in 0 until itf.endpointCount) {
                val ep = itf.getEndpoint(e)
                if (ep.type != UsbConstants.USB_ENDPOINT_XFER_BULK) continue
                if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep else outEp = ep
            }
            if (inEp != null && outEp != null) {
                if (!c.claimInterface(itf, true)) {
                    c.close()
                    throw GboException("Interface USB du GB Operator déjà utilisée.")
                }
                conn = c; epIn = inEp; epOut = outEp
                onLog?.invoke("GB Operator : interface ${itf.id}, IN 0x%02X, OUT 0x%02X.".format(inEp.address, outEp.address))
                return
            }
        }
        c.close()
        throw GboException("Aucun couple d'endpoints BULK IN/OUT trouvé sur le GB Operator.")
    }

    /** Paquet de 64 octets : [0] = type, [1..59] = paramètres, [60..63] = CRC32-MPEG2 (petit-boutiste). */
    private fun sendCommand(type: Int, params: ByteArray = ByteArray(0)) {
        val c = conn ?: throw GboException("GB Operator non ouvert.")
        val out = epOut ?: throw GboException("Endpoint OUT absent.")
        val p = ByteArray(PACKET)
        p[0] = type.toByte()
        System.arraycopy(params, 0, p, 1, minOf(params.size, PAYLOAD - 1))
        val crc = crc32Mpeg2(p, PAYLOAD)
        for (k in 0 until 4) p[PAYLOAD + k] = (crc ushr (8 * k)).toByte()
        val n = c.bulkTransfer(out, p, PACKET, 2000)
        if (n != PACKET) throw GboException("Envoi de la commande 0x%02X échoué (%d).".format(type, n))
    }

    /** Lit tout ce que le lecteur envoie jusqu'à un silence de [quietMs] (ou [maxBytes] atteint). */
    private fun readAll(firstTimeoutMs: Int, quietMs: Int, maxBytes: Int): ByteArray {
        val c = conn ?: return ByteArray(0)
        val inp = epIn ?: return ByteArray(0)
        val all = java.io.ByteArrayOutputStream()
        val buf = ByteArray(512)
        var first = true
        while (all.size() < maxBytes) {
            val n = c.bulkTransfer(inp, buf, buf.size, if (first) firstTimeoutMs else quietMs)
            if (n <= 0) { if (first) { first = false; continue } else break }
            first = false
            all.write(buf, 0, n)
        }
        return all.toByteArray()
    }

    private fun isMarker(b: ByteArray, i: Int) =
        i + 1 < b.size && (b[i].toInt() and 0xFF) == 0xC0 && (b[i + 1].toInt() and 0xFF) == 0xDE

    /**
     * Commande 0x04 (infos de la cartouche) : sans paramètre, lecture seule.
     * Ancien firmware : accusé de 64 octets à zéro, puis les infos. Firmware 10.x : bloc « C0 DE 00 04 FB »,
     * puis les infos, puis bloc « C0 DE 01 04 FB ». Dans les deux cas : on saute les blocs marqueurs et les
     * paquets entièrement nuls, le premier paquet restant contient les infos.
     */
    fun readCartInfo(): Info? {
        sendCommand(CMD_READ_SIGNATURE)
        val data = readAll(firstTimeoutMs = 1500, quietMs = 250, maxBytes = 4096)
        if (data.isEmpty()) return null
        var newFw = false
        var i = 0
        var resp: ByteArray? = null
        while (i < data.size) {
            if (isMarker(data, i)) { newFw = true; i += 512; continue }
            val end = minOf(i + PACKET, data.size)
            if ((i until end).all { data[it].toInt() == 0 }) { i = end; continue }
            resp = data.copyOfRange(i, minOf(i + PAYLOAD, data.size)).copyOf(PAYLOAD)
            break
        }
        if (resp == null) {
            return Info(false, false, "", newFw, ByteArray(PAYLOAD))
        }
        onLog?.invoke("  infos brutes : ${hex(resp, 0, 32)}")
        // Octet 0 = 0x09 : protocole du firmware 9.x (accusés de réception à renvoyer) ; 0x0A : firmware 10.x
        legacyProtocol = (resp[0].toInt() and 0xFF) == 0x09
        onLog?.invoke("  protocole : ${if (legacyProtocol) "firmware 9.x" else "firmware 10.x"}")
        val present = (resp[3].toInt() != 0 || resp[4].toInt() != 0)
        val type = resp[2].toInt() and 0xFF
        val label = (13..19).map { resp[it].toInt() and 0xFF }
            .takeWhile { it != 0 }
            .filter { it in 0x20..0x7E }
            .joinToString("") { it.toChar().toString() }
        return Info(present, (type and 0xF0) == 0x30, label, newFw, resp)
    }

    // ------------------------------------------------------------------ ÉTAPE 2 : lecture ROM / save (GB, GBC)

    @Volatile var cancelled = false

    /** true = firmware 9.x (protocole de gbopyrator : accusés de réception), false = firmware 10.x (flux continu). */
    var legacyProtocol = false
        private set

    /** Lit et jette exactement [n] octets d'accusé (le lecteur l'envoie en 60 + 4). */
    private fun burn(n: Int) {
        val c = conn ?: return
        val inp = epIn ?: return
        val t = ByteArray(maxOf(n, 64))
        c.bulkTransfer(inp, t, n, 2000)
    }

    private fun sendRawZeros() {
        val c = conn ?: throw GboException("GB Operator non ouvert.")
        val out = epOut ?: throw GboException("Endpoint OUT absent.")
        val z = ByteArray(PACKET)
        if (c.bulkTransfer(out, z, PACKET, 2000) != PACKET) throw GboException("Envoi de l'accusé échoué.")
    }

    /**
     * Firmware 9.x, reproduit exactement d'après gbopyrator (qui fonctionne sur PC avec ce firmware) :
     * commande -> accusé 60 + 4 octets à jeter ; pour la ROM : envoi de 64 zéros + accusé 60 + 4, puis lecture
     * paquet par paquet avec, tous les 320 paquets, 64 zéros envoyés + accusé 60 + 4 à jeter. Save : pas d'accusé.
     */
    private fun streamReadLegacy(cmd: Int, params: ByteArray, total: Int, withAck: Boolean): ByteArray {
        val c = conn ?: throw GboException("GB Operator non ouvert.")
        val inp = epIn ?: throw GboException("Endpoint IN absent.")
        cancelled = false
        flushIn()
        sendCommand(cmd, params)
        burn(60); burn(4)
        if (withAck) { sendRawZeros(); burn(60); burn(4) }
        val out = ByteArray(total)
        val pkt = ByteArray(PACKET)
        var got = 0
        var iter = 0
        var fails = 0
        while (got < total) {
            if (cancelled) throw GboException("Opération annulée.")
            val n = c.bulkTransfer(inp, pkt, PACKET, 3000)
            if (n <= 0) {
                if (++fails >= 3) throw GboException("Lecture interrompue : $got / $total octets reçus.")
                continue
            }
            fails = 0
            val k = minOf(n, total - got)
            System.arraycopy(pkt, 0, out, got, k)
            got += k
            iter++
            if (withAck && iter % 320 == 0 && got < total) { sendRawZeros(); burn(60); burn(4) }
            if (iter % 256 == 0) onProgress?.invoke(got.toLong(), total.toLong())
        }
        onProgress?.invoke(total.toLong(), total.toLong())
        return out
    }
    var onProgress: ((done: Long, total: Long) -> Unit)? = null

    /** Vide ce qui traîne dans le tampon USB (fin d'une réponse précédente) avant une nouvelle commande. */
    private fun flushIn() {
        val c = conn ?: return
        val inp = epIn ?: return
        val buf = ByteArray(16384)
        repeat(64) { if (c.bulkTransfer(inp, buf, buf.size, 30) <= 0) return }
    }

    /** Début du bloc d'en-tête « C0 DE 00 <cmd> <~cmd> » (5 octets seulement). */
    private fun isHeaderStart(b: ByteArray, off: Int, cmd: Int): Boolean {
        if (off + PACKET > b.size) return false
        return (b[off].toInt() and 0xFF) == 0xC0 && (b[off + 1].toInt() and 0xFF) == 0xDE &&
            b[off + 2].toInt() == 0 && (b[off + 3].toInt() and 0xFF) == cmd &&
            (b[off + 4].toInt() and 0xFF) == (cmd.inv() and 0xFF)
    }

    /** Paquet marqueur « C0 DE <seq> <cmd> <~cmd> » suivi de zéros (firmware 10.x). */
    private fun isMarkerPacket(b: ByteArray, off: Int, seq: Int, cmd: Int): Boolean {
        if (off + PACKET > b.size) return false
        if ((b[off].toInt() and 0xFF) != 0xC0 || (b[off + 1].toInt() and 0xFF) != 0xDE) return false
        if ((b[off + 2].toInt() and 0xFF) != seq || (b[off + 3].toInt() and 0xFF) != cmd) return false
        if ((b[off + 4].toInt() and 0xFF) != (cmd.inv() and 0xFF)) return false
        return (off + 5 until off + PACKET).all { b[it].toInt() == 0 }
    }

    /**
     * Firmware 10.x (captures Epilogue Playback) : commande -> bloc d'en-tête 512 o « C0 DE 00 cmd ~cmd »
     * -> flux continu des données (aucun accusé à renvoyer) -> bloc de fin 512 o « C0 DE 01 cmd ~cmd ».
     * L'en-tête est sauté s'il est présent ; la fin est détectée par sa signature COMPLÈTE (64 octets),
     * pour qu'une suite d'octets ressemblante dans les données ne puisse pas couper la lecture.
     */
    private fun streamRead(cmd: Int, params: ByteArray, total: Int, minAccept: Int = total): ByteArray {
        val c = conn ?: throw GboException("GB Operator non ouvert.")
        val inp = epIn ?: throw GboException("Endpoint IN absent.")
        cancelled = false
        flushIn()
        sendCommand(cmd, params)
        // Tampon unique (pas de recopie à chaque bloc) : données + en-tête + fin + une lecture d'avance
        val b = ByteArray(total + 512 + 512 + 16384)
        val chunk = ByteArray(16384)
        var len = 0
        var dataStart = -1           // position des données dans le flux brut
        var footerAt = -1
        var scanFrom = 0             // prochaine position (alignée) où chercher le bloc de fin
        var idle = 0
        while (len < b.size - 16384) {
            if (cancelled) throw GboException("Opération annulée.")
            // (la variante avec décalage n'existe qu'à partir d'Android 9 : on passe par un tampon de lecture)
            // Réponse courte en cours (début reçu, pas d'en-tête) : on n'attend pas 9 s pour rien
            val shortPending = dataStart < 0 && len in 1 until 2048 + PACKET
            val n = c.bulkTransfer(inp, chunk, chunk.size, if (shortPending) 700 else 3000)
            if (n <= 0) {
                if (shortPending) break
                if (++idle >= 3) break   // ~9 s sans rien recevoir
                continue
            }
            idle = 0
            System.arraycopy(chunk, 0, b, len, n)
            len += n
            if (dataStart < 0 && len >= PACKET && isHeaderStart(b, 0, cmd)) {
                dataStart = 512; scanFrom = dataStart
            }
            if (dataStart < 0 && len < 2048 + PACKET) {
                // Pas encore assez de données pour chercher l'en-tête plus loin : si le bloc de fin est déjà là
                // (réponse courte), inutile d'attendre davantage.
                var f = 0
                var shortEnd = false
                while (f + PACKET <= len) {
                    // bloc de fin de CETTE commande, ou de n'importe quelle autre (réponse en double d'une
                    // commande précédente) : C0 DE 01
                    if (isMarkerPacket(b, f, 0x01, cmd) ||
                        ((b[f].toInt() and 0xFF) == 0xC0 && (b[f + 1].toInt() and 0xFF) == 0xDE && b[f + 2].toInt() == 1)
                    ) { shortEnd = true; break }
                    f += PACKET
                }
                if (shortEnd) break
                continue
            }
            if (dataStart < 0) {
                // [GB Flash Player] Le bloc d'en-tête est cherché dans les 2 premiers Ko (des restes d'une réponse
                // précédente peuvent le précéder) ; seuls ses 5 premiers octets sont exigés (le reste du bloc
                // peut contenir des infos selon la taille demandée).
                var h = 0
                while (h <= 2048 && !isHeaderStart(b, h, cmd)) h += PACKET
                if (h <= 2048) {
                    if (h > 0) onLog?.invoke("  ($h octets parasites avant le bloc d'en-tête : ignorés)")
                    dataStart = h + 512
                } else {
                    dataStart = 0
                    onLog?.invoke("  (pas de bloc d'en-tête reçu : données lues directement — début : ${hex(b, 0, 16)})")
                }
                scanFrom = dataStart
            }
            if (dataStart >= 0) {
                val got = len - dataStart
                onProgress?.invoke(minOf(got, total).toLong(), total.toLong())
                // Bloc de fin (y compris anticipé si la taille demandée était trop grande), aligné sur 64 octets
                while (scanFrom + PACKET <= len) {
                    if (isMarkerPacket(b, scanFrom, 0x01, cmd)) { footerAt = scanFrom; break }
                    scanFrom += PACKET
                }
                if (footerAt >= 0) break
                if (got >= total + 512) break   // données complètes + place du bloc de fin
            }
        }
        if (dataStart < 0 && len >= PACKET) {
            // Flux court (moins de 2 Ko) : même recherche, sur ce qui a été reçu
            var h = 0
            while (h + PACKET <= len && !isHeaderStart(b, h, cmd)) h += PACKET
            dataStart = if (h + PACKET <= len) h + 512 else 0
            onLog?.invoke("  (réponse courte : $len octets, en-tête ${if (dataStart > 0) "à $h" else "absent"} — début : ${hex(b, 0, 16)})")
            var f = dataStart
            while (f + PACKET <= len) { if (isMarkerPacket(b, f, 0x01, cmd)) { footerAt = f; break }; f += PACKET }
        }
        if (dataStart < 0) throw GboException("Aucune donnée reçue du GB Operator.")
        val end = if (footerAt >= 0) footerAt else len
        val data = b.copyOfRange(dataStart, maxOf(dataStart, minOf(end, dataStart + total)))
        if (data.size < minAccept) {
            throw GboException("Lecture incomplète : ${data.size} / $total octets reçus.")
        }
        if (data.size < total) {
            onLog?.invoke("  (${data.size} / $total octets reçus : suffisant pour cette lecture)")
            return data.copyOf(total)
        }
        if (footerAt < 0) onLog?.invoke("  (bloc de fin non reçu, données complètes quand même)")
        return data
    }

    /** ROM d'une cartouche GB/GBC : commande 00 02 + taille (4 octets, petit-boutiste). */
    fun dumpRom(size: Int): ByteArray {
        val p = ByteArray(5)
        p[0] = 0x02
        for (k in 0 until 4) p[1 + k] = (size ushr (8 * k)).toByte()
        onLog?.invoke("Lecture de la ROM via le GB Operator : ${size / 1024} Ko…")
        if (legacyProtocol) return streamReadLegacy(0x00, romParamsLegacy(size), size, withAck = true)
        return streamRead(0x00, p, size)
    }

    /**
     * Début de la ROM (banque 0, 32 Ko) pour lire le VRAI en-tête : titre complet, drapeau GBC, empreinte.
     * Même commande que la copie complète, avec une taille réduite.
     */
    fun readRomStart(): ByteArray {
        val size = 0x8000
        val p = ByteArray(5)
        p[0] = 0x02
        for (k in 0 until 4) p[1 + k] = (size ushr (8 * k)).toByte()
        if (legacyProtocol) return streamReadLegacy(0x00, romParamsLegacy(size), size, withAck = true)
        // L'en-tête Game Boy (titre, sommes) tient dans les 0x150 premiers octets : une réponse plus courte suffit.
        // [GB Flash Player] Le firmware 10.x renvoie parfois une 2e fois les infos de cartouche au lieu du début de
        // la ROM (1024 octets commençant par 0A 00 20…) : on le détecte (en-tête Game Boy incohérent), on vide la
        // liaison et on redemande (3 essais). Sans en-tête valide au bout du compte (homebrew…), on garde la lecture.
        var last: ByteArray? = null
        for (attempt in 1..3) {
            val data = try {
                streamRead(0x00, p, size, minAccept = 0x150)
            } catch (e: GboException) {
                if (attempt == 3) throw e
                null
            }
            if (data != null) {
                if (looksLikeGbHeader(data)) return data
                last = data
            }
            if (attempt < 3) {
                onLog?.invoke("  (réponse du GB Operator qui n'est pas le début de la ROM : nouvelle demande $attempt/2)")
                try { Thread.sleep(300) } catch (_: InterruptedException) {}
                flushIn()
            }
        }
        return last ?: throw GboException("Lecture du début de la ROM impossible.")
    }

    /** Logo Nintendo (début) ou somme d'en-tête correcte : vrai début de ROM Game Boy. */
    private fun looksLikeGbHeader(d: ByteArray): Boolean {
        if (d.size < 0x150) return false
        val logo = (d[0x104].toInt() and 0xFF) == 0xCE && (d[0x105].toInt() and 0xFF) == 0xED &&
            (d[0x106].toInt() and 0xFF) == 0x66 && (d[0x107].toInt() and 0xFF) == 0x66
        var x = 0
        for (i in 0x134..0x14C) x = (x - (d[i].toInt() and 0xFF) - 1) and 0xFF
        return logo || x == (d[0x14D].toInt() and 0xFF)
    }

    /** Firmware 9.x : 00 00 + taille (petit-boutiste), d'après gbopyrator. */
    private fun romParamsLegacy(size: Int): ByteArray {
        val p = ByteArray(5)
        p[0] = 0x00
        for (k in 0 until 4) p[1 + k] = (size ushr (8 * k)).toByte()
        return p
    }

    /** Sauvegarde d'une cartouche GB/GBC : commande 02 00 00 00 20 00 + taille (3 octets, petit-boutiste). */
    fun readSaveDmg(size: Int): ByteArray {
        val p = ByteArray(8)
        p[0] = 0x00; p[3] = 0x20; p[4] = 0x00
        for (k in 0 until 3) p[5 + k] = (size ushr (8 * k)).toByte()
        onLog?.invoke("Lecture de la sauvegarde via le GB Operator : ${size / 1024} Ko…")
        if (legacyProtocol) {
            // Firmware 9.x : 02 00 00 00 00 + taille (petit-boutiste), d'après gbopyrator
            val q = ByteArray(7)
            for (k in 0 until 3) q[4 + k] = (size ushr (8 * k)).toByte()
            return streamReadLegacy(0x02, q, size, withAck = false)
        }
        return streamRead(0x02, p, size)
    }

    /**
     * [GB Flash Player] Paramètres communs aux commandes 00 / 02 / 03 — relevés sur les captures USB de Playback
     * (GB 08/12/2026 et GBA 10/12/2026, Mister Chocos) ET décrits dans la doc officielle d'Epilogue :
     *   octet 1 = code du type de save (GB : 0 ; GBA : 1 EEPROM, 2 SRAM, 3 Flash),
     *   octets 2-5 = taille du JEU (ROM), octets 6-9 = taille de la save (petit-boutiste).
     * (Jusqu'à la 0.9.2, l'octet 4 était rempli avec la taille de la save en Ko : juste par hasard pour
     * Super Mario Land 3 et Pokémon Argent, faux pour les autres jeux.)
     */
    private fun cmdParams(reqCode: Int, gameSize: Int, saveSize: Int): ByteArray {
        val p = ByteArray(9)
        p[0] = reqCode.toByte()
        for (k in 0 until 4) {
            p[1 + k] = (gameSize ushr (8 * k)).toByte()
            p[5 + k] = (saveSize ushr (8 * k)).toByte()
        }
        return p
    }

    private fun sizeLabel(n: Int) = if (n >= 1024) "${n / 1024} Ko" else "$n o"

    /**
     * [GB Flash Player] ÉCRITURE de la sauvegarde d'une cartouche GB/GBC. [romSize] = taille du jeu.
     *
     * Firmware 10.x — relevé sur les captures USB du logiciel officiel (Epilogue Playback, « Upload Save ») :
     *   1. commande 03 + paramètres (voir [cmdParams]) ;
     *   2. le lecteur répond par le bloc d'en-tête « C0 DE 00 03 FC » ;
     *   3. la save est envoyée BRUTE, en paquets de 64 octets (sans CRC) ;
     *   4. le lecteur confirme par le bloc de fin « C0 DE 01 03 FC ».
     * Firmware 9.x — d'après gbopyrator : 03 00 00 00 00 + taille, un accusé, puis chaque paquet de 64 octets
     * suivi d'un accusé de 64 octets.
     */
    fun writeSaveDmg(data: ByteArray, romSize: Int) {
        val size = data.size
        if (size <= 0) throw GboException("Sauvegarde vide.")
        if (size % 1024 != 0) throw GboException(
            "Écriture d'une save de $size octets (MBC2…) pas encore prise en charge avec le GB Operator."
        )
        onLog?.invoke("Écriture de la sauvegarde via le GB Operator : ${size / 1024} Ko…")
        if (legacyProtocol) { writeSaveLegacy(data); return }
        writeSaveStream(cmdParams(0, romSize, size), data)
    }

    /**
     * [GB Flash Player] ÉCRITURE de la sauvegarde d'une cartouche GBA (firmware 10.x seulement).
     * Même séquence que pour le GB, relevée sur la capture de Mister Chocos (10/12/2026) pour les 3 types :
     * EEPROM 512 o / 8 Ko (code 1), SRAM 32 Ko (code 2), Flash 64 Ko (code 3) — à chaque fois la save
     * relue par Playback était identique à celle envoyée.
     */
    fun writeSaveGba(data: ByteArray, reqCode: Int, romSize: Int) {
        if (legacyProtocol) throw GboException(GBA_OLD_FW)
        if (reqCode !in 1..3) throw GboException("Type de save GBA non géré par l'appli avec le GB Operator : écriture annulée.")
        if (romSize <= 0) throw GboException("Taille du jeu inconnue : fais d'abord « Backup de la ROM ».")
        val size = data.size
        if (size <= 0 || size % 512 != 0) throw GboException("Taille de save GBA inattendue ($size octets) : écriture annulée.")
        onLog?.invoke("Écriture de la sauvegarde GBA via le GB Operator : ${sizeLabel(size)}…")
        writeSaveStream(cmdParams(reqCode, romSize, size), data)
    }

    private fun writeSaveLegacy(data: ByteArray) {
        val c = conn ?: throw GboException("GB Operator non ouvert.")
        val out = epOut ?: throw GboException("Endpoint OUT absent.")
        val size = data.size
        flushIn()
        val chunk = ByteArray(PACKET)
        val q = ByteArray(7)
        for (k in 0 until 3) q[4 + k] = (size ushr (8 * k)).toByte()
        sendCommand(0x03, q)
        burn(PACKET)
        var off = 0
        while (off < size) {
            java.util.Arrays.fill(chunk, 0)
            val n = minOf(PACKET, size - off)
            System.arraycopy(data, off, chunk, 0, n)
            if (c.bulkTransfer(out, chunk, PACKET, 3000) != PACKET) throw GboException("Envoi interrompu à $off / $size octets.")
            burn(PACKET)
            off += n
            onProgress?.invoke(off.toLong(), size.toLong())
        }
    }

    /** Firmware 10.x : commande, bloc d'en-tête, save brute en paquets de 64 octets, bloc de fin. Jamais renvoyée. */
    private fun writeSaveStream(params: ByteArray, data: ByteArray) {
        val c = conn ?: throw GboException("GB Operator non ouvert.")
        val out = epOut ?: throw GboException("Endpoint OUT absent.")
        val size = data.size
        flushIn()
        val chunk = ByteArray(PACKET)
        sendCommand(0x03, params)
        if (!waitMarker(0x00, 0x03, 3000)) throw GboException("Le GB Operator n'a pas accepté l'écriture (pas de bloc d'en-tête). Rien n'a été écrit.")
        var off = 0
        while (off < size) {
            val n = minOf(PACKET, size - off)
            java.util.Arrays.fill(chunk, 0xFF.toByte())   // remplissage 0xFF (doc Epilogue) ; inutile si taille multiple de 64
            System.arraycopy(data, off, chunk, 0, n)
            if (c.bulkTransfer(out, chunk, PACKET, 3000) != PACKET) throw GboException("Envoi interrompu à $off / $size octets.")
            off += n
            if (off % 1024 == 0 || off == size) onProgress?.invoke(off.toLong(), size.toLong())
        }
        // Doc Epilogue : une écriture peut durer jusqu'à 120 s (effacement des saves Flash). On n'en renvoie JAMAIS une.
        if (!waitMarker(0x01, 0x03, 120_000)) throw GboException("Pas de confirmation de fin d'écriture du GB Operator.")
        onLog?.invoke("  écriture confirmée par le GB Operator.")
    }

    /** Attend le bloc marqueur « C0 DE <seq> <cmd> <~cmd> » (512 octets) pendant au plus [timeoutMs]. */
    private fun waitMarker(seq: Int, cmd: Int, timeoutMs: Int): Boolean {
        val c = conn ?: return false
        val inp = epIn ?: return false
        val buf = ByteArray(512)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val n = c.bulkTransfer(inp, buf, buf.size, 500)
            if (n <= 0) continue
            var off = 0
            while (off + PACKET <= n) {
                if ((buf[off].toInt() and 0xFF) == 0xC0 && (buf[off + 1].toInt() and 0xFF) == 0xDE &&
                    (buf[off + 2].toInt() and 0xFF) == seq && (buf[off + 3].toInt() and 0xFF) == cmd) return true
                off += PACKET
            }
        }
        return false
    }

    // ------------------------------------------------------------------ GBA (firmware 10.x) — 0.9.3

    /** Début de la ROM GBA (32 Ko) pour lire le vrai en-tête : titre, code jeu complet, empreinte de la base. */
    fun readRomStartGba(): ByteArray {
        if (legacyProtocol) throw GboException(GBA_OLD_FW)
        val size = 0x8000
        var last: ByteArray? = null
        for (attempt in 1..3) {
            val data = try {
                streamRead(0x00, cmdParams(0, size, 0), size, minAccept = 0xC0)
            } catch (e: GboException) {
                if (attempt == 3) throw e
                null
            }
            if (data != null) {
                if (looksLikeGbaHeader(data)) return data
                last = data
            }
            if (attempt < 3) {
                onLog?.invoke("  (réponse du GB Operator qui n'est pas le début de la ROM GBA : nouvelle demande $attempt/2)")
                try { Thread.sleep(300) } catch (_: InterruptedException) {}
                flushIn()
            }
        }
        return last ?: throw GboException("Lecture du début de la ROM impossible.")
    }

    /** Octet fixe 0x96 ou somme de contrôle de l'en-tête correcte : vrai début de ROM GBA. */
    private fun looksLikeGbaHeader(d: ByteArray): Boolean {
        if (d.size < 0xC0) return false
        var sum = 0
        for (a in 0xA0..0xBC) sum -= (d[a].toInt() and 0xFF)
        sum = (sum - 0x19) and 0xFF
        return (d[0xB2].toInt() and 0xFF) == 0x96 || sum == (d[0xBD].toInt() and 0xFF)
    }

    /** ROM GBA complète — paramètres exactement comme Playback : 00 00 <taille jeu> <taille save>. */
    fun dumpRomGba(size: Int, saveSize: Int): ByteArray {
        if (legacyProtocol) throw GboException(GBA_OLD_FW)
        onLog?.invoke("Lecture de la ROM GBA via le GB Operator : ${size / 1024} Ko…")
        return streamRead(0x00, cmdParams(0, size, saveSize), size)
    }

    /** Save GBA — paramètres exactement comme Playback : 02 <code type> <taille jeu> <taille save>. */
    fun readSaveGba(reqCode: Int, romSize: Int, saveSize: Int): ByteArray {
        if (legacyProtocol) throw GboException(GBA_OLD_FW)
        if (reqCode !in 1..3) throw GboException("Type de save GBA non géré par l'appli avec le GB Operator.")
        if (romSize <= 0) throw GboException("Taille du jeu inconnue : fais d'abord « Backup de la ROM ».")
        onLog?.invoke("Lecture de la sauvegarde GBA via le GB Operator : ${sizeLabel(saveSize)}…")
        return streamRead(0x02, cmdParams(reqCode, romSize, saveSize), saveSize)
    }

    // ------------------------------------------------------------------ SDK officiel Epilogue (détection seule)

    /** Réponse à SDK_GET_INFO (0xA1), doc officielle : « OPSD », version, firmwares, capacités, n° de série. */
    data class SdkInfo(val protocol: Int, val appFw: String, val sysFw: String, val caps: Long, val serial: String) {
        /** Le firmware connaît la commande [op] (0xA0..0xBF). La cartouche peut quand même répondre « non pris en charge ». */
        fun has(op: Int): Boolean = op in 0xA0..0xBF && ((caps ushr (op - 0xA0)) and 1L) == 1L
    }

    var sdk: SdkInfo? = null
        private set

    /**
     * [GB Flash Player] Détecte le SDK officiel d'Epilogue : commande de LECTURE SEULE 0xA1 (GET_INFO).
     * Doc officielle : un firmware sans SDK répond simplement « commande inconnue » (statut 0, requête 0).
     * Envoyée uniquement au firmware récent (16D0:123D, protocole 10.x). Rien n'est écrit.
     */
    fun probeSdk(): SdkInfo? {
        sdk = null
        if (legacyProtocol || device.vendorId != VID) return null
        flushIn()
        val p = ByteArray(PAYLOAD - 1)
        p[PAYLOAD - 2] = 1          // identifiant de requête : octet 0x3B du paquet
        sendCommand(0xA1, p)
        val data = readAll(firstTimeoutMs = 1500, quietMs = 300, maxBytes = 8192)
        flushIn()
        var o = -1
        for (i in 0..data.size - 0x22) {
            if (data[i] == 'O'.code.toByte() && data[i + 1] == 'P'.code.toByte() &&
                data[i + 2] == 'S'.code.toByte() && data[i + 3] == 'D'.code.toByte()) { o = i; break }
        }
        if (o < 0) return null
        fun u(k: Int) = data[o + k].toInt() and 0xFF
        val caps = (0 until 4).fold(0L) { acc, k -> acc or (u(0x0E + k).toLong() shl (8 * k)) }
        val serial = (0 until 16).map { u(0x12 + it) }.takeWhile { it != 0 }
            .filter { it in 0x20..0x7E }.joinToString("") { it.toChar().toString() }
        val s = SdkInfo(u(4) or (u(5) shl 8), "${u(8)}.${u(9)}.${u(10)}", "${u(11)}.${u(12)}.${u(13)}", caps, serial)
        sdk = s
        return s
    }

    fun close() {
        try { conn?.close() } catch (_: Exception) {}
        conn = null; epIn = null; epOut = null
    }
}
