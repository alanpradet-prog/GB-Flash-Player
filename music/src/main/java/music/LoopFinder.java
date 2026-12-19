package music;

import java.util.Arrays;

/**
 * [GB Flash Player] Durée d'un tour (intro + boucle) mesurée sur n'importe quel pilote Game Boy, sans connaître son
 * format. Le moteur relève les écritures du jeu dans la puce son, regroupées en « salves » par canal (une salve =
 * écritures rapprochées sur un même canal, en pratique une note ou une mise à jour) : heure de début et empreinte du
 * contenu, canal dans les 3 bits du bas (voir apu_trace.h). Quand le morceau reboucle, le pilote refait les mêmes
 * écritures, quel que soit l'état interne du son : on compare donc ces suites, pas le son.
 *
 * Chaque canal est étudié seul : certains pilotes (Konami…) font avancer chaque canal à son propre rythme, si bien
 * que l'entrelacement des canaux et l'heure exacte des salves varient d'un tour à l'autre. Pour un canal, la boucle
 * est la plus petite période (en salves) telle que le contenu se répète à l'identique jusqu'à maintenant et que la
 * durée d'un tour reste la même à {@link #JITTER_US} près. Le morceau boucle sur le plus petit multiple commun des
 * boucles des canaux (vérifié canal par canal), à partir du moment où le dernier canal devient périodique. Le tour finit au début de la 2e
 * occurrence de cette boucle (prise au point le plus tôt où tout devient périodique : si la fin de l'intro ressemble
 * à la fin de la boucle, on a quand même entendu l'intro puis la boucle entière).
 *
 * Une boucle n'est acceptée qu'après avoir tenu au moins une boucle entière de plus et au moins {@link #CONFIRM_US} :
 * un passage répété deux ou trois fois n'est pas pris pour la boucle. Un pilote qui ne se répète jamais à l'identique
 * (aléatoire, compteur qui tourne) ne donne rien : on garde alors la durée fixe. Les réglages communs (FF24-FF26 :
 * volume général, stéréo) sont ignorés.
 */
public final class LoopFinder {
    /** Boucle la plus courte acceptée pour le morceau. */
    static final long MIN_LOOP_US = 3_000_000L;
    /** Durée minimale pendant laquelle la répétition doit tenir (en plus d'une boucle entière). */
    static final long CONFIRM_US = 30_000_000L;
    /** Écart toléré sur la durée d'un tour (pilote sur minuteur, canal en retard d'une ou deux images). */
    private static final long JITTER_US = 40_000L;
    /** Réexamen des suites toutes les EVAL_US de musique. */
    private static final long EVAL_US = 1_000_000L;
    private static final int CHANNELS = 5, MAX_LCM = 8;

    private final long[][] times = new long[CHANNELS][], keys = new long[CHANNELS][];
    private final int[] count = new int[CHANNELS];
    private long last = -1, nextEval = EVAL_US, pass = -1;

    public LoopFinder() {
        for (int c = 0; c < CHANNELS; c++) { times[c] = new long[1024]; keys[c] = new long[1024]; }
    }

    /** Durée d'un tour trouvée (µs depuis le début du morceau), ou -1 tant qu'elle n'est pas confirmée. */
    public long passUs() { return pass; }
    /** Heure de la dernière salve reçue (µs), -1 si aucune. */
    public long lastUs() { return last; }

    /** Ajoute des paires (début en µs, empreinte | canal) telles que les donne le moteur. Retourne {@link #passUs()}. */
    public long add(long[] pairs, int count) {
        for (int i = 0; i + 1 < count && pass < 0; i += 2) add(pairs[i], pairs[i+1]);
        return pass;
    }

    public long add(long timeUs, long hash) {
        if (pass >= 0) return pass;
        int c = (int) (hash & 7);
        if (c >= CHANNELS) return -1;
        int n = count[c];
        if (n == times[c].length) {
            times[c] = Arrays.copyOf(times[c], n * 2);
            keys[c] = Arrays.copyOf(keys[c], n * 2);
        }
        times[c][n] = timeUs;
        keys[c][n] = hash;
        count[c] = n + 1;
        if (timeUs > last) last = timeUs;
        if (last >= nextEval) {
            nextEval = last + EVAL_US;
            pass = evaluate(last);
        }
        return pass;
    }

    /** Boucle d'un canal qui tient jusqu'à maintenant : {début de la partie périodique, durée} en µs, ou null. */
    private long[] channelLoop(int c) {
        for (int p = 1; p <= count[c] / 2; p++) {
            long[] r = periodic(c, p);
            if (r != null) return r;
        }
        return null;
    }

