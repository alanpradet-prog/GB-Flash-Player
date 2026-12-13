package music;

import java.util.Arrays;

public final class Test {
    // Synthetic bank with known descriptors, independent of copyrighted game data.
    static void layout(String format, int width, int firstChannel, int... loader) throws Exception {
        byte[] data = new byte[32768];
        put(data,0x4100,loader);
        if (format.equals("MusyX")) put(data,0x4112,0xfa,0,2);
        for (int i=0;i<2;i++) {
            int p=0x4200+i*width;
            put(data,p+firstChannel,2*width+i,0x42);
            if(format.equals("Game_Freak")) data[p]=1;
        }
        byte[] original=data.clone();
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        crc.update(data);
        String row=String.format("%08x\t%s\t2\t4200\t-\n",crc.getValue(),format);
        SongTables.Catalog catalog=new SongTables.Catalog(new java.io.ByteArrayInputStream(row.getBytes("UTF-8")));
        SongTables table=catalog.lookup(data);
        assert table.count(0x4200)==2 : format;
        byte[] remapped=table.select(0x4200,1);
        assert remapped[0x4200+firstChannel]==2*width+1 : format;
        assert Arrays.equals(data,original);
        data[0x170]++;
        assert catalog.lookup(data).watch().length==0;
    }

    static void testLayouts() throws Exception {
        layout("MusyX",3,1,0xaf,0xc9,0xfc,0xf3,0xcf,0x3f);
        layout("Game_Freak",3,1,0x73,0x23,0x72,0x21,0,0x42,0x19,0,0x19);
        layout("GHX",6,1,0x47,0x48,0x58,2,0,0,0,0,0,0,0,0x42);
        layout("Hirokazu_Tanaka",2,0,0,0x42,0xe6,0x1f,0xcd);
        layout("Konami",2,0,0,0x42,0,0,0x40,0x2a,0xea);
        layout("Hudson_Soft",2,0,0,0x42,9,0x5e,0x23,0x66,0x6b,0x5e,0x23,0x44,0x4d,0xcb,0x1b);
        layout("Ed_Magnin",2,0,0,0x42,0xcb,0x27,0x81,0x4f);
        layout("Aicom",2,0,0xfe,0xff,0x28,0xf2,0xf1,1,0,0x42);
        layout("Atlus",2,0,0xfe,0x41,0x26,0,0x6f,0x19,0x5e,0x23,0x56,0x26);
        layout("Kemco",2,0,0xd6,1,0xcb,0x27,0x21,0,0x42);
        layout("Nova",2,0,0x4f,6,0,0x21,0,0x42);
        layout("HAL_Laboratory",2,0,0xb8,0xc8,0x58,0x16,0,0x21,0,0x42);
        layout("Natsume",2,0);
        layout("Capcom",2,0,0x79,0x3d,0x21,0,0x42);
        layout("Technos_Japan",2,0,0,0x42,0x85,0x6f,0x3e,0,0x8c,0x67,0x5e,0x23,0x56);
        layout("Cube",2,0,0,0x42,0x19,0x2a,0x66,0x6f);
        layout("Sunsoft",2,0,0x87,0x5f,0x16,0,0x21,0,0x42);
        layout("Taito",2,0,0x26,0,0x6f,0x29,0x11,0,0x42);
        layout("Taisuke_Araki",2,0,0,0x42,0xcd,0x2a,0x41,0x21,0x8b,0xd8);
        layout("Kouji_Murata",2,0,0,0,0,0x42,0xce,0,0x67,0x2a,0x66,0x6f);
        layout("Graphic_Research_1",2,0,0,0x6f,0x3e,0,0xce,0x42);
        layout("RARE",8,0,0x69,0x26,0,0x29,0x29,0x29,1,0,0x42);
        layout("Square",6,0,0,0x42,0x5f,0x16,0,0x19,0x2a,0xea,4);
        layout("Kozue_Ishikawa",6,0,0x69,0x60,0x29,9,0x29,1,0xfa,0x41);
        layout("Imagineering",8,0,0xf8,0x41,0,0x11,0,0,0xe,8,0x2a,0x12);
        layout("David_Whittaker",9,1,0x22,5,0x20,0xfc,0x21,0,0x42);
        layout("Mark_Cooksey",10,0,0x6f,0x26,0,0x29,0x54,0x5d,0x29,0x29,0x19,0x11,0,0x42);
        System.out.println("27 synthetic song table layouts passed");
    }
    static void testExplore() throws Exception {
        byte[] data=cartridge(false);
        // Wait for START, switch off pulse DAC, wait for A, then play the tone again.
        put(data,0x150+38,0x3e,0x10,0xe0,0,0xf0,0,0xe6,8,0x20,0xfa,
            0xaf,0xe0,0x12,0xf0,0,0xe6,1,0x20,0xfa,0xc3,0x50,1);
        Playlist list=new Playlist(data,new SongTables.Catalog(new java.io.ByteArrayInputStream(new byte[0])),"APU/0");
        list.discover(true,()->false);
        for(Playlist.Track track:list.tracks) System.out.println(track.label);
        assert list.tracks.size()==1 : "Repeated tone exported as another song";
        Playlist.Track mark;
        try (RomAudio m=(RomAudio)list.open(list.tracks.get(0))) {
            short[] pcm=new short[2048];
            m.read(pcm);
            m.readKeys(pcm,128);
            for (int i=0;i<10;i++) m.read(pcm);
            assert !RomAudio.active(pcm);
            mark=list.tracks.get(0).bookmark(m.bookmark(),"silent");
        }
        try (RomAudio m=(RomAudio)list.open(mark)) {
            short[] pcm=new short[2048];
            m.read(pcm);
            assert !RomAudio.active(pcm);
            m.readKeys(pcm,16);
            m.read(pcm);
            assert RomAudio.active(pcm);
        }
    }
    static void testTable() throws Exception {
        byte[] data = cartridge(false), before = data.clone();
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        crc.update(data);
        String row=String.format("%08x\tHudson_Soft\t2\t-\t-\n",crc.getValue());
        SongTables.Catalog catalog=new SongTables.Catalog(new java.io.ByteArrayInputStream(row.getBytes("UTF-8")));
        LibraryIndex cache=new LibraryIndex();
        String key=cache.find("synthetic",data.length,()->data);
        assert "APU/0".equals(key);
        Playlist list=new Playlist(data,catalog,key);
        list.discover(false,()->false);
        assert list.tracks.size()==2 : list.tracks.size();
        try(AudioSource source=list.open(list.tracks.get(1))) {
            int cycles=0;
            short[] pcm=new short[2048];
            for(int i=0;i<43;i++) { assert source.read(pcm); cycles+=crossings(pcm); }
            System.out.println("Hudson synthetic redirected cycles="+cycles);
            assert cycles>760 && cycles<860;
        }
        assert Arrays.equals(data,before);
        // A second descriptor that points to the same pitch must not appear.
        byte[] duplicate=data.clone();
        duplicate[0x4021]=duplicate[0x4020];
        crc.reset();
        crc.update(duplicate);
        String same=String.format("%08x\tHudson_Soft\t2\t-\t-\n",crc.getValue());
        Playlist repeated=new Playlist(duplicate,new SongTables.Catalog(
            new java.io.ByteArrayInputStream(same.getBytes("UTF-8"))),key);
        repeated.discover(false,()->false);
        assert repeated.tracks.size()==1 : "duplicate table entry";
        data[0x14d]++;
        assert cache.find("bad-header",data.length,()->data)==null;
        byte[] silent=cartridge(true);
        put(silent,0x100,0x18,0xfe);
        assert cache.find("silent",silent.length,()->silent)==null;
        try (java.io.InputStream in=new java.io.FileInputStream("src/main/assets/gb2mid.tsv")) {
            assert new SongTables.Catalog(in).lookup(silent).watch().length==0;
        }
    }
    static byte[] cartridge(boolean color) {
        byte[] rom = new byte[32768];
        put(rom, 0x100, 0xc3,0x50,1);
        if (color) rom[0x143]=(byte)0x80;
        int check=0;
        for(int i=0x134;i<0x14d;i++) check-=rom[i]+1;
        rom[0x14d]=(byte)check;
        // A two-byte music table in ROM bank 1. Channel 1 pitch from selected entry.
        put(rom,0x4000,0x04,0x40,0x0d,0x40);
        put(rom,0x4004,1,0x20,0x40);
        put(rom,0x400d,1,0x21,0x40);
        put(rom,0x4020,1,97);
        put(rom,0x4150,0,0x40,9,0x5e,0x23,0x66,0x6b,0x5e,0x23,0x44,0x4d,0xcb,0x1b);
        put(rom,0x150,0xf3,0x3e,0x80,0xe0,0x26,0x3e,0x77,0xe0,0x24,0x3e,0x11,0xe0,0x25,
            0x3e,0x80,0xe0,0x11,0x3e,0xf0,0xe0,0x12,
            0x21,0,0x40,0x2a,0x66,0x6f,0x23,0x2a,0x66,0x6f,0x7e,0xe0,0x13,
            0x3e,0x87,0xe0,0x14,0x18,0xfe);
        return rom;
    }

