package music;

import java.util.function.BooleanSupplier;

/** One headless SameBoy instance per stream, including its own volatile cartridge RAM. */
public final class RomAudio implements AudioSource {
    static { System.loadLibrary("rom_audio"); }
    private static native void trace(long ptr,int site,int value);
    private static native int[] result(long ptr);
    synchronized void trace(int site,int value) { check(); trace(ptr,site,value); }
    synchronized int[] result() { check(); return result(ptr); }

    private static native long create(byte[] rom, int rate, int[] watch);
    private static native int render(long ptr, short[] samples, int mask, int keys);
    private static native int observed(long ptr);
    private static native void destroy(long ptr);
    private static native void probe(long ptr);
    private static native int drain(long ptr, long[] out);
    /**
     * [GB Flash Player] Mesure de la boucle : relève désormais les écritures dans la puce son (voir LoopFinder).
     * Appeler au début du morceau ; les heures sont comptées à partir de là.
     */
    public synchronized void probeApu() { check(); probe(ptr); }
    /** Salves terminées depuis le dernier appel : paires (début en µs, empreinte). Retourne le nombre de valeurs. */
    public synchronized int drainApu(long[] out) { check(); return drain(ptr, out); }

    private static native byte[] capture(long ptr);
    private static native boolean restore(long ptr, byte[] state);
    public synchronized byte[] bookmark() {
        check();
        byte[] state = capture(ptr);
        if (state == null) throw new IllegalStateException("Repère indisponible");
        return state;
    }
    synchronized void resumeFrom(byte[] state) {
        check();
        if (!restore(ptr,state)) throw new IllegalStateException("Repère illisible");
    }
    private long ptr;
    private final int rate;
    private long frames;
    private int muted, bank = -1;
    private boolean paused, heard;

    public RomAudio(byte[] rom, int rate, int[] watch) {
        this.rate = rate;
        ptr = create(rom, rate, watch);
        if (ptr == 0) throw new IllegalArgumentException("ROM GB/GBC illisible");
    }
    public synchronized int observedOffset() {
        check();
        return observed(ptr);
    }
    private void check() {
        if (ptr == 0) throw new IllegalStateException("Closed");
    }
    public synchronized boolean read(short[] pcm) { return readKeys(pcm, 0); }
    public synchronized boolean readKeys(short[] pcm, int keys) {
        check();
        if (paused) return false;
        if (pcm.length == 0 || pcm.length > 4096 || pcm.length % 2 != 0)
            throw new IllegalArgumentException("PCM");
        bank = render(ptr, pcm, muted, keys);
        if (bank == -2) throw new IllegalStateException("APU bloquée");
        frames += pcm.length / 2;
        if (!heard) heard = active(pcm);
        return true;
    }
    public static boolean active(short[] pcm) {
        int min = 32767, max = -32768;
        for (short s : pcm) { min = Math.min(min, s); max = Math.max(max, s); }
        return max - min > 128;
    }

    public synchronized void setMuted(int mask) { muted = mask & 15; }
    public synchronized void pause() { paused = true; }
    public synchronized void resume() { check(); paused = false; }
    public synchronized long elapsedMs() { return frames * 1000 / rate; }
    public synchronized String status() {
        return "SameBoy · banque du dernier accès APU=" +
            (bank < 0 ? "?" : String.format("0x%02X", bank)) +
            " PCM=" + heard + " ms=" + elapsedMs() + " state=" +
            (ptr == 0 ? "closed" : paused ? "paused" : "playing");
    }
    public synchronized void close() {
        if (ptr != 0) destroy(ptr);
        ptr = 0;
    }

    // 1/16 second per block. Skip isolated clicks and constant DC.
    public static int probe(byte[] rom, int[] watch, BooleanSupplier cancelled) {
        try (RomAudio stream = new RomAudio(rom, 8192, watch)) {
            short[] pcm = new short[1024];
            int hits = 0, start = 0;
            for (int block = 0; block < 16 * 24; block++) {
                if (cancelled.getAsBoolean()) throw new java.util.concurrent.CancellationException();
                stream.readKeys(pcm, keys(block));
                if (active(pcm)) {
                    if (hits == 0) start = block;
                    hits++;
                }
                if (hits >= 9) return start;
                if (block - start >= 20) hits = 0;
            }
            return -1;
        }
    }

    // Only during silent-boot search. Inputs go to a volatile emulator, never to the host.
    public static int keys(int block) {
        if (block >= 160 && block < 164 || block >= 288 && block < 292) return 128;
        if (block >= 224 && block < 228 || block >= 336 && block < 340) return 16;
        return 0;
    }
}
