package music;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

/**
 * GB2MID (GPLv3), snapshot 4c5909b. See catalog.py and the corresponding
 * GBMLIB drivers for signatures, bank numbering and table layouts.
 * Only redirect an entry actually read by the emulated game.
 */
public final class SongTables {
    private static final int BANK = 16384;
    public static final class Catalog {
        private final Map<Long,List<String[]>> rows = new HashMap<>();
        public Catalog(InputStream stream) throws IOException {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String[] row = line.split("\t");
                    rows.computeIfAbsent(Long.parseLong(row[0],16), k -> new ArrayList<>()).add(row);
                }
            }
        }
        boolean contains(long crc,String format) {
            List<String[]> hits=rows.get(crc);
            if(hits!=null) for(String[] row:hits) if(row[1].equals(format)) return true;
            return false;
        }
        public SongTables lookup(byte[] rom) {
            CRC32 crc = new CRC32();
            crc.update(rom);
            SongTables result = new SongTables(rom);
            List<String[]> matches = rows.get(crc.getValue());
            if (matches != null) for (String[] row : matches) {
                result.formats.add(row[1]);
                for (String number : row[2].split(",")) {
                    int bank = hex(number) - 1;
                    if (bank >= 0 && bank < rom.length / BANK) result.scan(row, bank * BANK);
                }
            }
            return result;
        }
    }

    private static final class Table {
        final List<Integer> positions = new ArrayList<>();
        final List<Integer> sizes = new ArrayList<>();
        void add(int p, int size) { positions.add(p); sizes.add(size); }
    }

    private final byte[] rom;
    private final Set<String> formats = new LinkedHashSet<>();
    private final Map<Integer,Table> entries = new LinkedHashMap<>();
    private SongTables(byte[] rom) { this.rom = rom; }
    public boolean recognized() { return !formats.isEmpty(); }
    public String format() { return formats.isEmpty() ? "hors catalogue" : String.join(", ", formats); }
    public int[] watch() { return entries.keySet().stream().mapToInt(i -> i).toArray(); }
    public int count(int hit) {
        Table t = entries.get(hit);
        return t == null ? 0 : t.positions.size();
    }
    public int current(int hit) { return entries.get(hit).positions.indexOf(hit); }
    public byte[] select(int hit, int index) {
        Table t = entries.get(hit);
        if (t == null) throw new IllegalArgumentException("Table non observée");
        int source = t.positions.get(index), size = t.sizes.get(index);
        if ((hit % BANK) + size > BANK) throw new IllegalArgumentException("Fin de banque");
        byte[] copy = rom.clone();
        System.arraycopy(rom, source, copy, hit, size);
        return copy;
    }
    private void register(Table t) {
        if (t.positions.size() < 2) return;
        for (int p : t.positions) entries.putIfAbsent(p,t);
    }

    private static int hex(String s) {
        try { return Integer.parseInt(s,16); }
        catch (NumberFormatException ignored) { return -1; }
    }
    private int u(int i) { return rom[i] & 255; }
    private int word(int p) { return u(p) | u(p+1)<<8; }
    private int address(int base, int ptr) {
        int relative = ptr - (base == 0 ? 0 : BANK);
        return relative >= 0 && relative < BANK ? base + relative : -1;
    }
    private int find(int base, int... signature) {
        outer: for (int i=base; i<=base+BANK-signature.length; i++) {
            for (int j=0; j<signature.length; j++) if (u(i+j)!=signature[j]) continue outer;
            return i;
        }
        return -1;
    }
    private void pointers(int base, int start, boolean big, boolean adjacent) {
        if (start < base || start+4 > base+BANK) return;
        int end = Math.min(base+BANK, start+512);
        if (adjacent) end = Math.min(end, address(base,word(start)));
        if (big) {
            if (start < base+5) return;
            end = Math.min(end,start+2*u(start-5));
        }
        Table t = new Table();
        Set<Integer> targets = new HashSet<>();
        for (int p=start; p+1<end; p+=2) {
            int ptr = big ? (u(p)<<8 | u(p+1)) : word(p);
            if (ptr==0 && (p==start || adjacent || big)) continue;
            int dest = address(base,ptr);
            if (dest < base || dest == p || (base == 0 && ptr < 0x150)) break;
            if (dest > start) end = Math.min(end,dest);
            if (big && u(dest)!=0) continue;
            if (targets.add(dest)) t.add(p,2);
        }
        register(t);
    }
    private void locate(int base, int delta, int... signature) {
        int p = find(base,signature);
        if (p>=0 && p+delta>=base && p+delta+1<base+BANK)
            pointers(base,address(base,word(p+delta)),false,false);
    }

    // Fixed-size channel descriptors. Stop at the first stream or invalid pointer.
    private void records(int base, int delta, int skip, int width, int channel, int... signature) {
        int p=find(base,signature);
        if(p<0 || p+delta<base || p+delta+2>base+BANK) return;
        int start=address(base,word(p+delta));
        if(start<base) return;
        start+=skip;
        Table t=new Table();
        int limit=Math.min(base+BANK,start+width*128);
        for(int i=start;i+width<=limit;i+=width) {
            int target=address(base,word(i+channel));
            if(target<base || target==i) break;
            if(target>start) limit=Math.min(limit,target);
            if(i+width<=limit) t.add(i,width);
        }
        register(t);
    }

    // GB2MID GBMLIB/MAKE.C, MakeMagicBytesGB. Index zero is reserved.
    // Ignore sound effects (upper mask bits) and reject out-of-bank sequences.
    private void makeSoftware(int b) {
        int magic=find(b,0x73,0x23,0x72,0x1a);
        int start=magic>=b+6 ? address(b,word(magic-6)) : -1;
        if(start<0 && word(b)==0x4040) start=b;
        if(start<0) return;
        Table table=new Table();
        Set<Integer> unique=new HashSet<>();
        int end=b+BANK;
        for(int p=start+2;p+1<end && p<=start+510;p+=2) {
            int header=address(b,word(p));
            if(header<=b) break;
            if(header>p) end=Math.min(end,header);
            int mask=u(header);
            if(mask==0 || mask>15 || !unique.add(header)) continue;
            int channels=Integer.bitCount(mask);
            if(header+2*channels>=b+BANK) continue;
            boolean valid=true;
            for(int j=0;j<channels;j++)
                if(address(b,word(header+1+2*j))<0) valid=false;
            if(valid) table.add(p,2);
        }
        register(table);
    }

    private void scan(String[] row, int b) {
        int override = hex(row[4]);
        switch(row[1]) {
            case "Make_Software": makeSoftware(b); break;
            case "MusyX": {
                int p=find(b,0xaf,0xc9,0xfc,0xf3,0xcf,0x3f);
                if(p<0 || p+21>b+BANK) break;
                int project=p+6, table=project+word(project+12), n=u(project+14);
                if(table+3*n>b+BANK) break;
                Table t=new Table();
                for(int i=table; i<table+3*n; i+=3)
                    if(b+u(i)*BANK<rom.length && word(i+1)<0x8000) t.add(i,3);
                register(t);
                break;
            }
            case "Cube": locate(b,-2,0x19,0x2a,0x66,0x6f); break;
            case "Sunsoft": {
                locate(b,5,0x87,0x5f,0x16,0,0x21);
                int p=find(b,0x6d,7,0x6e,7,0x6f,7);
                if (p>=0) pointers(b,p+6,false,false);
                break;
            }
            case "Taito":
                if(override>=0) pointers(b,address(b,override),false,false);
                else locate(b,5,0x26,0,0x6f,0x29,0x11);
                break;
            case "Ed_Magnin":
                if(override>=0) pointers(b,address(b,override),false,false);
                else locate(b,-2,0xcb,0x27,0x81,0x4f);
                break;
            case "Taisuke_Araki":
                locate(b,-2,0xcd,0x2a,0x41,0x21,0x8b,0xd8);
                locate(b,-2,0xcd,0x73,0x41,0x21,0xc8,0xd8);
                locate(b,-2,0xcb,0x27,0x5f,0x16,0,0x19);
                break;
            case "Kouji_Murata":
                for(int op : new int[]{0x2a,0xf1}) {
                    int p=op==0x2a ? find(b,0xce,0,0x67,0x2a,0x66,0x6f)
                                   : find(b,0xce,0,0x67,0xf1,0x2a,0x66,0x6f);
                    if(p>=b+4) pointers(b,address(b,u(p-4)+256*u(p-1)),false,false);
                }
                break;
            case "Graphic_Research_1": {
                int p=find(b,0x6f,0x3e,0,0xce);
                if(p>b && p+4<b+BANK) pointers(b,address(b,u(p-1)+256*u(p+4)),false,true);
                break;
            }
            case "Mark_Cooksey":
                records(b,10,0,10,0,0x6f,0x26,0,0x29,0x54,0x5d,0x29,0x29,0x19,0x11);
                break;
            case "David_Whittaker":
                records(b,5,0,9,1,0x22,5,0x20,0xfc,0x21);
                break;
            case "Imagineering":
                records(b,-6,8,8,0,0x0e,8,0x2a,0x12);
                break;
            case "Kozue_Ishikawa":
                records(b,6,6,6,0,0x69,0x60,0x29,9,0x29,1);
                records(b,6,8,8,0,0x69,0x60,0x29,0x29,0x29,1);
                break;
            case "RARE":
                records(b,7,0,8,0,0x69,0x26,0,0x29,0x29,0x29,1);
                break;
            case "Square":
                records(b,-2,0,6,0,0x19,0x11,2,0xce,0xcd,0x53,0x40,0x11,0x22,0xce,0xcd,0x53,0x40);
                records(b,-2,0,6,0,0x5f,0x16,0,0x19,0x2a,0xea,4);
                records(b,-2,0,8,0,0x5f,0x16,0,0x19,0x2a,0xea,9);
                break;
            case "Hudson_Soft": {
                int p = find(b,9,0x5e,0x23,0x66,0x6b,0x5e,0x23,0x44,0x4d,0xcb,0x1b);
                if (p>=b+2) pointers(b,address(b,word(p-2)),false,true);
                break;
            }
            case "Natsume": pointers(b,address(b,hex(row[3])),false,true); break;
            case "Hirokazu_Tanaka":
                for(int mask : new int[]{31,63,127}) {
                    int p=find(b,0xe6,mask,0xcd);
                    if (p>=b+3) pointers(b,address(b,word(p-(u(p-1)==0x78?3:2))),false,false);
                }
                locate(b,5,0xc3,0x78,0x77,0x47,0x21);
                locate(b,6,0xe0,0x25,0xfa,0xdc,0xce,0x21);
                locate(b,6,0xe0,0x25,0xfa,0x1c,0xa6,0x21);
                break;
            case "Konami":
                for(int hi : new int[]{0x40,0x48,0x55,0x49}) locate(b,-4,hi,0x2a,0xea);
                locate(b,-4,0x40,0x7e,0xea);
                locate(b,-4,0x16,0,0x19,0x5e,0x23);
                locate(b,-4,0xcf,0x2a,0xea);
                for(int lo : new int[]{0x81,0x8b}) locate(b,-4,0xcd,lo,0x4c,0x2a);
                locate(b,-4,0xcd,3,0x4d,0x2a);
                break;
            case "Capcom": {
                locate(b,3,0x79,0x3d,0x21);
                int p=find(b,0x7c,0x65,0x6f,0xb4,0xc8);
                if (p>=b+5) pointers(b,address(b,word(p-5)),true,false);
                break;
            }
            case "Technos_Japan":
                locate(b,-2,0x85,0x6f,0x3e,0,0x8c,0x67,0x5e,0x23,0x56);
                locate(b,9,0xcd,0xdd,0x5f,0xc3,0xc1,0x5f,0x3d,0x87,0x21);
                break;
            case "Atlus": {
                int p=find(b,0x26,0,0x6f,0x19,0x5e,0x23,0x56,0x26);
                if(p>=b+2) pointers(b,address(b,word(p-2)+2),false,false);
                break;
            }
            case "Aicom":
            case "Kemco":
            case "Nova":
                if(override>=0) pointers(b,address(b,override),false,false);
                else if(row[1].equals("Aicom")) {
                    locate(b,6,0xfe,0xff,0x28,0xf2,0xf1,1);
                    locate(b,6,0x1e,0xd6,0x80,0x28,0x19,0x21);
                    locate(b,5,0xea,0x22,0xd2,0xf1,1);
                } else if(row[1].equals("Kemco")) {
                    locate(b,5,0xd6,1,0xcb,0x27,0x21);
                    locate(b,6,0xcb,0x27,0x4f,6,0,0x21);
                    locate(b,5,0x87,0x4f,6,0,0x21);
                } else locate(b,4,0x4f,6,0,0x21);
                break;
            case "HAL_Laboratory":
                locate(b,6,0xb8,0xc8,0x58,0x16,0,0x21);
                locate(b,-2,0x19,0x19,0x2a,0x5f);
                locate(b,5,0xc9,0x58,0x16,0,0x21);
                break;
            case "Game_Freak": gameFreak(b); break;
            case "GHX": {
                int p=find(b,0x47,0x48,0x58);
                if(p<0 || p+12>b+BANK) break;
                int start=address(b,word(p+10)), n=u(p+3);
                if(start<b || start+6*n>b+BANK) break;
                Table t=new Table();
                for(int i=start;i<start+6*n;i+=6)
                    if(u(i)<127 && address(b,word(i+1))>=0) t.add(i,6);
                register(t);
                break;
            }
        }
    }

    private void gameFreak(int b) {
        int p=find(b,0x73,0x23,0x72,0x21);
        if(p>=0 && p+8<b+BANK && u(p+6)==0x19) {
            int start=address(b,word(p+4));
            if (start<b) return;
            int width=u(p+8)==0x19?3:2;
            Table t=new Table();
            for(int i=start; i+width<=b+BANK && i<start+103*width; i+=width) {
                int bank=width==3?u(i)*BANK:b;
                int header=address(bank,word(i+width-2));
                if(bank>=rom.length || header<0 || word(i+width-2)<BANK) break;
                if((u(header)&0x3f)<4) t.add(i,width);
            }
            register(t);
            return;
        }
        int first=find(b,255,255,255);
        if(first<0 || first+6>b+BANK) return;
        int limit=address(b,word(first+4));
        Table t=new Table();
        for(int i=first+3; i+3<=limit;) {
            int size=3*((u(i)>>6)+1);
            if(i+size>limit || (u(i)&0x3f)>7) break;
            boolean music=true;
            for(int j=i;j<i+size;j+=3)
                if((u(j)&0x3f)>=4 || address(b,word(j+1))<0) music=false;
            if(music) t.add(i,size);
            i+=size;
        }
        register(t);
    }
}
