package music;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

public final class TestGbt {
    static void menu() {
        byte[] rom=new byte[32768];
        byte[] command={0x61,0x60,0x61,0x05,1,0x40,0};
        byte[] text="Playing \"Test\"".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        for(int p:new int[]{0,64,128,192,256}) {
            System.arraycopy(command,0,rom,p,command.length);
            System.arraycopy(text,0,rom,p+command.length,text.length);
        }
        rom[128+3]=6; // same label, different song
        rom[192+4]=2; // bank outside image
        rom[256+2]=0x20; // not in switchable ROM
        List<Playlist.Track> tracks=new ArrayList<>();
        Gbt.songs(rom,tracks);
        assert tracks.size()==2 && tracks.get(0).id==0x6105 && tracks.get(1).id==0x6106;
        assert tracks.get(0).index==1 && tracks.get(0).label.equals("Test");
        assert !Gbt.matches(rom);
        try { new Playlist(rom,null,"GBT"); throw new AssertionError(); }
        catch(IllegalArgumentException expected) {}
    }

    /** Optional local regression. No ROM or rendered audio is saved. */
    public static void main(String[] args) throws Exception {
        menu();
        if(args.length==0) return;
        byte[] rom=Files.readAllBytes(Paths.get(args[0]));
        byte[] before=rom.clone();
        assert "GBT".equals(LibraryIndex.direct(rom));
        Playlist list=new Playlist(rom,null,"GBT");
        assert list.tracks.size()==18;
        // The general recognizer must find the same menu without the SHA-1 profile.
        var generic=GbtDriver.discover(rom,()->false);
        assert generic.size()==list.tracks.size();
        for(int i=0;i<generic.size();i++) {
            var a=generic.get(i);
            var b=list.tracks.get(i);
            assert a.index==b.index && a.id==b.id && a.label.equals(b.label);
        }
        // Without the menu strings, GBVM references must still cover every named song.
        byte[] blind=rom.clone();
        for(int i=0;i+4<blind.length;i++) {
            if(blind[i]=='P' && blind[i+1]=='l' && blind[i+2]=='a' && blind[i+3]=='y') blind[i]=0;
        }
        var scripts=GbtDriver.discover(blind,()->false);
        for(var t:generic) assert scripts.stream().anyMatch(x -> x.index==t.index && x.id==t.id);
        Set<String> prints=new HashSet<>();
        for(Playlist.Track t:list.tracks) {
            short[] pcm=new short[1764];
            byte[] data=new byte[pcm.length*2];
            java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256");
            int active=0;
            try(AudioSource audio=list.open(t)) {
                for(int n=0;n<600;n++) {
                    if(n==150) {
                        audio.pause();
                        assert !audio.read(pcm) && audio.elapsedMs()==3000;
                        audio.resume();
                    }
                    assert audio.read(pcm);
                    if(RomAudio.active(pcm)) active++;
                    for(int i=0;i<pcm.length;i++) {
                        data[2*i]=(byte)(pcm[i]>>8);
                        data[2*i+1]=(byte)pcm[i];
                    }
                    md.update(data);
                }
                assert active>50 && audio.elapsedMs()==12000;
            }
            String signature=Base64.getEncoder().encodeToString(md.digest());
            assert prints.add(signature);
            // One pass from the song data, -1 if the driver would leave the order list.
            double pass=list.passSeconds(t);
            assert pass==-1 || pass>1 : pass;
            System.out.printf("%02X:%04X %d %s %s (tour %.1f s)%n",t.index,t.id,active,signature,t.label,pass);
        }
        assert Arrays.equals(before,rom);
        rom[0x4000]^=1;
        assert !Gbt.matches(rom);
        System.out.println("GBT: 18 distinct 12-second streams, pause/resume and ROM integrity OK");
    }
}
