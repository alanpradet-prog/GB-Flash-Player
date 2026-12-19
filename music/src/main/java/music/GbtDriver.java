package music;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * Locates the ROM's own GBT Player. Reference layouts: AntonioND/gbt-player,
 * v1.2.1 / v2.1.1 rgbds_example and 130e486 gb/{legacy_gbdk,rgbds} (mod2gbt).
 * No external music, driver code or per-title addresses.
 */
public final class GbtDriver {
    private static final int BANK=0x4000;
    private final int play,loop,update,width,speed;
    private final boolean stack,timer,fixedRows;

    private GbtDriver(int play,int loop,int update,int width,boolean stack,int timerSpeed,boolean fixedRows) {
        this.fixedRows=fixedRows;
        this.play=play;
        this.loop=loop;
        this.update=update;
        this.width=width;
        this.stack=stack;
        timer=timerSpeed>0;
        speed=timer ? timerSpeed : 6; // standard MOD tempo if the caller supplies it dynamically
    }

    private static int word(byte[] r,int p) {
        return (r[p]&255) | ((r[p+1]&255)<<8);
    }

    private static boolean at(byte[] r,int p,int... bytes) {
        if(p<0 || p>r.length-bytes.length) return false;
        for(int i=0;i<bytes.length;i++)
            if(bytes[i]>=0 && (r[p+i]&255)!=(bytes[i]&255)) return false;
        return true;
    }

    // Match play, loop and update against the SAME WRAM variables. The SDCC
    // stack entry precedes the v2 register entry and wraps the update call.
    static GbtDriver detect(byte[] r) {
        if(r.length<BANK) return null;
        for(int p=0x150;p<BANK-40;p++) {
            if(r[p]!=0x21) continue;
            int ram=word(r,p+1)-1;
            if(ram<0xc000 || ram>0xdf80) continue;
            int w;
            if(at(r,p+3,0x72,0x23,0x73,0x79,0xea,-1,-1,0x78,0xea) &&
                word(r,p+8)==ram+3 && word(r,p+12)==ram+4) w=2;
            else if(at(r,p+3,0x73,0x23,0x72,0xea,-1,-1,0x79,0xea) && word(r,p+11)==ram+3) {
                w=word(r,p+7)==ram+4 ? 3 : 4;
                if(w==4 && !(word(r,p+7)==ram+5 && at(r,p+13,0x78,0xea) && word(r,p+15)==ram+4)) continue;
            } else continue;
            int init=p+(w==2 ? 14 : w==3 ? 13 : 17);
            boolean fixed=w==2 && at(r,init,0x3e,1,0xea,ram,ram>>8,0xaf,0xea);
            if(!fixed && (!at(r,init,0x3e,0,0xcd,-1,-1,0xaf,0xea) || word(r,init+3)>=BANK)) continue;
            boolean stack=w==2 && (fixed ? at(r,p-9,0xc5,0xf3,0xe8,4,0xd1,0xc1,0xe8,0xf8,0xfb)
                : at(r,p-10,0xc5,0xf8,4,0x5e,0x23,0x56,0x23,0x4e,0x23,0x46));
            int play=stack ? p-(fixed ? 9 : 10) : p;
            int extra=w==4 ? 1 : 0;
            int loopFlag=ram+(fixed ? 13 : 17+extra);
            int loop=-1;
            for(int q=p+32;q<Math.min(p+512,BANK-20);q++) {
                if(r[q]==(byte)0xea && word(r,q+1)==loopFlag && r[q+3]==(byte)0xc9) {
                    if(!stack || at(r,q-3,0xf8,2,0x7e)) loop=stack ? q-3 : q;
                }
                if(loop<0 || r[q]!=(byte)0xfa || word(r,q+1)!=ram) continue;
                int counter=q+(fixed && stack ? 6 : 5);
                if(!at(r,q+3,0xb7,fixed && stack ? 0x28 : 0xc8) ||
                    !at(r,counter,0x21,-1,-1,0xfa,-1,-1,0x46,4,0x70,0xb8,fixed ? (stack ? 0x20 : 0xc0) : 0x28) ||
                    word(r,counter+1)!=loopFlag+1 || word(r,counter+4)!=ram+4+extra) continue;
                if(stack && !(fixed ? r[q-1]==(byte)0xc5 : at(r,q-6,0xc5,0xcd,q,q>>8,0xc1,0xc9))) continue;
                int update=stack ? q-(fixed ? 1 : 6) : q;
                int speed=0;
                // GB Studio pushes speed, bank and pointer in its timer ISR.
                if(stack) for(int i=0;i<BANK-16;i++) {
                    if(r[i]==0x26 && at(r,i+2,0xe5,0x33,0xf5,0x33,0xc5,0xcd,play,play>>8,0xe8,4)) {
                        speed=r[i+1]&255;
                        break;
                    }
                }
                return new GbtDriver(play,loop,update,w,stack,speed,fixed);
            }
        }
        return null;
    }

