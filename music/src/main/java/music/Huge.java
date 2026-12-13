package music;

import java.util.List;

/** GB Studio UGE export. Each descriptor and all its data share one switchable bank. */
final class Huge {
    private static int word(byte[] r,int p) {
        return (r[p]&255) | ((r[p+1]&255)<<8);
    }
    private static boolean valid(byte[] r,int p,int base) {
        int count=word(r,p+1);
        if(count<0x4000 || count>=0x8000) return false;
        int n=r[base+count]&255;
        if(n==0 || (n&1)!=0) return false;
        int first=word(r,p+3);
        if(first<0x4000 || first+4*n>0x8000) return false;
        for(int i=1;i<4;i++) if(word(r,p+3+2*i)!=first+i*n) return false;
        for(int i:new int[]{11,13,15,19}) {
            int addr=word(r,p+i);
            if(addr<0x4000 || addr>=0x8000) return false;
        }
        boolean note=false;
        for(int i=0;i<4*n;i+=2) {
            int pattern=word(r,base+first+i);
            if(pattern<0x4000 || pattern+192>0x8000) return false;
            for(int j=0;j<192;j+=3) {
                int pitch=r[base+pattern+j]&127;
                if(pitch<72) note=true;
                else if(pitch!=90) return false;
            }
        }
        return note;
    }
    static boolean scan(byte[] r,List<Playlist.Track> tracks) {
        for(int b=0x4000;b+0x4000<=r.length;b+=0x4000) {
            for(int p=b;p<=b+0x4000-21;p++) {
                if(r[p]<=0 || r[p]>64 || !valid(r,p,b-0x4000)) continue;
                Playlist.Track candidate=new Playlist.Track(p-b+0x4000,0,-1,b/0x4000,0,
                    "Séquence "+(tracks==null ? 1 : tracks.size()+1));
                // No trigger masks in either format is evidence against a music
                // descriptor. A noise-only song has a neutral score and is kept.
                if(score(r,candidate,4)<0 && score(r,candidate,6)<0) continue;
                if(tracks==null) return true;
                tracks.add(candidate);
                if(tracks.size()>=256) return true;
                p+=20;
            }
        }
        return tracks!=null && !tracks.isEmpty();
    }
    // GB Studio 3.0 exports 4-byte duty/wave and 8-byte noise instruments.
    // Later exporters use six bytes with a subpattern pointer. Both have the
    // same descriptor. Score the trigger bits of instruments the song uses.
    private static int score(byte[] r,Playlist.Track t,int stride) {
        int base=(t.index-1)*16384,p=base+t.id;
        int n=r[base+word(r,p+1)]&255;
        int score=0;
        for(int ch=0;ch<3;ch++) {
            int order=base+word(r,p+3+ch*2);
            int table=word(r,p+(ch==2?13:11)),used=0;
            for(int i=0;i<n;i+=2) {
                int pattern=base+word(r,order+i);
                for(int j=1;j<192;j+=3) {
                    int id=(r[pattern+j]&255)>>>4;
                    if(id==0 || (used&(1<<id))!=0) continue;
                    used|=1<<id;
                    int last=table+stride*id-1;
                    if(last>=0x8000) { score-=4; continue; }
                    int mask=r[base+last]&255;
                    score+=mask==128 || mask==192 ? 2 : -2;
                    if(stride==6) {
                        int sub=word(r,base+last-2);
                        if(sub!=0 && (sub<0x4000 || sub>=0x8000)) score-=2;
                    }
                }
            }
        }
        return score;
    }
    static boolean legacy(byte[] r,Playlist.Track t) {
        int old=score(r,t,4),modern=score(r,t,6);
        if(old!=modern) return old>modern;
        int p=(t.index-1)*16384+t.id;
        return word(r,p+13)-word(r,p+11)==60 && word(r,p+15)-word(r,p+13)==60;
    }
    static String summary(byte[] r,Playlist.Track t) {
        int p=(t.index-1)*16384+t.id;
        return String.format("instruments %04X/%04X/%04X · scores ancien/récent %d/%d",
            word(r,p+11),word(r,p+13),word(r,p+15),score(r,t,4),score(r,t,6));
    }
    // GBVM links the player in fixed ROM and the descriptor in a switchable bank.
    // Identify both functions by instructions and cross-check their WRAM references.
    private static boolean match(byte[] r,int p,int... pattern) {
        for(int i=0;i<pattern.length;i++)
            if(pattern[i]>=0 && (r[p+i]&255)!=pattern[i]) return false;
        return true;
    }
    static int[] routines(byte[] r) {
        if(r.length<32768) return null;
        int mapper=r[0x147]&255;
        if(mapper!=0 && (mapper<0x19 || mapper>0x1e)) return null;
        int init=-1,tick=-1;
        for(int p=0x200;p<0x4000-40;p++) {
            if(r[p]==0x2a && match(r,p,0x2a,0xea,-1,-1,0x2a,0x5f,0x2a,0x57,0x1a,0xea,
                -1,-1,0x0e,0x12,0x11,-1,-1,0x2a,0x12,0x13,0x0d,0x20,0xfa)) {
                if(init>=0) return null;
                init=p;
            }
            if(r[p]==(byte)0xfa && match(r,p,0xfa,-1,-1,0xb7,0xc2,-1,-1,0x21,-1,-1,0x11,
                -1,-1,0xcd,-1,-1,0xf5,0x30,-1,0x78,0xe6,0x0f,0xfe,3,0x28)) {
                if(tick>=0) return null;
                tick=p;
            }
        }
        if(init<0 || tick<=init) return null;
        int ram=word(r,init+10);
        if(ram<0xc000 || ram>0xdf80 || word(r,init+15)!=ram+1 ||
            word(r,init+2)!=ram+27 || word(r,tick+8)!=ram+19 ||
            word(r,tick+1)!=ram+31 || word(r,tick+14)>=0x4000) return null;
        return new int[]{init,tick};
    }
    /**
     * [GB Flash Player] Durée d'UN tour du morceau (intro + boucle), en ticks du pilote (64 par seconde, voir
     * SoundProgram.timer), ou -1 si on ne peut pas la calculer. On rejoue seulement l'avancée des lignes, comme
     * tick_time de hUGEDriver : Fxx (vitesse, 00 = 256 ticks), Bxx (saut à l'ordre xx-1, B00 = ordre suivant),
     * Dxx (saut à la ligne xx-1 de l'ordre suivant, D00 sans effet), fin de la liste d'ordres = retour à 0.
     * Le tour est fini quand on retombe sur une position déjà jouée (ordre, ligne, vitesse).
     * legacy = pilote dd94884 : Bxx y remet toujours la ligne 0, même après un Dxx d'un canal précédent.
     * Les effets des tables d'instruments (pilote récent) ne sont pas suivis : un saut placé là n'est pas vu.
     */
    static long passTicks(byte[] r,Playlist.Track t,boolean legacy) {
        try {
            int base=(t.index-1)*16384,p=base+t.id;
            int count=r[base+word(r,p+1)]&255;
            if(count==0 || (count&1)!=0) return -1;
            int[] orders=new int[4];
            for(int ch=0;ch<4;ch++) orders[ch]=base+word(r,p+3+2*ch);
            int speed=r[p]&255,order=0,row=0;
            long ticks=0;
            java.util.HashSet<Integer> seen=new java.util.HashSet<>();
            while(seen.add((order<<16)|(row<<8)|speed)) {
                int rowBreak=0,next=0;
                for(int ch=0;ch<4;ch++) {
                    int cell=base+word(r,orders[ch]+order)+row*3;
                    int fx=r[cell+1]&15,param=r[cell+2]&255;
                    if(fx==0 && param==0) continue;
                    if(fx==0xF) speed=param;
                    else if(fx==0xB) { if(legacy || rowBreak==0) rowBreak=1; next=param; }
                    else if(fx==0xD) rowBreak=param;
                }
                ticks+=speed==0 ? 256 : speed;
                if(rowBreak!=0) {
                    row=rowBreak-1;
                    order=next!=0 ? ((next-1)*2)&255 : order+2==count ? 0 : (order+2)&255;
                } else if(++row==64) {
                    row=0;
                    order=order+2==count ? 0 : (order+2)&255;
                }
                if(order>=count || row>=64 || seen.size()>200000) return -1;
            }
            return ticks;
        } catch(RuntimeException e) {
            return -1;
        }
    }
    static byte[] embedded(byte[] rom,Playlist.Track t,int[] entry) {
        SoundProgram program=new SoundProgram(rom.clone());
        program.embedded(t.index,t.id,entry[0]);
        return program.timer(entry[1]);
    }
    static byte[] build(byte[] rom,byte[] driver,Playlist.Track t) {
        if(driver==null || driver.length!=0x3e00) throw new IllegalStateException("hUGEDriver");
        byte[] image=new byte[32768];
        // Preserve the model used by the game, including CGB wave RAM behaviour.
        image[0x143]=(byte)(rom[0x143]&0x80);
        System.arraycopy(driver,0,image,0x200,driver.length);
        System.arraycopy(rom,t.index*0x4000,image,0x4000,0x4000);
        SoundProgram program=new SoundProgram(image);
        program.huge(t.id);
        return program.timer(0x203);
    }
}
