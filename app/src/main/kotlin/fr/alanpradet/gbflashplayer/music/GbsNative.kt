package fr.alanpradet.gbflashplayer.music

/**
 * [GB Flash Player] Pont vers le moteur de musique en C (app/src/main/cpp/musique : gbsplay modifié +
 * recherche automatique des morceaux). Toutes les fonctions sont bloquantes : à appeler hors du fil principal.
 */
object GbsNative {
    init { System.loadLibrary("gbfpmusique") }

    /** Avancement d'une recherche : retourner true pour l'annuler. */
    fun interface Progress { fun onProgress(step: Int, total: Int): Boolean }

    /**
     * Cherche l'appel qui lance la musique du jeu. engineOut (9 entiers) : appel, n°, registre, valeur titre,
     * image, routine de mise à jour, interruption, banque de sons, image où l'on arrête d'appuyer sur START. Retourne 1 = trouvé, 0 = non trouvé, -1 = annulé.
     */
    @JvmStatic external fun discover(rom: ByteArray, engineOut: IntArray, progress: Progress?): Int

    /** Liste les morceaux : out = 3 entiers par morceau (numéro, jingle 0/1, secondes). Retourne leur nombre (-1 = annulé). */
    @JvmStatic external fun listTracks(rom: ByteArray, engine: IntArray, classifySeconds: Int, out: IntArray, progress: Progress?): Int

    /**
     * Moteur Game Freak 1re génération (Pokémon Rouge / Bleu / Jaune) : lit la table des musiques dans [banks]
     * (numéros réels). Complète [engine] (9 entiers : banque de sons, pas de « moteur seul ») et remplit [values]
     * ((banque << 8) | numéro). Retourne le nombre de musiques (0 = ce n'est pas ce moteur).
     */
    @JvmStatic external fun gameFreak1Songs(rom: ByteArray, engine: IntArray, banks: IntArray, values: IntArray): Int

    /** Liste des morceaux à partir de numéros connus. out = 3 entiers par morceau. Retourne leur nombre (-1 = annulé). */
    @JvmStatic external fun listValues(rom: ByteArray, engine: IntArray, values: IntArray, classifySeconds: Int, out: IntArray, progress: Progress?): Int

    /** Ouvre la lecture du morceau [value] (0 = échec). */
    @JvmStatic external fun open(rom: ByteArray, engine: IntArray, value: Int, rate: Int): Long

    /** Remplit [buf] (stéréo entrelacé) ; retourne le nombre de trames (0 = le jeu s'est arrêté). */
    @JvmStatic external fun render(handle: Long, buf: ShortArray, frames: Int): Int

    /** Mesure de la boucle (voir music.LoopFinder) : avance de [ms] sans son ; [out] reçoit les salves d'écritures dans la
     *  puce son (début en µs, empreinte). Retourne le nombre de valeurs, -1 = jeu arrêté. Le lecteur ne sert qu'à ça. */
    @JvmStatic external fun probe(handle: Long, ms: Int, out: LongArray): Int

    @JvmStatic external fun close(handle: Long)

    /** Diagnostic : coupe des canaux du morceau en cours (bit 0 = carré 1, 1 = carré 2, 2 = onde, 3 = bruit). */
    @JvmStatic external fun mute(handle: Long, mask: Int)

    /**
     * Moteur Make Software (DuckTales 2…) : liste exacte des morceaux lue dans la ROM (méthode GB2MID). Remplit [engine]
     * (9 entiers, mode « pilote » : le jeu ne tourne pas) et [values]. Retourne leur nombre (0 = pas ce moteur).
     */
    @JvmStatic external fun makeSongs(rom: ByteArray, engine: IntArray, values: IntArray): Int
}
