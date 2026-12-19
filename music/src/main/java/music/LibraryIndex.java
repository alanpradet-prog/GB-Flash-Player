package music;

import java.util.LinkedHashMap;
import java.util.Map;
import java.io.IOException;
import java.util.function.BooleanSupplier;

/** Call off the UI thread, with a stable import ID including its content revision. */
public final class LibraryIndex {
    public interface Snapshot { byte[] read() throws IOException; }
    private final Map<String,String> results = new LinkedHashMap<String,String>(128,0.75f,true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String,String> entry) {
            return size()>512;
        }
    };
    public String find(String key, long length, Snapshot snapshot) throws IOException {
        return find(key,length,snapshot,()->false);
    }
    public synchronized String find(String key, long length, Snapshot snapshot, BooleanSupplier cancel) throws IOException {
        if(length<32768 || length>8388608 || length%16384!=0) return null;
        if(!results.containsKey(key)) {
            byte[] data = snapshot.read();
            String profile = direct(data);
            if(profile == null && validHeader(data)) {
                int start = RomAudio.probe(data,new int[0],cancel);
                if(start>=0) profile="APU/"+start;
            }
            results.put(key,profile);
        }
        return results.get(key);
    }
    public static String direct(byte[] data) {
        if (!validHeader(data)) return null;
        String version = Ladx.identify(data);
        if (version != null) return version;
        String oracle=Oracles.identify(data);
        if (oracle!=null) return oracle;
        if (Tetris.matches(data)) return "TETRIS";
        if (Kanto.matches(data)) return "KANTO";
        if (Gbt.matches(data)) return "GBT";
        return Huge.scan(data,null) ? "HUGE" : null;
    }
    static boolean validHeader(byte[] rom) {
        if (rom.length<32768 || rom.length>8388608) return false;
        int code=rom[0x148]&255;
        int size=code<=8 ? 32768<<code : code==0x52 ? 72*16384 :
                 code==0x53 ? 80*16384 : code==0x54 ? 96*16384 : 0;
        if (rom.length!=size) return false;
        int check=0;
        for(int p=0x134;p<0x14d;p++) check-=rom[p]+1;
        return (byte)check==rom[0x14d];
    }
    public synchronized String findGba(String key,long length,Snapshot snapshot) throws IOException {
        if(length<512 || length>33554432) return null;
        if(!results.containsKey(key)) {
            byte[] data=snapshot.read();
            // [GB Flash Player] MP2K (jeux du commerce) : lu par libgbfpgba de l'appli, pas ici
            results.put(key,Maxmod.scan(data,null) ? "MAXMOD" : null);
        }
        return results.get(key);
    }
    public synchronized void invalidate(String key) { results.remove(key); }
}
