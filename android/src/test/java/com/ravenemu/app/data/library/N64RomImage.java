package com.ravenemu.app.data.library;

import java.nio.charset.StandardCharsets;

/** An 8 KiB Nintendo 64 image written for the tests: the header RavenCore's
 * core reads, no code of any game. */
public final class N64RomImage {
    public static final int SIZE = 0x2000;
    /** The byte orders in circulation, for `ordered`. */
    public static final int Z64 = 0, V64 = 1, N64 = 3;

    private N64RomImage() {}

    /** In the console's byte order; each seed is another game. */
    public static byte[] of(int seed) {
        byte[] rom = new byte[SIZE];
        byte[] first = {(byte) 0x80, 0x37, 0x12, 0x40};
        System.arraycopy(first, 0, rom, 0, first.length);
        byte[] title = "RAVEN SIXTY-FOUR    ".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(title, 0, rom, 0x20, title.length);
        System.arraycopy("NRTE".getBytes(StandardCharsets.US_ASCII), 0, rom, 0x3b, 4);
        rom[0x1000] = (byte) seed;
        return rom;
    }

    /** The same image as a .v64 file (pairs swapped) or a .n64 one (words reversed). */
    public static byte[] ordered(byte[] rom, int order) {
        byte[] file = new byte[rom.length];
        for (int i = 0; i < rom.length; i++) file[i ^ order] = rom[i];
        return file;
    }
}
