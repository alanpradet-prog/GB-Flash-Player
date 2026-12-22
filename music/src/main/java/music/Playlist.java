package music;

import java.util.*;
import java.util.function.BooleanSupplier;

/** An emulated sequence is not a game song ID. Store only the replay position and input route. */
public final class Playlist {
    public static final class Track {
        public final int id, block, hit, index, inputEnd;
        public final String label;
        private byte[] state;
        public Track bookmark(byte[] snapshot, String name) {
            Track t = new Track(0,0,hit,index,0,name);
            t.state = snapshot;
            return t;
        }
        public Track(int id, int block, int hit, int index, int inputEnd, String label) {
            this.id=id; this.block=block; this.hit=hit; this.index=index;
            this.inputEnd=inputEnd; this.label=label;
        }
        public boolean isBookmark() { return state!=null; }
        public int keys(int block) { return block<inputEnd ? RomAudio.keys(block) : 0; }
    }
    private final byte[] rom;
    private final SongTables tables;
    private final int start;
    public final String profile;
    public final boolean ladx, generic, gba;
    private final byte[] driver;
    private final boolean tetris,maxmod,oracle,gbt;
    private int[] hugeRoutines;
    private boolean huge;   // [GB Flash Player] profil hUGEDriver (GB Studio)
    public byte[] legacyDriver;
    public volatile int hugeMode;
    private final List<int[]> prints=new ArrayList<>();
    public final List<Track> tracks = new ArrayList<>();
    private final Set<Integer> seen = new HashSet<>();

    public Playlist(byte[] rom, SongTables.Catalog catalog, String recognition) {
        this(rom,catalog,recognition,null);
    }
    public Playlist(byte[] rom, SongTables.Catalog catalog, String recognition,byte[] driver) {
        this.driver=driver;
        this.rom=rom;
        gbt="GBT".equals(recognition);
        generic=recognition.startsWith("APU/");
        maxmod="MAXMOD".equals(recognition);
        tetris="TETRIS".equals(recognition);
        oracle="AGES".equals(recognition) || "SEASONS".equals(recognition);
        gba=maxmod || "MP2K".equals(recognition);
        String version=gba ? null : Ladx.identify(rom);
        ladx=version!=null;
        tables=generic ? catalog.lookup(rom) : null;
        if(maxmod) {
            start=0;
            profile="Maxmod · MSL";
            if(!Maxmod.scan(rom,tracks)) throw new IllegalArgumentException("Banque Maxmod introuvable");
        } else if(oracle && recognition.equals(Oracles.identify(rom))) {
            start=0;
            profile="Oracle of "+("AGES".equals(recognition) ? "Ages" : "Seasons")+" · SameBoy";
            Oracles.songs(recognition,tracks);
        } else if(gbt && Gbt.matches(rom)) {
            start=0;
            profile="GBT Player · SameBoy";
            Gbt.songs(rom,tracks);
        } else if(tetris) {
            if(!Tetris.matches(rom)) throw new IllegalArgumentException("Révision de Tetris inconnue");
            start=0;
            profile="Tetris · SameBoy";
            Tetris.songs(tracks);
        } else if(gba) {
            // [GB Flash Player] MP2K : lu par libgbfpgba de l'appli (GbaNative), pas par ce module
            throw new IllegalArgumentException("MP2K : moteur GBA de l'appli");
        } else if (ladx) {
            profile="LADX "+version+" · GBS/libgme";
            start=0;
            for(int i=1;i<=Ladx.TRACKS;i++) tracks.add(new Track(i,0,-1,-1,0,LadxTitles.NAMES[i]));
        } else if("KANTO".equals(recognition) && Kanto.matches(rom)) {
            start=0;
            profile="Game Freak · Pokémon Red/Blue · SameBoy";
            Kanto.songs(tracks);
        } else if("HUGE".equals(recognition) && driver!=null && Huge.scan(rom,tracks)) {
            start=0;
            hugeRoutines=Huge.routines(rom);
            huge=true;
            profile="hUGEDriver · SameBoy";
        } else {
            if(!LibraryIndex.validHeader(rom) || !recognition.startsWith("APU/"))
                throw new IllegalArgumentException("ROM modifiée, réimporter le jeu");
            start=Integer.parseInt(recognition.substring(4));
            profile="SameBoy · GB2MID = "+tables.format()+" · "+tables.watch().length+" entrées surveillées";
            tracks.add(new Track(0,start,-1,-1,start+9,"Audio du démarrage"));
        }
    }