    static void testMachine() {
        for(boolean color : new boolean[]{true,false}) {
            byte[] data = cartridge(color);
            assert RomAudio.probe(data,new int[0],()->false)==0;
            try (RomAudio m = new RomAudio(data,44100,new int[]{0x4000})) {
                short[] samples = new short[2048];
                int cycles = 0;
                for(int i=0;i<43;i++) { assert m.read(samples); cycles+=crossings(samples); }
                System.out.println("CGB="+color+" cycles="+cycles+" "+m.status());
                assert cycles>480 && cycles<540;
                assert m.observedOffset()==0x4000;
                m.pause();
                assert !m.read(samples);
                m.resume();
                assert m.read(samples);
                m.setMuted(1);
                for(int i=0;i<8;i++) m.read(samples);
                assert !RomAudio.active(samples);
            }
        }
    }
    private static void put(byte[] rom, int pos, int... code) {
        for (int b : code) rom[pos++] = (byte)b;
    }

    // Original LR35902 program. Init enables the APU, 1B forwards D368
    // through scratch RAM and 1E starts a pulse with ID-dependent pitch.
    static byte[] fixture() {
        byte[] rom = new byte[0x100000];
        put(rom, 0x1f*16384, 0xc3,0x10,0x40);
        put(rom, 0x1f*16384+6, 0xc9);
        put(rom, 0x1f*16384+16, 0x3e,0x80,0xe0,0x26,0x3e,0x77,0xe0,0x24,
            0x3e,0x11,0xe0,0x25,0xc9);
        put(rom, 0x1b*16384+6, 0xfa,0x68,0xd3,0xea,0x00,0xd0,0xc9);
        put(rom, 0x1e*16384+6, 0xfa,0,0xd0,0xb7,0xc8,0xe0,0x13,
            0x3e,0x80,0xe0,0x11,0x3e,0xf0,0xe0,0x12,0x3e,0x87,0xe0,0x14,
            0xaf,0xea,0x68,0xd3,0xc9);
        return rom;
    }

