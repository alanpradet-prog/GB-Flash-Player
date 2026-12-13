package music;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Learn one song-selection instruction from actual execution, then replay
 * that instruction once per track. Stored addresses are physical ROM offsets. */
public final class CallDriver {
    private static final int RATE=8192, WINDOW=48;
    private static final class Print {
        final int[] changes=new int[12];
        int[] notes;
        boolean distinct(Print other) {
            int common=0, union=0, delta=0, total=0;
            for(int i=0;i<notes.length;i++) {
                common+=Integer.bitCount(notes[i]&other.notes[i]);
                union+=Integer.bitCount(notes[i]|other.notes[i]);
            }
            for(int i=0;i<changes.length;i++) {
                delta+=Math.abs(changes[i]-other.changes[i]);
                total+=Math.max(changes[i],other.changes[i]);
            }
            return common*5<union*4 && delta>Math.max(28,total/10);
        }
    }

    private final RomAudio stream;
    private final byte[] state;
    private final short[] pcm=new short[1024];
    private final int start, first;
    private final BooleanSupplier cancel;
    private final List<Print> prints=new ArrayList<>();
    private final List<Playlist.Track> tracks=new ArrayList<>();

    private CallDriver(RomAudio stream,int start,BooleanSupplier cancel) {
        this.stream=stream; this.start=start; this.cancel=cancel;
        first=Math.max(0,start-16);
        for(int i=0;i<first;i++) step(i);
        state=stream.bookmark();
    }
    private void step(int block) {
        if(cancel.getAsBoolean()) throw new java.util.concurrent.CancellationException();
        stream.readKeys(pcm,block<start+9 ? RomAudio.keys(block) : 0);
    }
    private boolean tryId(int site,int id) {
        stream.resumeFrom(state);
        stream.trace(site,id);
        Print p=new Print();
        int active=0, tail=0;
        for(int i=first;i<start+WINDOW;i++) {
            step(i);
            if(i<start) continue;
            if(RomAudio.active(pcm)) {
                active++;
                if(i>=start+32) tail++;
            }
            for(int n=2;n<pcm.length;n++)
                if(pcm[n-2]<=0 && pcm[n]>0) p.changes[(i-start)/4]++;
            if(i==start+15 && active==0) return false;
        }
        p.notes=stream.result();
        if(p.notes==null || active<24 || tail<6 || Arrays.stream(p.notes).map(Integer::bitCount).sum()<3)
            return false;
        for(Print previous:prints) if(!p.distinct(previous)) return false;
        prints.add(p);
        tracks.add(new Playlist.Track(id,start,site,site/16384,start+9,String.format(Locale.ROOT,"ID %02X",id)));
        return true;
    }

    public static List<Playlist.Track> discover(byte[] rom,int start,BooleanSupplier cancel) {
        if(start<0 || start>=384) return Collections.emptyList();
        try(RomAudio stream=new RomAudio(rom,RATE,new int[0])) {
            CallDriver d=new CallDriver(stream,start,cancel);
            stream.trace(-1,0);
            for(int b=d.first;b<=start+9;b++) d.step(b);
            int[] sites=stream.result();
            int attempts=0;
            for(int i=sites.length-1;i>=0 && attempts<10;i--) {
                int site=sites[i]>>8;
                if(site<2 || site>=rom.length) continue;
                attempts++;
                int original=sites[i]&255;
                d.tracks.clear(); d.prints.clear();
                if(!d.tryId(site,original)) continue;
                boolean[] tried=new boolean[256];
                tried[original]=true;
                for(int delta:new int[]{1,-1,2,-2,3,4}) {
                    int id=original+delta;
                    if(id>=0 && id<256) { tried[id]=true; d.tryId(site,id); }
                    if(d.tracks.size()>=3) break;
                }
                if(d.tracks.size()<3) continue;
                // A site already used earlier in the boot would be redirected
                // too soon on fresh playback. Reject that alias.
                if(d.first>0) {
                    try(RomAudio replay=new RomAudio(rom,RATE,new int[0])) {
                        replay.trace(site,original);
                        for(int b=0;b<d.first;b++) {
                            if(cancel.getAsBoolean()) throw new java.util.concurrent.CancellationException();
                            replay.readKeys(d.pcm,RomAudio.keys(b));
                        }
                        if(replay.result()!=null) continue;
                    }
                }
                for(int direction:new int[]{1,-1}) {
                    int misses=0;
                    for(int id=original+direction;id>=0 && id<256 && misses<8;id+=direction)
                        if(!tried[id]) misses=d.tryId(site,id) ? 0 : misses+1;
                }
                d.tracks.sort(Comparator.comparingInt(t->t.id));
                return d.tracks;
            }
        }
        return Collections.emptyList();
    }

    public static RomAudio open(byte[] rom,Playlist.Track track) {
        if(track.hit<2 || track.hit>=rom.length || track.id<0 || track.id>255)
            throw new IllegalArgumentException("Appel audio invalide");
        RomAudio audio=new RomAudio(rom,Player.RATE,new int[0]);
        audio.trace(track.hit,track.id);
        return audio;
    }
}
