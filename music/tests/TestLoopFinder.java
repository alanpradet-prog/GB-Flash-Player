package music;

import java.util.*;

/** LoopFinder on synthetic burst sequences (one burst every 1/60 s, like a driver updated at VBlank). */
public final class TestLoopFinder {
    private static final long TICK = 1_000_000L / 60;

    // Feeds bursts [song] once, then [loop] forever. Returns the measured pass in seconds.
    private static double run(long[] song, long[] loop) {
        LoopFinder f = new LoopFinder();
        long t = 0;
        for (long b : song) { if (f.add(t, b) >= 0) return f.passUs() / 1e6; t += TICK; }
        for (int i = 0; i < 100_000; i++) { if (f.add(t, loop[i % loop.length]) >= 0) return f.passUs() / 1e6; t += TICK; }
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
        for (int i = 0; i < never.length; i++) assert f.add(i * TICK, never[i]) < 0 : "false loop at " + i;
        // Driver that never repeats exactly (free-running counter): nothing found.
        f = new LoopFinder();
        for (int i = 0; i < 60_000; i++) assert f.add(i * TICK, i % 7 + 7L * (i / 997)) < 0;
        // Same bursts, but the second time at another rhythm: not the same music, no loop.
        f = new LoopFinder();
        long t = 0;
        for (int i = 0; i < 40_000; i++) {
            assert f.add(t, loop[i % loop.length]) < 0 : "rhythm ignored at " + i;
            t += (i / loop.length) % 2 == 0 ? TICK : 2 * TICK;
            if (i / loop.length >= 2) break;   // first pass at 1 tick, second at 2 ticks, start of a third
        }
        System.out.println("LoopFinder: loops, repeated phrases and non-repeating drivers OK");
    }
}