    static int crossings(short[] samples) {
        int n = 0;
        for (int i=2; i<samples.length; i+=2)
            if (samples[i-2] <= 0 && samples[i] > 0) n++;
        return n;
    }

    static int tone(AudioSource source) {
        try(AudioSource player=source) {
            short[] pcm=new short[2048];
            int cycles=0;
            for(int i=0;i<43;i++) { assert player.read(pcm); cycles+=crossings(pcm); }
            assert cycles>32 : player.status();
            return cycles;
        }
    }

    static void testCalls() {
        byte[] rom=cartridge(false);
        put(rom,0x150,0x3e,1,0xcd,0,2,0x18,0xfe);
        // Only the low two bits select a sound; other IDs must be filtered out.
        put(rom,0x200,0xe6,3,0x0f,0x0f,0xe0,0x13,0x3c,0xe0,0x13,0x3c,0xe0,0x13,
            0x3e,0x80,0xe0,0x11,0x3e,0xf0,0xe0,0x12,0x3e,0x87,0xe0,0x14,0xc9);
        byte[] before=rom.clone();
        int start=RomAudio.probe(rom,new int[0],()->false);
        var tracks=CallDriver.discover(rom,start,()->false);
        assert tracks.size()==4 : tracks.size();
        int last=0;
        for(Playlist.Track t:tracks) {
            assert t.hit==0x152;
            int pitch=tone(CallDriver.open(rom,t));
            assert pitch>last;
            last=pitch;
        }
        assert Arrays.equals(before,rom);
        // The selector can also be loaded dynamically from memory.
        put(rom,0x150,0xfa,0x20,0x40,0xcd,0,2,0x18,0xfe);
        var dynamic=CallDriver.discover(rom,start,()->false);
        assert dynamic.size()==4 && dynamic.get(0).hit==0x153;
        put(rom,0x200,0xe6,0);
        assert CallDriver.discover(rom,start,()->false).isEmpty();
        System.out.println("SameBoy call: four distinct IDs, repeated audio rejected");
    }

