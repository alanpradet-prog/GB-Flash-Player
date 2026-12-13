package music;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

/** Butano embeds mmutil MSL banks in the cartridge. No GBA code is executed. */
final class Maxmod implements AudioSource {
    private static native boolean start(byte[] bank,int rate);
    private static native void render(short[] pcm);
    private static native void release();
    private static native long measure(byte[] bank,int rate,int maxSeconds);
    /** [GB Flash Player] Durées d'un tour déjà mesurées (ms), par banque et morceau. */
    private static final java.util.Map<String,Long> PASS=new java.util.concurrent.ConcurrentHashMap<>();
    private static String passKey(byte[] rom,Playlist.Track t) { return rom.length+":"+t.index+":"+t.id; }
    /**
     * [GB Flash Player] Durée d'un tour (intro + boucle) en ms, ou -1 si inconnue. Mesurée à l'ouverture du morceau
     * (avant la lecture, le moteur n'ayant qu'un état global) ; sinon ici si le moteur est libre.
     */
    static long passMs(byte[] rom,Playlist.Track t) {
        Long ms=PASS.get(passKey(rom,t));
        if(ms!=null) return ms;
        System.loadLibrary("maxmod");
        ByteBuffer bank=ByteBuffer.wrap(rom,t.index,rom.length-t.index).slice().order(ByteOrder.LITTLE_ENDIAN);
        byte[] image=module(bank,t.id,true);
        synchronized(Maxmod.class) {
            long r=measure(image,Player.RATE,900);
            if(r!=-2) PASS.put(passKey(rom,t),r);
            return r>0 ? r : -1;
        }
    }
    private static final byte[] MAGIC={'*','m','a','x','m','o','d','*'};
    private static int u(ByteBuffer b,int p) { return b.get(p)&255; }
    private static int w(ByteBuffer b,int p) { return b.getShort(p)&65535; }
    private static void require(boolean valid) {
        if(!valid) throw new IllegalArgumentException("Banque Maxmod incorrecte");
    }

    static boolean scan(byte[] rom,List<Playlist.Track> tracks) {
        ByteBuffer b=ByteBuffer.wrap(rom).order(ByteOrder.LITTLE_ENDIAN);
        outer: for(int p=0;p<=rom.length-28;p+=4) {
            for(int i=0;i<8;i++) if(rom[p+4+i]!=MAGIC[i]) continue outer;
            ByteBuffer bank=((ByteBuffer)b.duplicate().position(p)).slice().order(ByteOrder.LITTLE_ENDIAN);
            int samples=w(bank,0),songs=w(bank,2);
            if(samples==0 || songs==0 || songs>4096 || 12+4*(songs+samples)>bank.limit()) continue;
            try {
                for(int i=0;i<samples;i++) {
                    int s=object(bank,i,1);
                    int length=bank.getInt(s+8),loop=bank.getInt(s+12);
                    require(length>=0 && length<=bank.getInt(s)-12 && u(bank,s+16)==0);
                    require(loop==-1 || (loop>0 && loop<=length));
                }
            } catch(IllegalArgumentException | IndexOutOfBoundsException invalid) { continue; }
            for(int i=0;i<songs;i++) {
                try {
                    module(bank,i,false);
                    if(tracks==null) return true;
                    tracks.add(new Playlist.Track(i,0,-1,p,0,"Module "+(i+1)));
                } catch(IllegalArgumentException | IndexOutOfBoundsException invalid) { /* skip damaged module */ }
            }
            if(tracks!=null && !tracks.isEmpty()) return true;
        }
        return false;
    }

    private static int object(ByteBuffer b,int i,int type) {
        int p=b.getInt(12+4*i);
        require(p>=12+4*(w(b,0)+w(b,2)) && p<=b.limit()-20 && (p&3)==0);
        require(u(b,p+4)==type && b.getInt(p)>=12 && b.getInt(p)<=b.limit()-p-8);
        return p;
    }

    private static void pattern(ByteBuffer b,int p,int orders) {
        int[] masks=new int[32];
        int rows=u(b,p++)+1;
        while(rows-->0) {
            for(int events=0;;events++) {
                int token=u(b,p++),c=(token&127)-1;
                if(c<0) break;
                require(c<32 && events<64);
                if(token>=128) masks[c]=u(b,p++);
                int mask=masks[c];
                p+=Integer.bitCount(mask&7);
                if((mask&8)!=0) {
                    int fx=u(b,p++),arg=u(b,p++);
                    require(fx<=30 && (fx!=2 || arg<=orders));
                }
            }
        }
    }