    // Compare 3 s of audio from the first sustained signal. Crossing counts tolerate
    // phase changes and tiny differences in emulator timing between two launches.
    private void audition(Track t, BooleanSupplier cancel) {
        byte[] image=t.hit<0 ? rom : tables.select(t.hit,t.index);
        try(RomAudio stream=new RomAudio(image,8192,t.hit<0 ? new int[0] : new int[]{t.hit})) {
            int[] print=new int[12];
            short[] pcm=new short[1024];
            int active=0,blocks=0;
            for(int b=0;b<t.block+96 && blocks<48;b++) {
                if(cancel.getAsBoolean()) throw new java.util.concurrent.CancellationException();
                stream.readKeys(pcm,t.keys(b));
                if(b<t.block) continue;
                if(RomAudio.active(pcm)) active++;
                if(active==0) continue;
                for(int i=2;i<pcm.length;i++)
                    if(pcm[i-2]<=0 && pcm[i]>0) print[blocks/4]++;
                blocks++;
            }
            if(active<9 || (t.hit>=0 && stream.observedOffset()!=t.hit)) return;
            for(int[] other:prints) {
                int difference=0,total=0;
                for(int i=0;i<print.length;i++) {
                    difference+=Math.abs(other[i]-print[i]);
                    total+=Math.max(other[i],print[i]);
                }
                if(difference<=Math.max(48,total/10)) return;
            }
            prints.add(print);
            if(!t.label.isEmpty() && t!=tracks.get(0)) tracks.add(t);
        }
    }

    private void addTable(int hit, int block, int inputEnd, BooleanSupplier cancel) {
        int count=tables.count(hit);
        if(count==0 || !seen.add(hit)) return;
        // The game can play its intro before consulting the table. Also compare
        // against the unmodified ROM at this exact position on the same input route.
        if(block!=start || inputEnd!=start+9)
            audition(new Track(0,block,-1,-1,inputEnd,""),cancel);
        for(int i=0;i<count && i<64;i++) {
            if(i==tables.current(hit)) continue;
            audition(new Track(0,block,hit,i,inputEnd,"Extrait "+(tracks.size()+1)),cancel);
        }
    }

