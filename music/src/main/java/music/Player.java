package music;

public final class Player implements AudioSource {
    static { System.loadLibrary("music"); }
    private static native long create(byte[] gbs);
    private static native void start(long ptr, int index);
    private static native void render(long ptr, short[] samples);
    private static native void destroy(long ptr);
    private static native void mute(long ptr, int mask);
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
    public synchronized void close() {
        stop();
        if (ptr != 0) destroy(ptr);
        ptr = 0;
    }
}
