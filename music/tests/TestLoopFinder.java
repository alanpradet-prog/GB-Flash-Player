package music;

import java.util.*;

/** LoopFinder on synthetic burst sequences (one burst every 1/60 s, like a driver updated at VBlank). */
public final class TestLoopFinder {
    private static final long TICK = 1_000_000L / 60;

    // Feeds bursts [song] once, then [loop] forever. Returns the measured pass in seconds.
    private static double run(long[] song, long[] loop) {
        LoopFinder f = new LoopFinder();
        long t = 0;
        for (long b : song) { if (f.add(t, b << 3 | 1) >= 0) return f.passUs() / 1e6; t += TICK; }
        for (int i = 0; i < 100_000; i++) { if (f.add(t, loop[i % loop.length] << 3 | 1) >= 0) return f.passUs() / 1e6; t += TICK; }
        return -1;
    }

    private static long[] notes(Random r, int n) {
        long[] a = new long[n];
        for (int i = 0; i < n; i++) a[i] = r.nextInt(12);   // few distinct values: notes repeat a lot
        return a;
    }

    private static long[] concat(long[]... parts) {
        int n = 0;
        for (long[] p : parts) n += p.length;
        long[] out = new long[n];
        int at = 0;
        for (long[] p : parts) { System.arraycopy(p, 0, out, at, p.length); at += p.length; }
        return out;
    }

    public static void main(String[] args) {
        Random r = new Random(1);
        // Intro of 10 s, then a 36 s loop (4 + 4 + 28 s) that itself contains a 4 s phrase played twice.
        long[] intro = notes(r, 600), phrase = notes(r, 240), rest = notes(r, 1680);
        long[] loop = concat(phrase, phrase, rest);
        double pass = run(intro, loop);
        System.out.printf("intro 10 s + loop 36 s: %.3f s%n", pass);
        assert Math.abs(pass - 46) < 0.05 : pass;
        // Short loop (5 s): accepted once it has held for 30 s.
        long[] small = notes(r, 300);
        pass = run(notes(r, 120), small);
        assert Math.abs(pass - 7) < 0.05 : pass;
        // A phrase repeated 3 times (12 s) inside a song that never loops: no loop.
        long[] never = concat(notes(r, 300), phrase, phrase, phrase, notes(r, 30000));
        LoopFinder f = new LoopFinder();
        for (int i = 0; i < never.length; i++) assert f.add(i * TICK, never[i] << 3 | 1) < 0 : "false loop at " + i;
        // Driver that never repeats exactly (free-running counter): nothing found.
        f = new LoopFinder();
        for (int i = 0; i < 60_000; i++) assert f.add(i * TICK, (i % 7 + 7L * (i / 997)) << 3 | 1) < 0;
        // Same bursts, but the second time at another rhythm: not the same music, no loop.
        f = new LoopFinder();
        long t = 0;
        for (int i = 0; i < 40_000; i++) {
            assert f.add(t, loop[i % loop.length] << 3 | 1) < 0 : "rhythm ignored at " + i;
            t += (i / loop.length) % 2 == 0 ? TICK : 2 * TICK;
            if (i / loop.length >= 2) break;   // first pass at 1 tick, second at 2 ticks, start of a third
        }
        // Two channels on their own clocks (Konami-style): channel 1 loops every 6 s from 2 s, channel 2 every 4 s
        // from 5.1 s, each burst late by up to 2 frames at random. Song loop = 12 s from 5.1 s: pass at 17.1 s,
        // or a little earlier (periodic right after the last intro burst of channel 2, at 4.9 s + jitter).
        f = new LoopFinder();
        long[] a = notes(r, 30), b = notes(r, 20), ia = notes(r, 10), ib = notes(r, 25);
        double found = -1;
        for (int i = 0; i < 400 && found < 0; i++) {
            long ta = i * 200_000L, tb = i * 200_000L + 100_000L;   // one burst every 0.2 s on each channel
            long va = i < 10 ? ia[i] : a[(i - 10) % 30], vb = i < 25 ? ib[i] : b[(i - 25) % 20];
            f.add(ta + r.nextInt(3) * TICK, va << 3 | 1);
            if (f.add(tb + r.nextInt(3) * TICK, vb << 3 | 2) >= 0) found = f.passUs() / 1e6;
        }
        System.out.printf("two channels, loops 6 s and 4 s: %.3f s%n", found);
        assert found > 16.9 && found < 17.15 : found;
        // Driver that repeats a 0.4 s pattern for 63 s then stops (8 x 0.4 s would pass the 3 s minimum) (no loop): the song ends at its last write.
        long[] clock = {0};
        double res = LoopFinder.measure((ms, out) -> {
            int k = 0;
            for (long end = clock[0] + ms * 1000L; clock[0] < end; clock[0] += TICK)
                if (clock[0] < 63_000_000L && k + 2 <= out.length) { out[k++] = clock[0]; out[k++] = (clock[0] / TICK % 24) << 3 | 1; }
            return k;
        }, 900, () -> false);
        System.out.printf("stops after 63 s: %.3f (end %.3f s)%n", res, LoopFinder.endSeconds(res));
        assert Math.abs(LoopFinder.endSeconds(res) - 63) < 0.05 : res;
        assert LoopFinder.endSeconds(46) < 0 && LoopFinder.endSeconds(-1) < 0;
        System.out.println("LoopFinder: loops, repeated phrases and non-repeating drivers OK");
    }
}
