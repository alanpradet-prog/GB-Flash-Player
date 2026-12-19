package music;

/** Small LR35902 host for a banked driver. Runs only in the temporary SameBoy image. */
final class SoundProgram {
    private final byte[] image;
    private int pc;

    private void emit(int... code) {
        for(int b:code) image[pc++]=(byte)b;
    }
    SoundProgram(byte[] image) { this(image,0x150); }
    SoundProgram(byte[] image,int start) {
        pc=start;
        this.image=image;
        image[0x100]=(byte)0xc3; image[0x101]=(byte)start; image[0x102]=(byte)(start>>8);
        emit(0xf3,0x31,0xfe,0xdf,             // DI, stack in WRAM
             0x21,0,0xc0,0x01,0,0x20,        // clear 8 KiB work RAM
             0xaf,0x22,0x0b,0x78,0xb1,0x20,0xf9,
             0x3e,0xff,0xe0,0x25);           // NR51
    }
    void pokemon(int bank,int id,int play,int loaded) {
        emit(0x3e,bank,0xe0,loaded,             // hLoadedROMBank, restored by PlayMusic
             0x0e,bank,0x3e,id,0xcd,play,play>>8);
    }
    byte[] oracle(int id) {
        // MBC5 and HRAM bank mirrors. Bank 39 exposes init, update and play at
        // 4000, 4003 and 4006. SameBoy starts at normal speed (TMA=BB).
        emit(0x31,0x10,0xc1,0x3e,Oracles.BANK,0xea,0,0x20,0xe0,0x97,0xe0,0xd8,0xe0,0xd9,
             0xcd,0,0x40,0x3e,id,0xcd,6,0x40,
             0xaf,0xe0,7,0xe0,0x0f,0x3e,0xbb,0xe0,5,0xe0,6,0x3e,4,0xe0,7,0x06,7);
        int wait=pc;
        // Match enableTimer/timerInterrupt: extend every seventh interval by one count.
        emit(0xf0,0x0f,0xe6,4,0x28,0xfa,0xaf,0xe0,0x0f,
             0x05,0x20,6,0x06,7,0x3e,0xba,0xe0,5,
             0xc5,0xcd,3,0x40,0xc1,0xc3,wait,wait>>8);
        return image;
    }
    // GBT Player (SDCC stack ABI): play(pointer, bank, speed), loop(1), then update at 64 Hz.
    byte[] gbt(int bank,int address,int speed,int play,int loop,int update) {
        return gbt(bank,address,speed,play,loop,update,true,2,true);
    }
    byte[] gbt(int bank,int address,int speed,int play,int loop,int update,boolean stack,int width,boolean useTimer) {
        if(stack) emit(0x01,bank,speed,0xc5,0x01,address,address>>8,0xc5,
             0xcd,play,play>>8,0xe8,4,                  // pop four argument bytes
             0x3e,1,0xf5,0x33,0xcd,loop,loop>>8,0x33); // one byte for loop
        else emit(0x11,address,address>>8, // DE = order
                  0x01,bank,width==2 ? speed : bank>>8, // BC = speed:bank (v2) or bank (v3)
                  0x3e,speed,0xcd,play,play>>8,0x3e,1,0xcd,loop,loop>>8);
        return useTimer ? timer(update) : tick(update);
    }
    void tetris(int id) {
        // Keep the stack away from DF00-DFFF (audio), and disable demo muting.
        emit(0x31,0xfe,0xcf,0xaf,0xe0,0xe4,0xcd,0xf3,0x7f,
             0x3e,id,0xea,0xe8,0xdf);
    }
    void embedded(int bank,int descriptor,int init) {
        // MBC5 ROMB0/ROMB1. On a ROM-only cartridge these writes are ignored.
        emit(0x31,0xfe,0xff,0x3e,bank,0xea,0,0x20,0x3e,bank>>8,0xea,0,0x30,
             0x21,descriptor,descriptor>>8,0xcd,init,init>>8);
    }
    void huge(int address) {
        emit(0x21,address,address>>8,0xcd,0,2);
    }
    // GBVM calls hUGE every fourth 256 Hz timer interrupt. One TIMA overflow
    // at 16384 / 256 gives the same 64 Hz without depending on LCD frame rate.
    byte[] timer(int tick) {
        emit(0xaf,0xe0,0x05,0xe0,0x06,0xe0,0x0f,0x3e,7,0xe0,7,
             0xf0,0x0f,0xe6,4,0x28,0xfa,0xaf,0xe0,0x0f,0xcd,tick,tick>>8,0x18,0xf2);
        return image;
    }
    byte[] tick(int address) {
        // Wait for the next rising edge of VBlank even if the driver returns early.
        emit(0xf0,0x44,0xfe,144,0x30,0xfa,
             0xf0,0x44,0xfe,144,0x38,0xfa,
             0xcd,address,address>>8,0x18,0xef);
        return image;
    }
}