    // First pass: verify that the game actually dereferences a catalogued music table.
    // Extended search: replay with Start/A, finding audio onsets after sustained gaps.
    public void discover(boolean extended, BooleanSupplier cancel) {
        if(!generic) return;
        int[] watch=tables.watch();
        if(!extended && watch.length==0) return;
        if(prints.isEmpty()) audition(tracks.get(0),cancel);
        try(RomAudio stream=new RomAudio(rom,8192,watch)) {
            short[] pcm=new short[1024];
            int gap=32, onset=-1, hits=0, inputEnd=extended ? 384 : start+9;
            boolean make=tables.format().contains("Make_Software");
            int limit=extended ? 16*90 : make ? 16*24 : start+48;
            int tableBlock=-1;
            for(int b=0;b<limit;b++) {
                if(cancel.getAsBoolean()) throw new java.util.concurrent.CancellationException();
                // Some games play only a logo sound before the first Start input.
                if(make && tableBlock<0 && b==160) inputEnd=384;
                stream.readKeys(pcm,b<inputEnd ? RomAudio.keys(b) : 0);
                int hit=stream.observedOffset();
                if(hit>=0 && tableBlock<0) tableBlock=b;
                if(RomAudio.active(pcm)) {
                    if(gap>=12) { onset=b; hits=0; }
                    gap=0;
                    hits++;
                    if(hits==9 && extended && onset>start+16) {
                        audition(new Track(0,onset,-1,-1,inputEnd,
                            String.format("Séquence · %02d:%02d",onset/960,(onset/16)%60)),cancel);
                    }
                    if(hit>=0 && hits>=9 && b-tableBlock<48) {
                        addTable(hit,tableBlock,inputEnd,cancel);
                        if(!extended) return;
                    }
                } else gap++;
            }
        }
    }
    private boolean useLegacy(Track t) {
        return legacyDriver!=null && (hugeMode==1 || (hugeMode==0 && Huge.legacy(rom,t)));
    }
    public String layout(Track t) {
        if(hugeMode==0 && hugeRoutines!=null)
            return String.format("Pilote ROM · init %04X · tick %04X · ",hugeRoutines[0],hugeRoutines[1])+Huge.summary(rom,t);
        return (useLegacy(t) ? "4/4/8" : "6/6/6")+" · "+Huge.summary(rom,t);
    }
    public int tempo(Track t) { return rom[(t.index-1)*16384+t.id]&255; }
    /**
     * [GB Flash Player] Durée d'un tour du morceau (intro + boucle) en secondes, ou -1 si inconnue.
     * hUGEDriver (GB Studio), avec les règles du pilote réellement utilisé : pilote du jeu (Auto, format reconnu
     * par Huge.legacy), Ancien ou Récent. Maxmod (homebrews GBA) : séquenceur du moteur, voir Maxmod.passMs.
     * GBT Player (Sanctuary DX) : lignes et effets du pilote, voir GbtDriver.passSeconds.
     */
    public double passSeconds(Track t) {
        if(gbt) return GbtDriver.passSeconds(rom,t);
        if(maxmod) { long ms=Maxmod.passMs(rom,t); return ms>0 ? ms/1000.0 : -1; }
        if(!huge) return -1;
        boolean legacy=hugeMode==0 && hugeRoutines!=null ? Huge.legacy(rom,t) : useLegacy(t);
        long ticks=Huge.passTicks(rom,t,legacy);
        return ticks>0 ? ticks/64.0 : -1;
    }
    public AudioSource open(Track t) {
        if(ladx) {
            Player p=Ladx.open(rom);
            try { p.play(t.id); return p; }
            catch(RuntimeException e) { p.close(); throw e; }
        }
        if(maxmod) return new Maxmod(rom,t);
        if(oracle) return new RomAudio(Oracles.build(rom,t.id),Player.RATE,new int[0]);
        if(gbt) {
            // Validate the bank/address pair even for a cached or renamed track.
            for(Track song:tracks) if(song.index==t.index && song.id==t.id)
                return new RomAudio(Gbt.build(rom,song),Player.RATE,new int[0]);
            throw new IllegalArgumentException("Invalid GBT track");
        }
        if(tetris) return new RomAudio(Tetris.build(rom,t.id),Player.RATE,new int[0]);
        if(hugeMode==0 && hugeRoutines!=null)
            return new RomAudio(Huge.embedded(rom,t,hugeRoutines),Player.RATE,new int[0]);
        if(!generic) {
            byte[] image=driver==null ? Kanto.build(rom,t) : Huge.build(rom,useLegacy(t) ? legacyDriver : driver,t);
            return new RomAudio(image,Player.RATE,new int[0]);
        }
        byte[] source=t.hit<0 ? rom : tables.select(t.hit,t.index);
        RomAudio player=new RomAudio(source,Player.RATE,t.hit<0 ? new int[0] : new int[]{t.hit});
        try {
            if(t.state!=null) player.resumeFrom(t.state);
            return player;
        } catch(RuntimeException e) { player.close(); throw e; }
    }
}