    /** Le canal se répète-t-il tous les [loop] µs ? Retourne le début de la partie périodique, ou -1. */
    private long periodicAt(int c, long loop) {
        long[] t = times[c];
        int n = count[c], lo = 1, hi = n - 1;
        if (n < 2) return -1;
        // Décalage en salves dont la durée est la plus proche de [loop] (durée croissante avec le décalage)
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (t[n-1] - t[n-1-mid] < loop) lo = mid + 1; else hi = mid;
        }
        int best = lo;
        if (lo > 1 && Math.abs(t[n-1] - t[n-lo] - loop) < Math.abs(t[n-1] - t[n-1-lo] - loop)) best = lo - 1;
        if (Math.abs(t[n-1] - t[n-1-best] - loop) > JITTER_US) return -1;
        long[] r = periodic(c, best);
        return r == null ? -1 : r[0];
    }

    /**
     * Période de [p] salves : contenu identique et durée d'un tour constante (à {@link #JITTER_US} près) depuis un
     * certain point jusqu'à maintenant, sur au moins un tour complet répété. {début, durée} en µs, ou null.
     */
    private long[] periodic(int c, int p) {
        long[] t = times[c], k = keys[c];
        int n = count[c];
        if (p < 1 || p > n / 2) return null;
        long ref = t[n-1] - t[n-1-p];
        if (ref <= 0) return null;
        int s = n - 1 - p;
        while (s > 0 && k[s-1] == k[s-1+p] && Math.abs(t[s-1+p] - t[s-1] - ref) <= JITTER_US) s--;
        // Au moins un tour complet répété, sinon ce n'est qu'un motif en cours.
        if (n - 1 - (s + p) < p || t[n-1] - t[s+p] < ref - JITTER_US) return null;
        // Le canal est périodique dès qu'il n'y a plus de salve sans correspondante : après la dernière salve
        // différente, et pas plus d'un tour avant la salve qui ouvre la 2e occurrence. Un canal qui n'écrit
        // qu'en fin de boucle (commande de saut…) est donc périodique bien avant sa première salve répétée.
        long loop = t[s+p] - t[s];
        return new long[]{Math.max(s > 0 ? t[s-1] + 1 : 0, Math.min(t[s], t[s+p-1] - loop)), loop};
    }

    private long evaluate(long now) {
        long longest = 0;
        for (int c = 1; c < CHANNELS; c++) {
            if (count[c] == 0) continue;
            long[] r = channelLoop(c);
            if (r != null) longest = Math.max(longest, r[1]);
        }
        // Motif de moins de 3 s qui se répète (bruitage, ostinato) : pas pris pour une boucle, même multiplié.
        if (longest < MIN_LOOP_US) return -1;
        // Boucle du morceau : la plus longue boucle de canal, ou un de ses multiples, sur laquelle tous les canaux
        // se répètent (vérifié directement : un canal de batterie dont les deux moitiés ne diffèrent que d'un
        // peu de rythme passerait pour une période deux fois plus courte).
        candidates:
        for (int m = 1; m <= MAX_LCM; m++) {
            long loop = longest * m, latest = 0;
            boolean silent = false;
            for (int c = 1; c < CHANNELS; c++) {
                if (count[c] == 0) continue;
                long x = periodicAt(c, loop);
                if (x < 0) { silent = true; continue; }
                latest = Math.max(latest, x);
            }
            // Un canal qui ne se répète pas n'est toléré que s'il s'est tu avant la boucle.
            if (silent)
                for (int c = 1; c < CHANNELS; c++)
                    if (count[c] > 0 && periodicAt(c, loop) < 0 && times[c][count[c]-1] >= latest) continue candidates;
            long end = latest + loop;   // début de la 2e occurrence
            return now - end >= Math.max(loop, CONFIRM_US) ? end : -1;
        }
        return -1;
    }

    /** Code d'un morceau qui s'arrête à [seconds] (au moins 2 s) sans boucler : nombre ≤ -2, voir {@link #endSeconds}. */
    public static double ended(double seconds) { return -seconds; }
    /** Heure de fin d'un résultat de {@link #measure} qui s'arrête sans boucler, ou -1 si ce n'en est pas un. */
    public static double endSeconds(double result) { return result <= -2 ? -result : -1; }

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
     * Fait tourner [probe] sans le jouer jusqu'à trouver le tour, au plus [maxSeconds] de musique. Retourne la durée
     * d'un tour en secondes ; ou, si le pilote n'écrit plus rien pendant 20 s (morceau qui ne boucle pas et s'arrête),
     * {@link #ended} de l'heure de sa dernière écriture ; sinon -1 (rien trouvé, ou [cancelled]).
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
            if (last >= 0 && ms * 1000L - last > 20_000_000L) return last >= 2_000_000L ? ended(last / 1e6) : -1;
            if (last < 0 && ms > 30_000) return -1;
        }
        return -1;
    }
}