    static void testAges() {
        byte[] rom=new byte[0x100000];
        put(rom,0x13f,'A','Z','8','P',0xc0);
        put(rom,0x147,0x1b,5);
        for(int i=0x134;i<0x14d;i++) rom[0x14d]-=rom[i]+1;
        int b=0x39*0x4000;
        assert LibraryIndex.direct(rom)==null;
        put(rom,b,0xc3,0x20,0x40,0xc3,0x40,0x40,0xc3,0x60,0x40,0xc3,0x20,0x40);
        // Original synthetic vectors: init requires the bank number, update triggers
        // a square wave once after the play vector has supplied a pitch.
        put(rom,b+0x20,0xfe,0x39,0xc0,0x3e,0x80,0xe0,0x11,0x3e,0xf0,0xe0,0x12,0xc9);
        put(rom,b+0x40,0xfa,0,0xc0,0xa7,0xc0,0x3c,0xea,0,0xc0,0x3e,0x86,0xe0,0x14,0xc9);
        put(rom,b+0x60,0x0f,0x0f,0xe0,0x13,0xc9);
        byte[] before=rom.clone();
        assert "AGES".equals(LibraryIndex.direct(rom));
        Playlist list=new Playlist(rom,null,"AGES");
        assert list.tracks.size()==62 : list.tracks.size();
        assert list.tracks.get(61).id==0x4a;
        int a=tone(list.open(list.tracks.get(0))), c=tone(list.open(list.tracks.get(2)));
        assert c>a*1.25;
        assert Arrays.equals(before,rom);
        rom[0x141]='7'; rom[0x14d]++;
        assert "SEASONS".equals(LibraryIndex.direct(rom));
        Playlist seasons=new Playlist(rom,null,"SEASONS");
        assert seasons.tracks.size()==59;
        assert tone(seasons.open(seasons.tracks.get(0)))==a;
        System.out.println("Oracle synthetic cycles "+a+" / "+c);
    }