    public static boolean supported(byte[] fixedBank) { return detect(fixedBank)!=null; }

    private int pattern(byte[] r,int pos) {
        int bank=width==2 ? pos/BANK : width==3 ? r[pos]&255 : word(r,pos);
        int addr=word(r,pos+width-2);
        if(bank<=0 || bank>=r.length/BANK || addr<BANK || addr>2*BANK-256) return -1;
        return (bank-1)*BANK+addr;
    }

    // Each pattern has 64 rows of four variable-length commands. Reject
    // truncated rows, invalid notes and pointers crossing a bank boundary.
    private int patternEnd(byte[] r,int pos) {
        int limit=(pos/BANK+1)*BANK;
        boolean note=false;
        if(fixedRows) {
            if(pos+512>limit) return -1;
            for(int i=0;i<256;i++,pos+=2) {
                int op=r[pos]&255;
                if(op>=128) {
                    if((i&3)!=3 && (r[pos+1]&127)>=72) return -1;
                    note=true;
                } else if(op>7) return -1;
            }
            return note ? pos : 0;
        }
        for(int i=0;i<256;i++) {
            if(pos>=limit) return -1;
            int op=r[pos++]&255;
            if((op&128)!=0) {
                // Channel 4 uses a noise instrument, not a pitched note.
                if(((i&3)!=3 && (op&127)>=72) || pos>=limit) return -1;
                note=true;
                if(r[pos++]<0) pos++;
            } else if((op&64)!=0) pos++;
            else if(op!=0 && (op&0xf0)!=0x20) return -1;
        }
        return pos>limit ? -1 : note ? pos : 0;
    }

    private List<Integer> order(byte[] r,int pos) {
        int limit=(pos/BANK+1)*BANK;
        int endOfTable=pos;
        while(endOfTable+width<=limit && endOfTable-pos<128*width && pattern(r,endOfTable)>=0)
            endOfTable+=width;
        if(endOfTable==pos || endOfTable+width>limit) return null;
        for(int j=0;j<width;j++) if(r[endOfTable+j]!=0) return null;
        List<Integer> result=new ArrayList<>();
        boolean notes=false;
        for(;pos<endOfTable;pos+=width) {
            int ptr=pattern(r,pos);
            int end=patternEnd(r,ptr);
            if(end<0) return null;
            if(end>0) notes=true;
            result.add(ptr);
        }
        return notes ? result : null;
    }

    // Common RGBDS calls load DE and BC in either order. Only trust a literal
    // tempo when the bank, pointer and play target match the selected table.
    private int tempo(byte[] r,Playlist.Track t) {
        if(stack) return speed;
        int n=width==2 ? 6 : 8;
        for(int p=n;p<BANK-2;p++) {
            if(r[p]!=(byte)0xcd || word(r,p+1)!=play) continue;
            int args=p-n;
            int de=r[args]==0x11 ? args : args+3;
            int bc=de==args ? args+3 : args;
            if(r[de]!=0x11 || word(r,de+1)!=t.id || r[bc]!=1 || (r[bc+1]&255)!=(t.index&255)) continue;
            if(width==2) return r[bc+2]&255;
            if(r[p-2]==0x3e && (width!=4 || word(r,bc+1)==t.index)) return r[p-1]&255;
        }
        return speed;
    }

    private byte[] image(byte[] r,Playlist.Track t) {
        // Keep the host out of the way of drivers linked near the entry point.
        SoundProgram program=new SoundProgram(r.clone(),play<0x400 ? 0x3800 : 0x150);
        return program.gbt(t.index,t.id,tempo(r,t),play,loop,update,stack,width,timer);
    }

