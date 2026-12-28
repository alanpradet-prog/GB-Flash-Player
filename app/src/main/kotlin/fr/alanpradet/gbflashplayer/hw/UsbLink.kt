package fr.alanpradet.gbflashplayer.hw

import android.os.SystemClock
import com.hoho.android.usbserial.driver.UsbSerialPort

/**
 * Lecture/écriture série. Tout se fait sur le thread appelant :
 * un second thread dans bulkTransfer IN annule ou rate la rafale du CH340
 * (en-tête OK, dump = 0 octet).
 * Le tampon de lecture USB fait 64 o (taille de paquet du CH340).
 *
 * Correctif latency timer CH340 :
 *  dès que des octets arrivent, on prolonge l'attente (le dernier paquet
 *  incomplet n'est flushé qu'après le timer interne du chip).
 */
class UsbLink(private val port: UsbSerialPort) {
    private var buf = ByteArray(1 shl 16)
    private var head = 0
    private var tail = 0
    private val tmp = ByteArray(64)

    private fun available() = tail - head
    fun pending() = available()

    private fun pump(timeoutMs: Int): Int {
        val n = try {
            port.read(tmp, timeoutMs.coerceAtLeast(1))
        } catch (_: Exception) {
            0
        }
        if (n > 0) {
            if (head == tail) { head = 0; tail = 0 }
            if (tail + n > buf.size) {
                val live = tail - head
                if (live + n > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, live + n))
                System.arraycopy(buf, head, buf, 0, live)
                head = 0; tail = live
            }
            System.arraycopy(tmp, 0, buf, tail, n)
            tail += n
        }
        return n
    }

    fun write(data: ByteArray) { port.write(data, 3000) }

    fun write(vararg bytes: Int) = write(ByteArray(bytes.size) { bytes[it].toByte() })

    /**
     * Lit exactement [n] octets ou renvoie null si le délai est dépassé.
     * Si des octets sont déjà arrivés, on attend encore : le CH340 ne vide
     * son paquet incomplet (fin de bloc) qu'après son latency timer.
     */
    fun readExact(n: Int, timeoutMs: Int = 1500): ByteArray? {
        if (n <= 0) return ByteArray(0)
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var extra = 0L
        var lastProgress = SystemClock.elapsedRealtime()
        var lastAvail = available()

        while (available() < n) {
            val now = SystemClock.elapsedRealtime()
            val left = (deadline + extra - now).toInt()
            if (left <= 0) {
                // Dernière chance : si on a déjà une partie, attendre encore le latency timer
                if (available() > 0 && now - lastProgress < 500) {
                    extra += 300
                    continue
                }
                return null
            }
            val got = pump(minOf(left, 40))
            val avail = available()
            if (got > 0 || avail > lastAvail) {
                // Progrès → prolonger pour laisser arriver la fin du paquet CH340
                extra = maxOf(extra, 400L)
                lastProgress = now
                lastAvail = avail
            }
        }
        val out = buf.copyOfRange(head, head + n)
        head += n
        return out
    }

    /**
     * [GB Flash Player] Lit tout ce qui arrive pendant au plus [timeoutMs] : s'arrête 80 ms après le dernier octet
     * reçu. Pour les réponses de longueur inconnue (message d'accueil du Joey Jr…).
     */
    fun readAvailable(timeoutMs: Int = 500): ByteArray {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var lastData = 0L
        while (true) {
            val now = SystemClock.elapsedRealtime()
            if (now >= deadline) break
            if (lastData > 0 && now - lastData > 80) break
            if (pump(20) > 0) lastData = SystemClock.elapsedRealtime()
        }
        val out = buf.copyOfRange(head, tail)
        head = tail
        return out
    }

    fun drain() {
        head = 0; tail = 0
        try { while (port.read(tmp, 15) > 0) { /* jeter */ } } catch (_: Exception) {}
    }

    fun setBaud(baud: Int) {
        port.setParameters(baud, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
    }

    /** Reset buffer de commande (ChisFlash / beggar_socket). */
    fun setDtr(value: Boolean) {
        try { port.setDTR(value) } catch (_: Exception) {}
    }

    fun setRts(value: Boolean) {
        try { port.setRTS(value) } catch (_: Exception) {}
    }

    fun close() { try { port.close() } catch (_: Exception) {} }
}