    static void testKanto() {
        byte[] rom=new byte[0x100000];
        rom[0x147]=0x13; rom[0x148]=5;
        // Test double for PlayMusic: use A as pitch, C as MBC3 bank.
        put(rom,0x23a1,0xe0,0x13,0x79,0xea,0,0x20,0xc9);
        for(int[] addr:new int[][]{{2,0x5103},{8,0x5879},{31,0x5177}})
            put(rom,(addr[0]-1)*16384+addr[1],0xfa,0,0xc0,0xa7,0xc0,0x3c,0xea,0,0xc0,0x3e,0x80,0xe0,0x11,0x3e,0xf0,0xe0,0x12,
                0x3e,0x86,0xe0,0x14,0xc9);
        java.util.List<Playlist.Track> songs=new java.util.ArrayList<>();
        Kanto.songs(songs);
        assert songs.size()==45 && songs.get(0).id==0xba && songs.get(27).id==0xc3;
        assert !Kanto.matches(rom);
        byte[] original=rom.clone();
        java.util.Set<Integer> ids=new java.util.HashSet<>();
        for(Playlist.Track t:songs) {
            assert ids.add(t.index*256+t.id);
            int measured=tone(new RomAudio(Kanto.build(rom,t),44100,new int[0]));
            // Clearing WRAM and waiting for VBlank take about 83 ms.
            assert Math.abs(measured-0.915*131072/(512-t.id))<5 : measured;
        }
        assert Arrays.equals(original,rom);
        System.out.println("45 synthetic bank/ID selections passed");
    }
    static void testHuge() throws Exception {
        byte[] rom=Arrays.copyOf(cartridge(true),65536);
        rom[0x148]=1; rom[0x14d]--;
        for(int b:new int[]{0,16384}) {
            put(rom,b+0x4400,6,0,0x45,2,0x45,4,0x45,6,0x45,8,0x45,
                0,0x46,0,0x47,0,0x48,0,0,0,0x49);
            put(rom,b+0x4500,2,0,0,0x50,0,0x51,0,0x51,0,0x51);
            put(rom,b+0x4600,0,0x80,0xf0,0,0,0x80);
            for(int n=0;n<64;n++) {
                put(rom,b+0x5000+n*3,90,0,0);
                put(rom,b+0x5100+n*3,90,0,0);
            }
            put(rom,b+0x5000,b==0 ? 24 : 36,0x10,0);
        }
        byte[] original=rom.clone();
        String key=new LibraryIndex().find("uge",rom.length,()->rom);
        assert "HUGE".equals(key) : key;
        byte[] driver=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/assets/huge.bin"));
        Playlist list=new Playlist(rom,new SongTables.Catalog(new java.io.ByteArrayInputStream(new byte[0])),key,driver);
        assert list.tracks.size()==2;
        int a=tone(list.open(list.tracks.get(0))),b=tone(list.open(list.tracks.get(1)));
        System.out.println("hUGE synthetic cycles "+a+" / "+b);
        assert Math.abs(2*a-b)<20;
        assert Arrays.equals(original,rom);
        // 10 rows of 6 ticks at 64 Hz, after the WRAM reset. The second
        // note must be audible by 1.05 s (the previous VBlank clock is late).
        put(rom,0x5000+30,36,0x10,0);
        try(AudioSource player=list.open(list.tracks.get(0))) {
            short[] pcm=new short[882];
            int cycles=0;
            for(int n=0;n<115;n++) {
                player.read(pcm);
                if(n>=105) cycles+=crossings(pcm);
            }
            System.out.println("hUGE after 60 ticks: "+cycles);
            assert cycles>45 && cycles<60;
        }
        assert !Huge.legacy(rom,list.tracks.get(0));
        // A complete player in bank zero and a song in MBC5 bank two.
        byte[] embedded=rom.clone();
        embedded[0x147]=0x19;
        System.arraycopy(driver,0,embedded,0x200,driver.length);
        int[] entry=Huge.routines(embedded);
        assert entry!=null && entry[0]==0x206;
        int originalTone=tone(new RomAudio(Huge.embedded(embedded,list.tracks.get(1),entry),44100,new int[0]));
        System.out.println("In-ROM hUGE cycles "+originalTone);
        assert Math.abs(originalTone-b)<15;
        embedded[entry[1]+8]++;
        assert Huge.routines(embedded)==null;
        list.legacyDriver=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/assets/huge-legacy.bin"));
        put(rom,0x4600,0,0x80,0xf0,0x80,0,0);
        put(rom,0x5000+30,90,0,0);
        assert Huge.legacy(rom,list.tracks.get(0));
        int legacy=tone(list.open(list.tracks.get(0)));
        System.out.println("Legacy hUGE cycles "+legacy);
        assert Math.abs(a-legacy)<15;
        byte[] falsePositive=rom.clone();
        falsePositive[0x4603]=0;
        falsePositive[0x8605]=0;
        assert !Huge.scan(falsePositive,null);
        rom[0x4503]=(byte)0xff; rom[0x8503]=(byte)0xff;
        assert !Huge.scan(rom,null);
    }

    static void words(byte[] data,int pos,int... words) {
        for(int word:words) {
            put(data,pos,word,word>>8,word>>16,word>>24);
            pos+=4;
        }
    }