    private boolean audible(byte[] r,Playlist.Track t,int first,BooleanSupplier cancel) {
        try(RomAudio source=new RomAudio(image(r,t),8192,new int[]{first})) {
            short[] pcm=new short[1024];
            int active=0;
            for(int i=0;i<144 && !cancel.getAsBoolean();i++) {
                if(!source.read(pcm)) return false;
                if(source.observedOffset()==first && RomAudio.active(pcm) && ++active>=3) return true;
            }
        }
        return false;
    }

    public static List<Playlist.Track> discover(byte[] r,BooleanSupplier cancel) {
        if(cancel.getAsBoolean()) return Collections.emptyList();
        GbtDriver driver=detect(r);
        if(driver==null || r.length%BANK!=0 || r.length>512*BANK) return Collections.emptyList();
        return driver.scan(r,cancel);
    }

    private int candidate(byte[] r,int pos,String label,List<Playlist.Track> tracks,
                          Set<List<Integer>> seen,BooleanSupplier cancel) {
        List<Integer> entries=order(r,pos);
        if(entries==null) return 0;
        if(seen.add(entries)) {
            Playlist.Track t=new Playlist.Track(BANK+pos%BANK,0,-1,pos/BANK,0,label);
            if(audible(r,t,entries.get(0),cancel)) tracks.add(t);
        }
        return (entries.size()+1)*width;
    }

    private List<Playlist.Track> scan(byte[] r,BooleanSupplier cancel) {
        List<Playlist.Track> tracks=new ArrayList<>();
        List<Playlist.Track> menu=new ArrayList<>();
        Gbt.songs(r,menu);
        Set<List<Integer>> seen=new HashSet<>();
        for(Playlist.Track t:menu) {
            if(cancel.getAsBoolean()) return Collections.emptyList();
            int pos=(t.index-1)*BANK+t.id;
            if(t.id+width>2*BANK) continue;
            candidate(r,pos,t.label,tracks,seen,cancel);
            if(tracks.size()>=256) break;
        }
        if(!tracks.isEmpty()) return tracks;
        // Look for complete, terminated pointer arrays, not individual notes.
        // For GBVM use actual play commands so unused assets don't become tracks.
        BitSet refs=new BitSet();
        if(timer) for(int p=0;p<r.length-3;p++) {
            if((p&4095)==0 && cancel.getAsBoolean()) return Collections.emptyList();
            if(r[p]!=0x60) continue;
            int addr=(r[p+1]&255)*256+(r[p+2]&255), bank=r[p+3]&255;
            if(addr<BANK || addr>2*BANK-width || bank==0 || bank>=r.length/BANK) continue;
            int pos=(bank-1)*BANK+addr;
            if(refs.get(pos)) continue;
            refs.set(pos);
            candidate(r,pos,"",tracks,seen,cancel);
            if(tracks.size()>=256) break;
        }
        if(!tracks.isEmpty()) return tracks;
        int limit=Math.min(r.length,(width==4 ? 512 : 256)*BANK);
        for(int p=BANK;p<=limit-width && tracks.size()<256;p++) {
            if((p&4095)==0 && cancel.getAsBoolean()) return Collections.emptyList();
            if(p%BANK>BANK-width || pattern(r,p)<0) continue;
            // Require at least one following pointer or a zero terminator.
            if(p%BANK>BANK-2*width) continue;
            if(pattern(r,p+width)<0 && word(r,p+width)!=0) continue;
            int bytes=candidate(r,p,"",tracks,seen,cancel);
            if(bytes>0) p+=bytes-1;
        }
        return tracks;
    }

    /** Sanctuary DX v3.1 : routines connues (voir Gbt.build), lignes de longueur variable, 64 Hz. */
    private static GbtDriver sanctuary() { return new GbtDriver(0x06f0,0x07bc,0x07d5,2,true,7,false); }

    /**
     * [GB Flash Player] Durée d'UN tour du morceau (intro + boucle) en secondes, ou -1 si on ne peut pas la calculer.
     * Pilote de la ROM détecté (ou profil Sanctuary DX) ; mise à jour à 64 Hz (minuteur, GB Studio) ou 59,73 Hz (VBlank).
     */
    public static double passSeconds(byte[] r,Playlist.Track t) {
        GbtDriver d=Gbt.matches(r) ? sanctuary() : detect(r);
        if(d==null || r.length%BANK!=0 || t.index<=0 || t.index>=r.length/BANK ||
            t.id<BANK || t.id>2*BANK-d.width) return -1;
        long ticks=d.passTicks(r,t);
        return ticks>0 ? ticks/(d.timer ? 64.0 : 4194304.0/70224) : -1;
    }

