package fr.alanpradet.gbflashplayer.hw

/**
 * [GB Flash Player] Test de la mémoire de sauvegarde (SRAM / FRAM) d'une cartouche.
 *
 * Écrit plusieurs motifs sur toute la mémoire, relit et compare :
 *  - 00 et FF : bits bloqués à 0 ou à 1 ;
 *  - 55 et AA : bits voisins collés (pistes, soudures) ;
 *  - motif dépendant de l'adresse : mémoire plus petite qu'annoncé (une moitié « en miroir » de l'autre)
 *    ou ligne d'adresse coupée.
 * La sauvegarde d'origine est lue AVANT (et gardée dans un fichier par l'appelant), puis réécrite et vérifiée
 * à la fin.
 *
 * [nibbleOnly] : MBC2 — seuls les 4 bits bas de chaque octet existent (les 4 hauts se relisent au hasard).
 */
class SaveMemoryTest(
    private val size: Int,
    private val nibbleOnly: Boolean,
    private val read: () -> ByteArray,
    private val write: (ByteArray) -> Unit,
    private val log: (String) -> Unit,
    private val step: (done: Int, total: Int) -> Unit,
) {
    class Result(
        val ok: Boolean,
        val restoreOk: Boolean,
        val errorBytes: Int,
        val summary: String,
    )

    private val mask = if (nibbleOnly) 0x0F else 0xFF

    private fun pattern(name: String): ByteArray = ByteArray(size) { i ->
        when (name) {
            "00" -> 0x00
            "FF" -> 0xFF
            "55" -> 0x55
            "AA" -> 0xAA
            else -> (i xor (i ushr 8) xor (i ushr 16) xor 0x5A) and 0xFF   // dépend de l'adresse
        }.toByte()
    }

    fun run(original: ByteArray): Result {
        val names = listOf("00", "FF", "55", "AA", "ADR")
        val totalSteps = names.size + 1
        var errorBytesMax = 0
        val stuckLow = IntArray(8)    // attendu 1, lu 0
        val stuckHigh = IntArray(8)   // attendu 0, lu 1
        var mirrorNote: String? = null
        var readFailures = 0

        for ((k, name) in names.withIndex()) {
            step(k, totalSteps)
            val exp = pattern(name)
            write(exp)
            val got = read()
            if (got.size < size) {
                readFailures++
                log("  Motif ${label(name)} : relecture incomplète (${got.size} / $size octets).")
                continue
            }
            var errs = 0
            var first = -1
            for (i in 0 until size) {
                val e = exp[i].toInt() and mask
                val g = got[i].toInt() and mask
                if (e != g) {
                    errs++
                    if (first < 0) first = i
                    val diff = e xor g
                    if (name != "ADR") for (b in 0 until 8) if ((diff shr b) and 1 == 1) {
                        if ((e shr b) and 1 == 1) stuckLow[b]++ else stuckHigh[b]++
                    }
                }
            }
            errorBytesMax = maxOf(errorBytesMax, errs)
            if (errs == 0) log("  Motif ${label(name)} : OK")
            else log("  Motif ${label(name)} : $errs octet(s) en erreur (premier à 0x%04X).".format(first))
            if (name == "ADR" && errs > 0) mirrorNote = detectMirror(exp, got)
        }

        // Remise en place de la sauvegarde d'origine
        step(names.size, totalSteps)
        write(original)
        val back = read()
        var restoreOk = back.size >= size
        if (restoreOk) for (i in 0 until size) {
            if ((back[i].toInt() and mask) != (original[i].toInt() and mask)) { restoreOk = false; break }
        }
        step(totalSteps, totalSteps)

        val ok = errorBytesMax == 0 && readFailures == 0
        val summary = buildString {
            if (ok) {
                append("Mémoire de sauvegarde OK : les ${names.size} motifs ont été écrits et relus sans erreur")
                append(" (${ko(size)}")
                append(if (nibbleOnly) ", MBC2 : 4 bits par octet)." else ").")
            } else {
                append("Mémoire de sauvegarde défaillante : jusqu'à $errorBytesMax octet(s) en erreur sur $size.")
                if (readFailures > 0) append("\n• $readFailures relecture(s) incomplète(s) : contact ou lecteur à vérifier.")
                if (mirrorNote != null) append("\n• $mirrorNote")
                val low = (0 until 8).filter { stuckLow[it] > 0 && stuckHigh[it] == 0 }
                val high = (0 until 8).filter { stuckHigh[it] > 0 && stuckLow[it] == 0 }
                val both = (0 until 8).filter { stuckHigh[it] > 0 && stuckLow[it] > 0 }
                if (low.isNotEmpty()) append("\n• Bit(s) ${low.joinToString()} : restent à 0 (bit bloqué ou piste coupée).")
                if (high.isNotEmpty()) append("\n• Bit(s) ${high.joinToString()} : restent à 1 (bit bloqué ou piste coupée).")
                if (both.isNotEmpty()) append("\n• Bit(s) ${both.joinToString()} : erreurs dans les deux sens (puce usée, soudure ou contact fragile).")
            }
            append(
                if (restoreOk) "\nSauvegarde d'origine remise en place et vérifiée ✓"
                else "\n⚠ La sauvegarde d'origine n'a pas pu être remise en place à l'identique : elle est conservée dans le fichier indiqué dans le journal."
            )
        }
        return Result(ok, restoreOk, errorBytesMax, summary)
    }

    /**
     * Motif « adresse » : si la puce ne fait réellement que [part] octets, chaque adresse physique garde la
     * DERNIÈRE valeur écrite à ses adresses « miroirs », c'est-à-dire celle de la partie la plus haute.
     */
    private fun detectMirror(exp: ByteArray, got: ByteArray): String? {
        var part = size / 2
        var found = -1
        while (part >= 256) {
            var same = true
            for (i in 0 until size) {
                if ((got[i].toInt() and mask) != (exp[(i % part) + size - part].toInt() and mask)) { same = false; break }
            }
            if (same) found = part   // on garde la plus petite taille cohérente
            part /= 2
        }
        if (found < 0) return null
        return "La mémoire semble ne faire que ${ko(found)} au lieu de ${ko(size)} (les zones se répètent) : " +
            "puce plus petite qu'annoncé ou ligne d'adresse coupée."
    }

    private fun ko(n: Int): String = if (n % 1024 == 0) "${n / 1024} Ko" else "%.1f Ko".format(n / 1024.0)

    private fun label(name: String) = if (name == "ADR") "« adresse »" else "« $name »"
}
