package music;

import java.util.List;

// pret/pokered symbols c88672b, constants/music_constants.asm, home/audio.asm.
// Both English retail builds have identical audio entry points and headers.
final class Kanto {
    // Localized releases shift code. Match the No-Intro SHA-1, then
    // locate PlayMusic, hLoadedROMBank and all three channel update loops in situ.
    private static final String[] localized={
        "20e72dc6f41493eee1fdd0cef54214e6c3389688",
        "7715e7b133e8634df48918b9138374110212a108",
        "fc17c5b904d551b1b908054ccd1c493f755f832a",
        "87d523fe1a0c548db7c5477b451ddec1eb083c06",
        "47faa910d0e073c600665bf9c83b6bd17babdf8a",
        "47a7622fa30e6402a3891fe65b3a930bf9bd7aec",
        "f69ed1a1332f04c24c7db899a09019bb045fa8b3",
        "65b97cf8f2f1cff711a6d08c6c894c8ce65ce522",
    };

    private static int find(byte[] rom,int bank,int... pattern) {
        return search(rom,bank*16384,(bank+1)*16384,pattern);
    }
    private static int search(byte[] rom,int begin,int end,int... pattern) {
        int found=-1;
        outer: for(int p=begin;p<=end-pattern.length;p++) {
            for(int i=0;i<pattern.length;i++)
                if(pattern[i]>=0 && (rom[p+i]&255)!=pattern[i]) continue outer;
            if(found>=0) return -1;
            found=p;
        }
        return found;
    }

    static int[] locate(byte[] rom) {
        int play=find(rom,0,0x47,0xea,-1,-1,0xaf,0xea,-1,-1,0x79,0xea,-1,-1,0xea,-1,-1,
            0x78,0xe5,0xd5,0xc5,0x47);
        if(play<0) return null;
        int load=search(rom,play,Math.min(play+256,16384),0xf0,-1,0xe0,-1,0xfa,-1,-1,0xe0,-1,0xea,0,0x20,0xfe,2);
        if(load<0 || rom[load+1]!=rom[load+8]) return null;
        int[] entries={play,rom[load+1]&255,0,0,0};
        int slot=2;
        for(int bank:new int[]{2,8,31}) {
            int update=find(rom,bank,0x0e,0,0x06,0,0x21,-1,-1,0x09,0x7e,0xa7,0x28,-1,
                0x79,0xfe,4,0x30);
            if(update<0) return null;
            entries[slot++]=0x4000+(update&0x3fff);
        }
        return entries;
    }

    static boolean matches(byte[] rom) {
        if(rom.length!=0x100000) return false;
        String sha=Ladx.hash(rom,"SHA-1");
        if(java.util.Arrays.asList(localized).contains(sha)) return locate(rom)!=null;
        return sha.equals("d7037c83e1ae5b39bde3c30787637ba1d4c48ce2")
            || sha.equals("ea9bcae617fdf159b045185467ae58b2e4a48b9a");
    }
    private static void bank(List<Playlist.Track> tracks,int bank,int[] headers,String titles) {
        String[] names=titles.split("/");
        for(int i=0;i<headers.length;i++)
            tracks.add(new Playlist.Track((headers[i]-0x4000)/3,0,-1,bank,0,names[i]));
    }
    static void songs(List<Playlist.Track> tracks) {
        bank(tracks,2,new int[]{0x422e,0x4237,0x4240,0x4249,0x4255,0x425e,0x4267,0x4270,
            0x427c,0x4288,0x4291,0x429a,0x42a3,0x42af,0x42b8,0x42c1,0x42cd,0x42d9,0x42e5,0x42f1},
            "Bourg Palette/Centre Pokémon/Arène/Villes I/Villes II/Céladopole/Cramois’Île/Carmin sur Mer/"+
            "Lavanville/Océane/Professeur Chen/Rival/Musée/Parc Safari/Soins/Routes I/Routes II/Routes III/Routes IV/Plateau Indigo");
        bank(tracks,8,new int[]{0x42be,0x42c7,0x42d0,0x42d9,0x42e2,0x42eb,0x42f4},
            "Champion d’arène/Combat de Dresseur/Pokémon sauvage/Combat final/Victoire sur un Dresseur/"+
            "Victoire sur un Pokémon sauvage/Victoire sur un Champion");
        bank(tracks,31,new int[]{0x4249,0x4255,0x425e,0x4267,0x4270,0x4276,0x4282,0x428b,0x4294,
            0x42a0,0x42ac,0x42b8,0x42c4,0x42d0,0x42d9,0x42e2,0x42eb,0x42f4},
            "Écran titre/Générique/Panthéon/Laboratoire de Chen/Chant de Rondoudou/Bicyclette/Surf/Casino/"+
            "Combat d’introduction/Donjon I/Donjon II/Donjon III/Manoir Pokémon/Tour Pokémon/Sylphe SARL/"+
            "Rencontre hostile/Dresseuse/Dresseur");
    }
    static byte[] build(byte[] rom,Playlist.Track t) {
        SoundProgram program=new SoundProgram(rom.clone());
        int[] entries=locate(rom);
        if(entries==null) entries=new int[]{0x23a1,0xb8,0x5103,0x5879,0x5177}; // English symbols
        program.pokemon(t.index,t.id,entries[0],entries[1]);
        return program.tick(entries[t.index==2 ? 2 : t.index==8 ? 3 : 4]);
    }
}
