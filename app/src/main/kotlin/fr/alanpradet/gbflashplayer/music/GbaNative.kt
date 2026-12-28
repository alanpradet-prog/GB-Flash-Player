package fr.alanpradet.gbflashplayer.music

/**
 * [GB Flash Player] Musique des jeux GBA : moteur MP2K (« Sappy », celui de la plupart des jeux GBA du commerce),
 * lu et synthétisé par agbplay (© ipatix, LGPL v3) dans libgbfpgba.so. Numéro de morceau = (table << 16) | n°.
 */
object GbaNative {
    init { System.loadLibrary("gbfpgba") }

    /**
     * Liste des musiques (bruitages écartés : seuls les morceaux du lecteur de musique). out = 3 entiers par
     * morceau (numéro, jingle 0/1, secondes). Retourne le nombre (0 = pas de moteur MP2K, -1 = annulé ou erreur).
     */
    @JvmStatic external fun listMusic(rom: ByteArray, seconds: Int, out: IntArray, progress: GbsNative.Progress?): Int

    /**
     * Durée d'un tour du morceau [value] (intro + boucle) en millisecondes, calculée sans jouer : 0 = le morceau
     * s'arrête seul (pas de boucle), -1 = inconnue (pas de retour de boucle en [maxSeconds] s, erreur).
     */
    @JvmStatic external fun passMs(rom: ByteArray, value: Int, maxSeconds: Int): Long

    /** Ouvre la lecture du morceau [value] (0 = échec). */
    @JvmStatic external fun open(rom: ByteArray, value: Int, rate: Int): Long

    /** Remplit [out] (stéréo entrelacé) avec [frames] images ; retourne le nombre écrit (0 = erreur). */
    @JvmStatic external fun render(handle: Long, out: ShortArray, frames: Int): Int

    @JvmStatic external fun close(handle: Long)
}