    static void testRegional() {
        byte[] image=new byte[1048576];
        // Moved entry points and HRAM register. Fail closed if one bank is absent.
        put(image,0x2500,0x47,0xea,0x10,0xc0,0xaf,0xea,0x20,0xc0,0x79,0xea,0x30,0xc0,0xea,0x40,0xc0,
            0x78,0xe5,0xd5,0xc5,0x47);
        put(image,0x2540,0xf0,0xba,0xe0,0xbb,0xfa,0x30,0xc0,0xe0,0xba,0xea,0,0x20,0xfe,2);
        for(int bank:new int[]{2,8,31})
            put(image,bank*16384+0x1000+bank,0x0e,0,0x06,0,0x21,0x10,0xc1,0x09,0x7e,0xa7,0x28,6,0x79,0xfe,4,0x30);
        assert Arrays.equals(Kanto.locate(image),new int[]{0x2500,0xba,0x5002,0x5008,0x501f});
        assert !Kanto.matches(image);
        image[8*16384+0x1008]=0;
        assert Kanto.locate(image)==null;
    }
    static void testCatalog() throws Exception {
        java.util.List<String> rows=java.nio.file.Files.readAllLines(java.nio.file.Paths.get("src/main/assets/gb2mid.tsv"));
        assert rows.size()==3425;
        SongTables.Catalog catalog=new SongTables.Catalog(new java.io.FileInputStream("src/main/assets/gb2mid.tsv"));
        java.util.Set<String> engines=new java.util.HashSet<>(), crcs=new java.util.HashSet<>();
        int profiles=0,tables=0;
        java.util.Set<String> original=new java.util.HashSet<>();
        for(String row:rows) {
            String[] fields=row.split("\t");
            assert fields.length==14;
            assert catalog.contains(Long.parseLong(fields[0],16),fields[1]);
            engines.add(fields[1]); crcs.add(fields[0]);
            if(fields[6].startsWith("Profil")) profiles++;
            if(fields[6].startsWith("Table")) tables++;
            original.add(fields[13]);
        }
        assert engines.size()==138 && crcs.size()==3042;
        System.out.println("Catalog: 3425 indexed records, 3042 CRCs, 138 format labels");
        assert profiles==28 && tables==1563 && original.size()==3041;
        assert LadxTitles.NAMES.length==Ladx.TRACKS+1;
        assert LadxTitles.NAMES[18].equals("Labyrinthe de l’œuf");
        assert LadxTitles.NAMES[19].equals("Château Canulet");
        for(int i=1;i<=97;i++) assert !LadxTitles.NAMES[i].isEmpty();
    }
    static void testTetris() {
        byte[] game=cartridge(false);
        // Stub jump table: reject a nonzero demo flag, get frequency from DFE8.
        put(game,0x7ff0,0xc3,0,0x70,0xc3,0x40,0x70);
        put(game,0x7040,0xf0,0xe4,0xa7,0xc8,0x18,0xfe);
        put(game,0x7000,0xfa,0xe8,0xdf,0xa7,0xc8,0xcb,0x37,0xe0,0x13,
            0xaf,0xea,0xe8,0xdf,0x3e,0x80,0xe0,0x11,0x3e,0xf0,0xe0,0x12,0x3e,0x87,0xe0,0x14,0xc9);
        java.util.List<Playlist.Track> songs=new java.util.ArrayList<>();
        Tetris.songs(songs);
        assert songs.size()==10 && songs.get(0).id==5 && songs.get(2).id==7;
        assert !Tetris.matches(game);
        int last=0;
        for(int i=0;i<3;i++) {
            int pitch=tone(new RomAudio(Tetris.build(game,songs.get(i).id),44100,new int[0]));
            assert pitch>last+25;
            last=pitch;
        }
        System.out.println("Tetris test driver: three distinct pitches");
    }

    static void testMake() throws Exception {
        byte[] game=cartridge(false);
        // Existing synthetic startup reads the word at 4000, skips a channel mask,
        // and plays the pitch at its first channel pointer.
        put(game,0x4000,0,0,0x40,0x40,0x48,0x40,0x50,0x40,0,0);
        put(game,0x4040,1,0x60,0x40);
        put(game,0x4048,0x10,0x61,0x40);
        put(game,0x4050,1,0x62,0x40);
        put(game,0x4060,1,9,97);
        put(game,0x4120,0x21,0,0x40,0xe7,0x21,0x8d,0xda,0x73,0x23,0x72,0x1a);
        for(int i=0x150;i<0x180;i++) if((game[i]&255)==0x21) {game[i+1]=2;break;}
        java.util.zip.CRC32 crc=new java.util.zip.CRC32();
        crc.update(game);
        String row=String.format("%08x\tMake_Software\t2\t-\t-\n",crc.getValue());
        SongTables.Catalog catalog=new SongTables.Catalog(new java.io.ByteArrayInputStream(row.getBytes("UTF-8")));
        assert catalog.lookup(game).count(0x4002)==2;
        Playlist list=new Playlist(game,catalog,"APU/0");
        list.discover(false,()->false);
        assert list.tracks.size()==2;
        assert tone(list.open(list.tracks.get(1)))>760;
        System.out.println("Make Software: music redirected, SFX excluded");
    }