    /**
     * Ticks d'un tour, comme gbt_update : une ligne dure « vitesse » ticks (00 = 256), la fin de la liste d'ordres
     * ramène à l'ordre 0, le tour est fini quand on retombe sur une position déjà jouée (ordre, ligne, vitesse).
     * v1 (lignes fixes, 2 octets par canal) : effet 1 = saut à l'ordre xx, 2 = coupure vers la ligne xx de l'ordre
     * suivant, 3 = vitesse ; après un saut la ligne n'avance pas.
     * v2/v3 (lignes variables) : effet 8 = saut, 9 = coupure, 10 = vitesse, appliqués APRÈS l'avancée de la ligne
     * (une coupure sur la ligne 63 saute donc un ordre de plus, comme le pilote). Canaux traités dans l'ordre 1 à 4.
     * Inconnue (-1) quand le pilote lirait hors de la liste : saut au-delà de la fin (v2/v3), ou coupure sur le
     * dernier ordre avec un pilote v2 (GB Studio, GBDK), qui joue alors l'adresse 0 au lieu de revenir au début.
     */
    private long passTicks(byte[] r,Playlist.Track t) {
        try {
            List<Integer> patterns=order(r,(t.index-1)*BANK+t.id);
            if(patterns==null) return -1;
            int count=patterns.size(),speed=tempo(r,t)&255,pattern=0,step=0;
            long ticks=0;
            Set<Integer> seen=new HashSet<>();
            while(seen.add(pattern<<16|step<<8|speed)) {
                int pos=patterns.get(pattern);
                if(fixedRows) pos+=step*8;
                else for(int i=0;i<step*4;i++) pos+=command(r,pos);
                boolean jumped=false;
                if(!fixedRows && ++step==64) { step=0; if(++pattern==count) pattern=0; }
                for(int ch=0;ch<4;ch++) {
                    int op=r[pos]&255,fx=-1,arg=0;
                    if(fixedRows) {
                        if(op<128) { fx=op&7; arg=r[pos+1]&255; }
                        // v1 -> codes v2/v3
                        fx=fx==1 ? 8 : fx==2 ? 9 : fx==3 ? 10 : -1;
                        pos+=2;
                    } else {
                        if(op>=128 && r[pos+1]<0) {
                            int b=r[pos+1]&255;
                            fx=ch==2 ? (b>>4)&7 : b&15;
                            arg=r[pos+2]&255;
                        } else if(op>=64 && op<128) { fx=op&15; arg=r[pos+1]&255; }
                        pos+=command(r,pos);
                    }
                    if(fx==8) {
                        // v2/v3 don't check the target: past the list they read a null pointer.
                        if(!fixedRows && arg>=count) return -1;
                        pattern=arg; step=0; jumped=true;
                    } else if(fx==9) {
                        step=arg; jumped=true;
                        // Only v3 (width 3/4) loops here; v2 then plays from address 0.
                        if(++pattern==count) { if(width==2 && !fixedRows) return -1; pattern=0; }
                    }
                    else if(fx==10) speed=arg;
                }
                ticks+=speed==0 ? 256 : speed;
                if(fixedRows && !jumped && ++step==64) { step=0; pattern++; }
                if(pattern==count) pattern=0;
                if(pattern>count || step>=64) return -1;
            }
            return ticks;
        } catch(RuntimeException e) {
            return -1;
        }
    }

    // Length of one channel command in the variable-row format (see patternEnd).
    private static int command(byte[] r,int pos) {
        int op=r[pos]&255;
        return op>=128 ? (r[pos+1]<0 ? 3 : 2) : op>=64 ? 2 : 1;
    }

    public static RomAudio open(byte[] r,Playlist.Track t) { return open(r,t,Player.RATE,new int[0]); }

    static RomAudio open(byte[] r,Playlist.Track t,int rate,int[] watch) {
        GbtDriver d=detect(r);
        if(d==null || r.length%BANK!=0 || t.index<=0 || t.index>=r.length/BANK ||
            t.id<BANK || t.id>2*BANK-d.width || d.order(r,(t.index-1)*BANK+t.id)==null)
            throw new IllegalArgumentException("Invalid GBT table");
        return new RomAudio(d.image(r,t),rate,watch);
    }
}
