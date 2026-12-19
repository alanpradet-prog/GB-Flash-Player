package music;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * [GB Flash Player] Durée d'un tour (intro + boucle) mesurée sur n'importe quel pilote Game Boy, sans connaître son
 * format. Le moteur relève les écritures du jeu dans la puce son, regroupées en « salves » (une salve = écritures
 * rapprochées, en pratique une mise à jour du pilote) : heure de début et empreinte du contenu (voir apu_trace.h).
 * Quand le morceau reboucle, le pilote refait exactement les mêmes écritures, quel que soit l'état interne du son
 * (bruit, phase des ondes) : la suite des salves se répète. On compare donc ces suites, pas le son.
 *
 * Le tour finit au début de la 2e occurrence de la boucle, prise au point le plus tôt où la suite devient périodique :
 * si la fin de l'intro est identique à la fin de la boucle, ce point est un peu avant le « vrai » début de boucle,
 * et on a quand même entendu l'intro puis la boucle entière une fois. Une répétition n'est acceptée qu'après avoir tenu au moins
 * une boucle entière et au moins {@link #CONFIRM_US} : un passage répété deux ou trois fois dans un morceau n'est pas
 * pris pour la boucle. Un pilote qui ne se répète jamais à l'identique (aléatoire, compteur qui tourne) ne donne
 * rien : on garde alors la durée fixe.
 */
public final class LoopFinder {
    /** Boucle la plus courte acceptée. */
    static final long MIN_LOOP_US = 3_000_000L;
    /** Durée minimale pendant laquelle la répétition doit tenir (en plus d'une boucle entière). */
    static final long CONFIRM_US = 30_000_000L;
    /** Écart de durée toléré entre deux tours (pilote réglé sur un minuteur, gigue d'interruption). */
    private static final long JITTER_US = 2_000L;
    /** Écart entre salves arrondi à ce pas dans l'empreinte (même notes, autre rythme = autre suite). */
    private static final long GAP_STEP_US = 2_000L;
    private static final int MAX_MATCHES = 16, MAX_ACTIVE = 512;
    /** Les nouvelles boucles sont cherchées sur des fenêtres de GRAM salves : une note isolée revient souvent, une
     * phrase entière beaucoup moins, donc la bonne occurrence (un tour plus tôt) reste dans les dernières gardées. */
    private static final int GRAM = 24;
    private static final long GRAM_BASE = 0x100000001b3L;
    private static final long GRAM_DROP;   // GRAM_BASE^GRAM
    static {
        long p = 1;
        for (int i = 0; i < GRAM; i++) p *= GRAM_BASE;
        GRAM_DROP = p;
    }
    private long gram;

    private long[] times = new long[4096], keys = new long[4096];
    private int n;
    private final HashMap<Long, int[]> recent = new HashMap<>();   // fenêtre -> dernières positions (anneau)
    private final HashMap<Integer, Integer> active = new HashMap<>(); // période (en salves) -> début de la boucle
    private long pass = -1;

    /** Durée d'un tour trouvée (µs depuis le début du morceau), ou -1 tant qu'elle n'est pas confirmée. */
    public long passUs() { return pass; }
    /** Heure de la dernière salve reçue (µs), -1 si aucune. */
    public long lastUs() { return n > 0 ? times[n-1] : -1; }

    /** Ajoute des paires (début en µs, empreinte) telles que les donne le moteur. Retourne {@link #passUs()}. */
    public long add(long[] pairs, int count) {
        for (int i = 0; i + 1 < count && pass < 0; i += 2) add(pairs[i], pairs[i+1]);
        return pass;
    }

    public long add(long timeUs, long hash) {
        if (pass >= 0) return pass;
        if (n == times.length) {
            times = Arrays.copyOf(times, n * 2);
            keys = Arrays.copyOf(keys, n * 2);
        }
        long gap = n > 0 ? (timeUs - times[n-1] + GAP_STEP_US / 2) / GAP_STEP_US : 0;
        long key = (hash ^ (gap * 0x9e3779b97f4a7c15L)) * 0xbf58476d1ce4e5b9L;
        times[n] = timeUs;
        keys[n] = key;
        int at = n++;
        gram = gram * GRAM_BASE + key - (at >= GRAM ? keys[at - GRAM] * GRAM_DROP : 0);
        // Candidats en cours : la répétition continue-t-elle ?
        long best = -1;
        for (Iterator<Map.Entry<Integer, Integer>> it = active.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Integer, Integer> e = it.next();
            int period = e.getKey(), start = e.getValue();
            if (keys[at - period] != key) { it.remove(); continue; }
            long loopEnd = times[start + period], loop = loopEnd - times[start];
            if (timeUs - loopEnd >= Math.max(loop, CONFIRM_US)
                && Math.abs((timeUs - times[at - period]) - loop) <= JITTER_US
                && (best < 0 || loopEnd < best)) best = loopEnd;
        }
        if (best >= 0) { pass = best; return pass; }
        // Nouveaux candidats : même fenêtre de salves déjà vue, assez loin en arrière.
        if (at + 1 < GRAM) return -1;
        int[] ring = recent.get(gram);
        if (ring != null) {
            int count = Math.min(ring[0], MAX_MATCHES);
            for (int k = 0; k < count && active.size() < MAX_ACTIVE; k++) {
                int previous = ring[1 + Math.floorMod(ring[0] - 1 - k, MAX_MATCHES)];
                int period = at - previous;
                if (active.containsKey(period) || timeUs - times[previous] < MIN_LOOP_US) continue;
                // Début de la boucle : on remonte tant que les deux suites sont identiques.
                int start = previous;
                while (start > 0 && keys[start - 1] == keys[start - 1 + period]) start--;
                active.put(period, start);
            }
        } else {
            ring = new int[1 + MAX_MATCHES];
            recent.put(gram, ring);
        }
        ring[1 + ring[0] % MAX_MATCHES] = at;
        ring[0]++;
        return -1;
    }

    /** Source d'un moteur : avance de [ms] et donne les salves terminées ; -1 = le moteur s'est arrêté. */
    public interface Probe {
        int next(int ms, long[] out);
    }

    /** Mesure sur SameBoy : [audio] doit être au début du morceau (après un éventuel pré-roulement). */
    public static Probe of(RomAudio audio) {
        audio.probeApu();
        short[] pcm = new short[2048];
        return (ms, out) -> {
            long target = audio.elapsedMs() + ms;
            while (audio.elapsedMs() < target) if (!audio.read(pcm)) return -1;
            return audio.drainApu(out);
        };
    }

    /**
     * Fait tourner [probe] sans le jouer jusqu'à trouver le tour, au plus [maxSeconds] de musique. Arrêt anticipé si
     * le pilote n'écrit plus rien pendant 20 s (morceau fini : sa fin est gérée par la lecture) ou si [cancelled].
     * Retourne la durée d'un tour en secondes, ou -1.
     */
    public static double measure(Probe probe, int maxSeconds, java.util.function.BooleanSupplier cancelled) {
        LoopFinder finder = new LoopFinder();
        long[] out = new long[8192];
        for (int ms = 0; ms < maxSeconds * 1000; ms += 500) {
            if (cancelled.getAsBoolean()) return -1;
            int k = probe.next(500, out);
            if (k < 0) return -1;
            if (finder.add(out, k) >= 0) return finder.passUs() / 1e6;
            long last = finder.lastUs();
            if (last >= 0 && ms * 1000L - last > 20_000_000L) return -1;
            if (last < 0 && ms > 30_000) return -1;
        }
        return -1;
    }
}
