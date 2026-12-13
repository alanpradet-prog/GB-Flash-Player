package music;

import java.util.List;
import java.util.zip.CRC32;

// Entry points and IDs: Drenn1/oracles-disasm 21c924af, code/audio.s,
// code/bank0.s, constants/common/music.s. All executable audio code stays in the ROM.
final class Oracles {
    static final int BANK = 0x39;

    static String identify(byte[] rom) {
        if (rom.length < (BANK+1)*0x4000) return null;
        int base = BANK*0x4000;
        for (int v=0; v<=9; v+=3) {
            int p = base+v;
            if ((rom[p]&255)!=0xc3 || (rom[p+2]&0xc0)!=0x40) return null;
        }
        if (rom[0x13f]=='A' && rom[0x140]=='Z') {
            if (rom[0x141]=='8') return "AGES";
            if (rom[0x141]=='7') return "SEASONS";
        }
        CRC32 crc=new CRC32();
        crc.update(rom);
        switch ((int)crc.getValue()) {
            case 0x5933e3fa: case 0x3800a387: case 0x3272e6f9: return "AGES";
            case 0xdbac1357: case 0xd7e9f5d7: case 0xe42538f0: return "SEASONS";
            default: return null;
        }
    }

    private static final String[] NAMES = {
        null,"Écran titre","Mini-jeu","Monde extérieur","Monde extérieur · passé","Île du Croissant",
        "Essence","Palais d’Ambi","Nayru","Fin de partie","Cité Lynna","Village Lynna",
        "Village Zora","Salle de l’essence","Intérieur","Fontaine des fées",
        "Essence obtenue","Sélection du fichier","Chemin Bojo","Tombe des Esprits",
        "Donjon des Ailes","Grotte de la Lune","Donjon du Crâne","Donjon Couronne",
        "Grotte des Sirènes","Ventre de Jabu-Jabu","Tombeau Antique","Dernier donjon",
        "Château d’Onox","Salle des rites","Arbre Bojo","Tristesse",
        "Triomphe","Désastre","Sous l’eau","Pirates","Village Symétrie · présent",
        "Village Symétrie · passé","Maison Tokay","Rendez-vous avec Rosa",
        "Tour Noire","Générique I","Générique II","Thème de Maple","Jeu de Maple",
        "Mini-boss","Boss","Vue de côté","Forêt des Fées","Danse","Boss final",
        "Twinrova","Ganon","Ralph","Grotte",null,"Zelda sauvée","Grand Moblin",null,null,
        "Syrup",null,"Grotte Goron","Introduction I","Introduction II",null,null,null,null,null,
        "Entrée de la Tour Noire",null,null,null,"Avant le générique"
    };

    private static final String[] SEASONS=NAMES.clone();
    static {
        SEASONS[4]="Ruines du Temple"; SEASONS[5]="Ruines de Tarm";
        SEASONS[7]=null; SEASONS[8]="Carnaval"; SEASONS[10]="Village Horon";
        SEASONS[11]="Cache-cache"; SEASONS[12]="Cité engloutie";
        String[] dungeons={"Grotte du héros","Donjon Racine","Ruines du Serpent","Repaire du Papillon",
            "Donjon du Dragon Dansant","Grotte de la Licorne","Ruines Anciennes","Crypte de l’Explorateur",
            "Temple de l’Épée et de l’Écu"};
        System.arraycopy(dungeons,0,SEASONS,0x12,dungeons.length);
        SEASONS[0x22]="Danse de Subrosia"; SEASONS[0x24]=null; SEASONS[0x25]=null;
        SEASONS[0x26]="Boutique de Subrosia"; SEASONS[0x28]="Subrosia"; SEASONS[0x30]=null;
        SEASONS[0x35]="Désert de Samasa"; SEASONS[0x3d]="Chant des tempêtes";
    }
    private static String[] names(String route) {
        return "AGES".equals(route) ? NAMES : SEASONS;
    }

    static void songs(String route,List<Playlist.Track> tracks) {
        String[] titles=names(route);
        for(int i=1;i<titles.length;i++) if(titles[i]!=null)
            tracks.add(new Playlist.Track(i,0,-1,BANK,0,titles[i]));
    }

    static byte[] build(byte[] rom,int id) {
        String route=identify(rom);
        if (route==null || id<1 || id>=NAMES.length || names(route)[id]==null)
            throw new IllegalArgumentException("Oracle");
        return new SoundProgram(rom.clone()).oracle(id);
    }
}