    // Normalize devkitPro's byte-sized fields to the portable mixer's 16-bit layout.
    private static byte[] module(ByteBuffer bank,int id,boolean copy) {
        int samples=w(bank,0),pos=object(bank,samples+id,0),size=bank.getInt(pos);
        require(size>=276);
        ByteBuffer b=((ByteBuffer)bank.duplicate().position(pos+8).limit(pos+8+size)).slice().order(ByteOrder.LITTLE_ENDIAN);
        boolean old=u(b,1)!=0;
        int ins=old?u(b,1):w(b,2),smp=old?u(b,2):w(b,4),pats=old?u(b,3):w(b,6);
        int h=old?276:284,repeat=old?u(b,8):w(b,14);
        require(ins>0 && smp>0 && pats>0 && h+4*(ins+smp+pats)<size);
        require((old?u(b,6):w(b,10))>0 && (old?u(b,7):w(b,12))>=16);
        int end=0;
        while(end<200 && u(b,h-200+end)!=255) {
            int order=u(b,h-200+end++);
            require(order==254 || order<pats);
        }
        require(end<200 && repeat<end && u(b,h-200+repeat)<pats);
        for(int i=0;i<ins+smp+pats;i++) {
            int p=b.getInt(h+i*4);
            require(p>=h+4*(ins+smp+pats) && p<size);
            if(i<ins) {
                int map=w(b,p+8);
                if(map>=32768) require((map&32767)<=smp);
                else {
                    require(map>=12 && p+map+240<=size);
                    for(int j=0;j<120;j++) require(u(b,p+map+j*2+1)<=smp);
                }
                int env=p+12;
                for(int bits=u(b,p+5)&7;bits!=0;bits>>=1) if((bits&1)!=0) {
                    int nodes=u(b,env+5),len=u(b,env);
                    require(nodes>0 && len>=8+4*nodes && env+len<=size);
                    env+=len;
                }
            } else if(i<ins+smp) require(w(b,p+10)<samples);
            else pattern(b,p,end);
        }
        if(!copy) return null;
        int offset=16+4*samples;
        for(int i=0;i<samples;i++) {
            int s=object(bank,i,1);
            offset=Math.max(offset,(s+8+bank.getInt(s)+3)&~3);
        }
        int delta=284-h;
        ByteBuffer out=ByteBuffer.allocate(offset+8+size+delta).order(ByteOrder.LITTLE_ENDIAN);
        out.put(bank.array(),bank.arrayOffset(),offset);
        out.putShort(2,(short)1);
        out.putInt(12+4*samples,offset);
        out.position(offset);
        out.put(bank.array(),bank.arrayOffset()+pos,8);
        out.putInt(offset,size+delta);
        if(old) {
            for(int i=0;i<4;i++) out.putShort((short)u(b,i));
            out.put(b.get(4)).put(b.get(5));
            for(int i=6;i<=8;i++) out.putShort((short)u(b,i));
            out.putInt(0);
        }
        out.put(b.array(),b.arrayOffset()+(old?12:0),size-(old?12:0));
        if(old) for(int i=0;i<ins+smp+pats;i++)
            out.putInt(offset+8+284+i*4,b.getInt(h+i*4)+delta);
        return out.array();
    }

    private boolean closed,paused,heard;
    private long frames;
    Maxmod(byte[] rom,Playlist.Track t) {
        System.loadLibrary("maxmod");
        ByteBuffer bank=ByteBuffer.wrap(rom,t.index,rom.length-t.index).slice().order(ByteOrder.LITTLE_ENDIAN);
        byte[] image=module(bank,t.id,true);
        synchronized(Maxmod.class) {
            if(!PASS.containsKey(passKey(rom,t))) { long r=measure(image,Player.RATE,900); if(r!=-2) PASS.put(passKey(rom,t),r); }
            if(!start(image,Player.RATE)) throw new IllegalStateException("Maxmod indisponible");
        }
    }
    public boolean read(short[] pcm) {
        synchronized(Maxmod.class) {
            if(closed || pcm.length<2 || pcm.length>4096 || pcm.length%2!=0) throw new IllegalStateException("PCM");
            if(paused) return false;
            render(pcm);
            frames+=pcm.length/2;
            heard|=RomAudio.active(pcm);
            return true;
        }
    }
    public void pause() { paused=true; }
    public void resume() { paused=false; }
    public void setMuted(int mask) {}
    public long elapsedMs() { return frames*1000/Player.RATE; }
    public String status() { return "Maxmod · PCM="+heard+" ms="+elapsedMs()+" state="+(closed?"closed":paused?"paused":"playing"); }
    public void close() {
        synchronized(Maxmod.class) { if(!closed) release(); closed=true; }
    }
}
