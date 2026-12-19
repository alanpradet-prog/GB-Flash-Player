package music;

import java.nio.file.*;
import java.util.*;

/** Generated tones with the original RGBDS drivers; see test-gbt-rgbds.sh. */
public final class TestGbtAuto {
    private static int cycles(byte[] rom, Playlist.Track t) {
        try (RomAudio stream=GbtDriver.open(rom,t)) {
            int cycles=0;
            short[] pcm=new short[1764];
            for(int i=0;i<50;i++) {
                assert stream.read(pcm);
                for(int j=2;j<pcm.length;j+=2) if(pcm[j-2]<=0 && pcm[j]>0) cycles++;
            }
            return cycles;
        }
    }

    // Seconds until the driver reads ROM offset `watch` again, resuming from state[0] (then saved there).
    private static double next(byte[] rom,Playlist.Track t,int watch,byte[][] state) {
        try (RomAudio stream=GbtDriver.open(rom,t,8192,new int[]{watch})) {
            if(state[0]!=null) stream.resumeFrom(state[0]);
            short[] pcm=new short[16];
            for(int i=0;i<8192*60/8;i++) {
                assert stream.read(pcm);
                if(stream.observedOffset()==watch) {
                    state[0]=stream.bookmark();
                    return (i+1)*8/8192.0;
                }
            }
            throw new AssertionError("offset never read");
        }
    }

    // Generic measurement (LoopFinder, sound-chip writes only): no knowledge of the GBT format.
    private static double generic(byte[] rom,Playlist.Track t) {
        try (RomAudio audio=GbtDriver.open(rom,t,8192,new int[0])) {
            return LoopFinder.measure(LoopFinder.of(audio),600,()->false);
        }
    }

    // One pass computed from the song data, and the loop measured on the real driver.
    private static void pass(byte[] rom,Playlist.Track t,int passTicks,int loopTicks,int loopRow) {
        double vbl=4194304.0/70224;
        double s=GbtDriver.passSeconds(rom,t);
        assert Math.abs(s-passTicks/vbl)<1e-9 : s+" s, expected "+passTicks/vbl;
        // Start offset (row 0 is read one row after start) plus at most one row: the first burst of the
        // loop follows a different gap the first time.
        // It may also end earlier, by less than one loop, when the end of the intro equals the end of the loop:
        // the sound is periodic from there, and intro + one full loop has still been heard.
        double g=generic(rom,t);
        System.out.printf("  generic %.3f s, computed %.3f s%n",g,s);
        assert g<s+0.4 && g>s-(loopTicks>0 ? loopTicks : passTicks)/vbl : g+" vs "+s;
        if(loopRow<0) return;
        byte[][] state=new byte[1][];
        // The loop row is also played once in the intro: measure between the 2nd and 3rd reads.
        next(rom,t,loopRow,state);
        next(rom,t,loopRow,state);
        double loop=next(rom,t,loopRow,state);
        System.out.printf("  pass %.3f s, loop measured %.3f s (expected %.3f)%n",s,loop,loopTicks/vbl);
        assert Math.abs(loop-loopTicks/vbl)<0.01 : loop;
    }

    public static void main(String[] args) throws Exception {
        for(int v=Files.exists(Paths.get(args[0],"test1.gb")) ? 1 : 2;v<=4;v++) {
            int width=Math.max(2,v);
            byte[] rom=Files.readAllBytes(Paths.get(args[0],"test"+v+".gb"));
            byte[] copy=rom.clone();
            assert GbtDriver.supported(Arrays.copyOf(rom,16384));
            assert GbtDriver.discover(rom,()->true).isEmpty();
            List<Playlist.Track> tracks=GbtDriver.discover(rom,()->false);
            assert tracks.size()==4 : tracks.size();
            assert tracks.get(0).id==0x4200 && tracks.get(1).id==0x4200+width*3;
            assert tracks.get(2).id==0x4200+width*5 && tracks.get(3).id==0x4200+width*8;
            // Speed 6 at 59.73 Hz. C: P0 at 6, then P2 sets 3 and breaks at row 15 to row 8 of P0.
            // The pass ends when (order, row, speed) repeats: P0 + P2 row 0, then 72 rows at 3.
            // D: P3 jumps back to itself at row 31.
            int bank=(v<=2 ? 2 : 3)*16384, p0=bank+0x0400;
            pass(rom,tracks.get(0),128*6,128*6,p0);
            pass(rom,tracks.get(1),64*6,-1,-1);
            if(v==2) { // v2.1.1 breaks past the list: not computable, the generic measurement may still find it
                assert GbtDriver.passSeconds(rom,tracks.get(2))==-1;
                System.out.printf("  v2 break past the list: generic %.3f s%n",generic(rom,tracks.get(2)));
            }
            else pass(rom,tracks.get(2),64*6+3+72*3,72*3,p0+(v==1 ? 8*8 : 5+7*4));
            pass(rom,tracks.get(3),64*6+32*6,32*6,bank+(v==1 ? 0x0a00 : 0x0705));
            int a=cycles(rom,tracks.get(0)), b=cycles(rom,tracks.get(1));
            System.out.printf("GBT fixture %d: %d / %d cycles%n",v,a,b);
            assert a>50 && b>a*1.8 && b<a*2.2;
            assert Arrays.equals(copy,rom);
            if(width==4) {
                // Both the order and pattern banks need the ninth MBC5 bit.
                byte[] large=Arrays.copyOf(rom,8*1024*1024);
                large[0x148]=8;
                System.arraycopy(rom,0x8000,large,258*16384,32768);
                Arrays.fill(large,0x8000,0x10000,(byte)0);
                for(int offset:new int[]{1,5,13}) large[258*16384+0x200+offset]=1;
                var high=GbtDriver.discover(large,()->false);
                assert high.size()==2 && high.get(0).index==258;
                assert Math.abs(cycles(large,high.get(0))-a)<4;
                System.out.println("MBC5 order 258, patterns 259 OK");
            }
            // Aliases must not turn a song into another item.
            System.arraycopy(rom,0x8200,rom,0x8300,3*width);
            assert GbtDriver.discover(rom,()->false).size()==4;
            Arrays.fill(rom,0x8200,0x8400,(byte)0xff);
            assert GbtDriver.discover(rom,()->false).isEmpty();
            try { GbtDriver.open(rom,tracks.get(0)); throw new AssertionError(); }
            catch(IllegalArgumentException expected) {}
            Arrays.fill(copy,0,0x4000,(byte)0);
            assert !GbtDriver.supported(copy);
        }
    }
}
