package music;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** GB Studio / GBT Player. Routine addresses and calling convention verified on Sanctuary DX v3.1. */
public final class Gbt {
    private Gbt() {}
    public static final String SANCTUARY_KEY = "0a65f6aa3afde5d62e413b763c4f8fd4425a4d9d";
    private static final byte[] TITLE = "Playing \"".getBytes(StandardCharsets.US_ASCII);

    public static boolean matches(byte[] rom) {
        return rom.length == 0x200000 && rom[0x134] == 'T' && rom[0x147] == 0x1e
            && SANCTUARY_KEY.equals(Ladx.hash(rom, "SHA-1"));
    }

    // GBVM sound test: stop, play (big-endian address, bank), text, Playing "…".
    // Two copies of the menu refer to the same songs. Preserve the first menu's order.
    static void songs(byte[] rom, List<Playlist.Track> tracks) {
        Set<Integer> seen = new HashSet<>();
        outer: for (int p = 0; p + 7 + TITLE.length < rom.length; p++) {
            if (rom[p] != 0x61 || rom[p+1] != 0x60 || rom[p+5] != 0x40 || rom[p+6] != 0) continue;
            for (int i = 0; i < TITLE.length; i++) if (rom[p+7+i] != TITLE[i]) continue outer;
            int address = (rom[p+2] & 255) << 8 | (rom[p+3] & 255);
            int bank = rom[p+4] & 255;
            if (bank == 0 || bank >= rom.length / 0x4000 || address < 0x4000 || address > 0x7ffe) continue;
            int start = p + 7 + TITLE.length, end = start;
            while (end < rom.length && end - start < 80 && rom[end] >= 32 && rom[end] != '"') end++;
            if (end == start || end >= rom.length || rom[end] != '"') continue;
            if (seen.add(bank << 16 | address)) {
                tracks.add(new Playlist.Track(address, 0, -1, bank, 0,
                    new String(rom, start, end-start, StandardCharsets.US_ASCII)));
            }
        }
    }

    static byte[] build(byte[] rom, Playlist.Track track) {
        return new SoundProgram(rom.clone()).gbt(track.index, track.id, 7, 0x06f0, 0x07bc, 0x07d5);
    }
}
