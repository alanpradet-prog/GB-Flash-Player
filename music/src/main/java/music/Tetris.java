package music;

import java.util.List;

// meithecatte/gbtetris 5b2a33f, constants.asm, hram.asm, wram.asm, bank_001.asm.
final class Tetris {
    static boolean matches(byte[] rom) {
        if(rom.length!=32768 || (rom[0x7ff0]&255)!=0xc3 || (rom[0x7ff3]&255)!=0xc3) return false;
        String hash=Ladx.hash(rom,"MD5");
        return hash.equals("084f1e457749cdec86183189bd88ce69") ||
               hash.equals("982ed5d2b12a0377eb14bcdc4123744e");
    }
    static void songs(List<Playlist.Track> tracks) {
        int[] ids={5,6,7,3,1,2,4,8,9,16};
        String[] names={"Type A","Type B","Type C","Écran titre","Meilleurs scores",
            "Fin du mode B","Fin du mode A","Tension","Multijoueur","Final"};
        for(int i=0;i<ids.length;i++) tracks.add(new Playlist.Track(ids[i],0,-1,1,0,names[i]));
    }
    static byte[] build(byte[] rom,int id) {
        SoundProgram program=new SoundProgram(rom.clone());
        program.tetris(id);
        return program.tick(0x7ff0);
    }
}
