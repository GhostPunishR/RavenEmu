package com.ravenemu.app.data.library;

import java.nio.charset.StandardCharsets;

/** A 4 KiB Nintendo DS image written for the tests: a header whose CRC16 and
 * binaries RavenCore's DS core accepts (GBATEK), no code of any game. */
public final class NdsRomImage {
    public static final int SIZE = 0x1000;

    private NdsRomImage() {}

    /** `seed` changes a byte of the ARM9 binary, so each seed is another game. */
    public static byte[] of(int seed) {
        byte[] rom = new byte[SIZE];
        byte[] title = "RAVEN DS".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(title, 0, rom, 0, title.length);
        System.arraycopy("####".getBytes(StandardCharsets.US_ASCII), 0, rom, 0x0c, 4);
        put32(rom, 0x20, 0x400);        // ARM9 binary: offset, entry, address, size
        put32(rom, 0x24, 0x02000000);
        put32(rom, 0x28, 0x02000000);
        put32(rom, 0x2c, 0x100);
        put32(rom, 0x30, 0x800);        // ARM7 binary, in its own WRAM
        put32(rom, 0x34, 0x037f8000);
        put32(rom, 0x38, 0x037f8000);
        put32(rom, 0x3c, 0x100);
        rom[0x400] = (byte) seed;
        return sealed(rom);
    }

    /** The header's CRC16 written again after a change. */
    public static byte[] sealed(byte[] rom) {
        int crc = RomMetadata.crc16(rom, 0x15e);
        rom[0x15e] = (byte) crc;
        rom[0x15f] = (byte) (crc >>> 8);
        return rom;
    }

    public static void put32(byte[] data, int offset, long value) {
        for (int i = 0; i < 4; i++) data[offset + i] = (byte) (value >>> (8 * i));
    }
}
