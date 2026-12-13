package music;

public interface AudioSource extends AutoCloseable {
    void setMuted(int mask);
    void pause();
    void resume();
    boolean read(short[] pcm);
    long elapsedMs();
    String status();
    void close();
}
