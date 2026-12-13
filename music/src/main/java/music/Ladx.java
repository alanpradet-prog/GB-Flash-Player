package music;

import java.security.*;
import java.util.*;

public final class Ladx {
    private static final Map<String,String> revisions = new HashMap<>();
    static {
        revisions.put("1043fd167d0ed9c4094e3c9d8e757f1e", "F0");
        revisions.put("68242187b65166b5f8225b20e2021659", "F1");
        revisions.put("07c211479386825042efb4ad31bb525f", "E0");
        revisions.put("ccbb56212e3dbaa9007d389a17e9d075", "E1");
        revisions.put("7351daa3c0a91d8f6fe2fbcca6182478", "E2");
        revisions.put("e91fd46e7092d32ca264f21853f09539", "G0");
        revisions.put("b0080c2f1919a4bb0ea73b788f4a6786", "G1");
        revisions.put("f75874e3654360094fc2b09bd1fed7e8", "J0");
        revisions.put("6d8f9cd72201caabdfd0455a819af9ce", "J1");
        revisions.put("2e2596c008d47df901394d28f5bd66ec", "J2");
    }

    static String profile(String md5) { return revisions.get(md5); }

    static String hash(byte[] data, String algorithm) {
        try {
            StringBuilder result = new StringBuilder();
            for (byte b : MessageDigest.getInstance(algorithm).digest(data))
                result.append(String.format(Locale.ROOT, "%02x", b & 255));
            return result.toString();
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    public static String identify(byte[] rom) {
        if (rom.length != 0x100000) return null;
        return profile(hash(rom, "MD5"));
    }

    private static String field(byte[] rom, int start, int end) {
        StringBuilder text = new StringBuilder();
        for (int i = start; i < end && rom[i] != 0; i++)
            text.append(rom[i] >= 32 && rom[i] < 127 ? (char)rom[i] : '?');
        return text.toString().trim();
    }

    public static String gbaDiagnostics(byte[] rom) {
        return "title="+field(rom,0xa0,0xac)+"\ncode="+field(rom,0xac,0xb0)+
            "\nrevision="+(rom[0xbc]&255)+"\nbytes="+rom.length+"\nMD5="+hash(rom,"MD5")+
            "\nSHA-256="+hash(rom,"SHA-256");
    }

    public static String diagnostics(byte[] rom) {
        String md5 = hash(rom, "MD5");
        String header = rom.length < 0x150 ? "header=?" :
            "title=" + field(rom, 0x134, 0x143) + (rom[0x143]<0 ? "\ncode=" +
            field(rom, 0x13f, 0x143) : "") + "\nrevision=" + (rom[0x14c] & 255);
        return header + "\nbytes=" + rom.length + "\nMD5=" + md5 +
            "\nSHA-256=" + hash(rom, "SHA-256");
    }

    public static Player open(byte[] rom) {
        if (identify(rom) == null) throw new IllegalArgumentException("Unknown ROM");
        return new Player(build(rom));
    }

    public static final int TRACKS = 0x61;
    public static int bank(int id) {
        if (id < 1 || id > TRACKS) throw new IllegalArgumentException("Track ID");
        return id <= 0x10 || (id >= 0x31 && id <= 0x40) || id == 0x61 ? 0x1b : 0x1e;
    }

    private static final int LOAD = 0x400, PLAY = 0x420, HEADER = 0x70;
    private static void write(byte[] dst, int offset, int... bytes) {
        for (int b : bytes) dst[offset++] = (byte)b;
    }

    // Only three ROM banks are visible. All fixed-bank instructions are ours.
    static byte[] build(byte[] rom) {
        byte[] gbs = new byte[HEADER + 0x80000 - LOAD];
        write(gbs, 0, 'G','B','S',1,TRACKS,1, LOAD,LOAD>>8, LOAD,LOAD>>8,
              PLAY,PLAY>>8, 0xfe,0xdf); // SP DFFE, VBlank timing
        for (int bank : new int[]{0x1b,0x1e,0x1f})
            System.arraycopy(rom, bank*16384, gbs, HEADER + bank*16384 - LOAD, 16384);

        // GBS init receives zero-based A. Save it over SoundSystemInit.
        write(gbs, HEADER, 0xf5, 0x3e,0x1f, 0xea,0,0x21, 0xcd,0,0x40,
              0xf1,0x3c, 0xea,0x68,0xd3, 0xc9);
        // PlayAudioStep, normal timing. The game itself consumes D368.
        int pos = HEADER + PLAY - LOAD;
        for (int bank : new int[]{0x1f,0x1b,0x1e}) {
            write(gbs, pos, 0x3e,bank, 0xea,0,0x21, 0xcd,6,0x40);
            pos += 8;
        }
        write(gbs, pos, 0xc9);
        return gbs;
    }
}
