package music;

public final class Player implements AudioSource {
    static { System.loadLibrary("music"); }
    private static native long create(byte[] gbs);
    private static native void start(long ptr, int index);
    private static native void render(long ptr, short[] samples);
    private static native void destroy(long ptr);
    private static native void mute(long ptr, int mask);
    private static native long probe(long ptr);
    private static native int drain(long state, long[] out);
    private static native void unprobe(long ptr, long state);
    private long trace;
    public synchronized void setMuted(int mask) {
        check();
        mute(ptr, mask & 15);
    }
    public static final int RATE = 44100;
    private long ptr, frames;
    private int id;
    private boolean running, signal;
    Player(byte[] gbs) { ptr = create(gbs); }

    private void check() {
        if (ptr == 0) throw new IllegalStateException("Closed");
    }
    public synchronized void play(int track) {
        check();
        Ladx.bank(track);
        stop();
        start(ptr, track - 1);
        id = track;
        running = true;
    }
    public synchronized void pause() { running = false; }
    public synchronized void resume() { check(); running = id != 0; }
    public synchronized void stop() { running = signal = false; id = 0; frames = 0; }
    public synchronized boolean read(short[] pcm) {
        check();
        if (!running) return false;
        if (pcm.length == 0 || pcm.length % 2 != 0) throw new IllegalArgumentException();
        render(ptr, pcm);
        frames += pcm.length / 2;
        for (short s : pcm) if (s > 32 || s < -32) { signal = true; break; }
        return true;
    }
    public synchronized long elapsedMs() { return frames * 1000 / RATE; }
    public synchronized String status() {
        return "GBS/libgme id=" + id + " bank=" +
            (id == 0 ? "-" : Integer.toHexString(Ladx.bank(id))) +
            " PCM=" + signal + " ms=" + elapsedMs() + " state=" +
            (ptr == 0 ? "closed" : running ? "playing" : id == 0 ? "stopped" : "paused");
    }
    /** Mesure de la boucle (voir LoopFinder) : à partir de maintenant, relève les écritures dans la puce son. */
    public synchronized boolean probeApu() {
        check();
        if (trace == 0) trace = probe(ptr);
        return trace != 0;
    }
    /** Paires (début en µs depuis probeApu, empreinte | canal) des salves terminées ; retourne le nombre de valeurs. */
    public synchronized int drainApu(long[] out) { return trace == 0 ? 0 : drain(trace, out); }
    public synchronized void close() {
        stop();
        if (trace != 0) unprobe(ptr, trace);
        trace = 0;
        if (ptr != 0) destroy(ptr);
        ptr = 0;
    }
}
