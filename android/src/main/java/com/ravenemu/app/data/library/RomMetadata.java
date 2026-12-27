package com.ravenemu.app.data.library;


/**
 * Read only display metadata from the standard Game Boy, Game Boy Advance,
 * Nintendo DS and Nintendo 64 cartridge headers. This parser never executes ROM bytes or
 * treats metadata as a path, and does not enforce a commercial Nintendo
 * logo/header checksum on GB/GBA: homebrew cartridges may intentionally omit
 * those fields. A DS or N64 header is checked as RavenCore's core checks it.
 */
final class RomMetadata {
    /** A Nintendo DS header: its first 0x200 bytes. */
    static final int NDS_HEADER_BYTES = 0x200;
    /** A Nintendo 64 header, and the boot program a cartridge cannot go without. */
    static final int N64_HEADER_BYTES = 0x40, N64_BOOT_BYTES = 0x1000;
    /** Enough of a streamed game to check its header, whatever its console. */
    static final int HEADER_BYTES = Math.max(NDS_HEADER_BYTES, N64_HEADER_BYTES);
    /** The longest title a header holds: the Nintendo 64's. */
    static final int MAX_TITLE = 20;

    private RomMetadata() {}

    static String cartridgeTitle(String system, byte[] rom) {
        if (rom == null || system == null) return "";
        if ("gba".equals(system)) return asciiTitle(rom, 0xA0, 12);
        if ("nds".equals(system)) return asciiTitle(rom, 0x00, 12);
        if ("n64".equals(system)) return n64Title(rom);
        if ("gb".equals(system) || "gbc".equals(system)) {
            if (rom.length <= 0x143) return "";
            int flag = rom[0x143] & 0xff;
            // The CGB compatibility marker shares byte 0x143 with the title.
            int length = flag == 0x80 || flag == 0xC0 ? 15 : 16;
            return asciiTitle(rom, 0x134, length);
        }
        return "";
    }

    /** The header RavenCore's core requires of a game imported from a stream;
     * `size` is the whole ROM's. */
    static boolean plausible(String system, byte[] header, long size) {
        if ("nds".equals(system)) return plausibleNds(header, size);
        return "n64".equals(system) && size >= N64_BOOT_BYTES && n64Order(header) >= 0;
    }

    /** Where a Nintendo 64 image keeps the byte `i` of the console: at
     * i ^ order. 0 for the console's own order (.z64), 1 with the bytes of
     * each pair swapped (.v64), 3 with each 32-bit word reversed (.n64), -1
     * for anything else. The first byte of a cartridge is always 0x80; where
     * it stands tells the order, as RavenCore's core reads it. */
    private static int n64Order(byte[] header) {
        if (header == null || header.length < N64_HEADER_BYTES) return -1;
        for (int order : new int[]{0, 1, 3})
            if ((header[order] & 0xff) == 0x80) return order;
        return -1;
    }

    private static String n64Title(byte[] rom) {
        int order = n64Order(rom);
        if (order < 0) return "";
        byte[] title = new byte[MAX_TITLE];
        for (int i = 0; i < title.length; i++) title[i] = rom[(0x20 + i) ^ order];
        return asciiTitle(title, 0, title.length);
    }

    /** The header RavenCore's DS core requires before it loads a game, after
     * GBATEK ("DS Cartridge Header"): its CRC16, and each processor's binary
     * inside the ROM and where the firmware loads it, the ARM9's in main RAM,
     * the ARM7's in main RAM or its own WRAM. `size` is the whole ROM's. */
    static boolean plausibleNds(byte[] header, long size) {
        if (header == null || header.length < NDS_HEADER_BYTES || size < NDS_HEADER_BYTES) return false;
        if (crc16(header, 0x15e) != (u32(header, 0x15e) & 0xffff)) return false;
        long arm9Offset = u32(header, 0x20), arm9Address = u32(header, 0x28), arm9Size = u32(header, 0x2c);
        long arm7Offset = u32(header, 0x30), arm7Address = u32(header, 0x38), arm7Size = u32(header, 0x3c);
        boolean arm9 = arm9Offset + arm9Size <= size && fits(arm9Address, arm9Size, 0x02000000L, 0x023bfe00L);
        boolean arm7 = arm7Offset + arm7Size <= size
                && (fits(arm7Address, arm7Size, 0x02000000L, 0x023bfe00L)
                    || fits(arm7Address, arm7Size, 0x037f8000L, 0x03807e00L));
        return arm9 && arm7;
    }

    private static boolean fits(long address, long size, long first, long limit) {
        return address >= first && address + size <= limit;
    }

    /** Four bytes, little endian, unsigned. */
    private static long u32(byte[] data, int offset) {
        return (data[offset] & 0xffL) | (data[offset + 1] & 0xffL) << 8
                | (data[offset + 2] & 0xffL) << 16 | (data[offset + 3] & 0xffL) << 24;
    }

    /** GBATEK's CRC16: from 0xFFFF, the reflected polynomial 0xA001. */
    static int crc16(byte[] data, int length) {
        int crc = 0xffff;
        for (int i = 0; i < length; i++) {
            crc ^= data[i] & 0xff;
            for (int bit = 0; bit < 8; bit++) crc = (crc & 1) != 0 ? (crc >>> 1) ^ 0xa001 : crc >>> 1;
        }
        return crc;
    }

    private static String asciiTitle(byte[] data, int offset, int length) {
        if (offset > data.length || length > data.length - offset) return "";
        StringBuilder title = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            int ch = data[offset + i] & 0xff;
            if (ch == 0) break;
            if (ch < 32 || ch > 126) return "";
            title.append((char)ch);
        }
        return title.toString().trim();
    }
}
