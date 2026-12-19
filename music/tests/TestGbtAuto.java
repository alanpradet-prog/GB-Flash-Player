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

    public static void main(String[] args) throws Exception {
        for(int v=Files.exists(Paths.get(args[0],"test1.gb")) ? 1 : 2;v<=4;v++) {
            int width=Math.max(2,v);
            byte[] rom=Files.readAllBytes(Paths.get(args[0],"test"+v+".gb"));
            byte[] copy=rom.clone();
            assert GbtDriver.supported(Arrays.copyOf(rom,16384));
            assert GbtDriver.discover(rom,()->true).isEmpty();
            List<Playlist.Track> tracks=GbtDriver.discover(rom,()->false);
            assert tracks.size()==2 : tracks.size();
            assert tracks.get(0).id==0x4200 && tracks.get(1).id==0x4200+width*3;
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
            assert GbtDriver.discover(rom,()->false).size()==2;
            Arrays.fill(rom,0x8200,0x8400,(byte)0xff);
            assert GbtDriver.discover(rom,()->false).isEmpty();
            try { GbtDriver.open(rom,tracks.get(0)); throw new AssertionError(); }
            catch(IllegalArgumentException expected) {}
            Arrays.fill(copy,0,0x4000,(byte)0);
            assert !GbtDriver.supported(copy);
        }
    }
}