    static void testMaxmod(boolean old) throws Exception {
        byte[] data=new byte[4096];
        int b=1024;
        put(data,b,1,0,2,0,'*','m','a','x','m','o','d','*');
        words(data,b+12,24,128,576);
        words(data,b+24,80,0x1801,64,64,0x021f0000);
        for(int i=0;i<64;i++) data[b+44+i]=(byte)(i<32?208:48);
        for(int n=0;n<2;n++) {
            int p=b+128+448*n,h=old?276:284;
            words(data,p,420,0x1800);
            p+=8;
            if(old) put(data,p,1,1,1,1,58,64,6,125);
            else put(data,p,1,0,1,0,1,0,1,0,58,64,6,0,125,0);
            Arrays.fill(data,p+h-264,p+h-232,(byte)64);
            Arrays.fill(data,p+h-232,p+h-200,(byte)128);
            Arrays.fill(data,p+h-199,p+h,(byte)255);
            words(data,p+h,h+12,h+24,h+36);
            put(data,p+h+12,128,0,0,0,0,0,0,0,1,128);
            put(data,p+h+24,64,0,42,8,0,0,0,64);
            put(data,p+h+36,63,129,51,60+n*12,1);
        }
        byte[] before=data.clone();
        String key=new LibraryIndex().findGba("max.gba",data.length,()->data);
        assert "MAXMOD".equals(key) : key;
        Playlist list=new Playlist(data,null,key);
        assert list.tracks.size()==2;
        int first=tone(list.open(list.tracks.get(0))),second=tone(list.open(list.tracks.get(1)));
        assert Math.abs(2*first-second)<12;
        System.out.println("Maxmod legacy="+old+" cycles "+first+" / "+second);
        assert Arrays.equals(before,data);
        words(data,b+12,-1);
        assert !Maxmod.scan(data,null);
    }

    public static void main(String[] args) throws Exception {
        testCalls();
        testAges();
        testMachine();
        testLayouts();
        testRegional();
        testCatalog();
        testMaxmod(true);
        testMaxmod(false);
        testTetris();
        testMake();
        testKanto();
        testHuge();
        testTable();
        testExplore();
        assert "F0".equals(Ladx.profile("1043fd167d0ed9c4094e3c9d8e757f1e"));
        assert "F1".equals(Ladx.profile("68242187b65166b5f8225b20e2021659"));
        assert Ladx.identify(new byte[4]) == null;
        byte[] rom = fixture(), original = rom.clone();
        assert Ladx.identify(rom) == null;
        LibraryIndex cache = new LibraryIndex();
        int[] reads = {0};
        LibraryIndex.Snapshot source = () -> { reads[0]++; return rom; };
        for(int i=0;i<5;i++) assert cache.find("a",rom.length,source)==null;
        assert cache.find("b",128,source)==null && reads[0]==1;
        cache.invalidate("a");
        assert cache.find("a",rom.length,source)==null && reads[0]==2;
        try { Ladx.open(rom); throw new AssertionError(); }
        catch (IllegalArgumentException expected) {}
        short[] pcm = new short[88200];
        Player p = new Player(Ladx.build(rom));
        try (Player owned = p) {
            for (int id=1; id<=97; id++) {
                p.play(id);
                assert p.read(pcm);
                int measured = crossings(pcm);
                int expected = 131072 / (256-id);
                assert Math.abs(measured-expected)<22 : id+" "+measured+" vs "+expected;
                assert p.status().contains("PCM=true");
                if (id==1 || id==97) System.out.println(p.status()+" cycles="+measured);
            }
            p.setMuted(1);
            assert p.read(pcm) && p.read(pcm);
            for (short s : pcm) assert Math.abs((int)s) < 32;
            p.setMuted(0);
            assert p.read(pcm) && crossings(pcm)>700;
            p.play(1);
            assert p.read(pcm);
            p.pause();
            assert !p.read(pcm) && p.elapsedMs()==1000;
            p.resume();
            assert p.read(pcm) && p.elapsedMs()==2000;
            p.stop();
            assert !p.read(pcm) && p.elapsedMs()==0;
            try { p.play(98); throw new AssertionError(); }
            catch (IllegalArgumentException expected) {}
        }
        p.close();
        try { p.play(1); throw new AssertionError(); }
        catch (IllegalStateException expected) {}
        assert Arrays.equals(rom, original);
        System.out.println("OK synthetic only");
    }
}
