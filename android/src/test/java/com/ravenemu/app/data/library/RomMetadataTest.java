package com.ravenemu.app.data.library;


import org.junit.Test;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public final class RomMetadataTest {
    @Test public void readsGameBoyHeaderTitles() {
        byte[] gb = new byte[0x150];
        byte[] title = "PUZZLE TEST".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(title, 0, gb, 0x134, title.length);
        assertEquals("PUZZLE TEST", RomMetadata.cartridgeTitle("gb", gb));

        gb[0x143] = (byte)0x80;
        assertEquals("PUZZLE TEST", RomMetadata.cartridgeTitle("gbc", gb));
        gb[0x143] = (byte)0xC0;
        assertEquals("PUZZLE TEST", RomMetadata.cartridgeTitle("gbc", gb));
    }

    @Test public void readsGbaHeaderAndRejectsTruncatedData() {
        byte[] gba = new byte[0xC0];
        byte[] title = "RAVEN DEMO".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(title, 0, gba, 0xA0, title.length);
        assertEquals("RAVEN DEMO", RomMetadata.cartridgeTitle("gba", gba));
        assertEquals("", RomMetadata.cartridgeTitle("gba", new byte[0xA8]));
        assertEquals("", RomMetadata.cartridgeTitle("gb", new byte[32]));
        assertEquals("", RomMetadata.cartridgeTitle("invalid", gba));
    }

    @Test public void ignoresUntrustedNonAsciiTitle() {
        byte[] gb = new byte[0x150];
        gb[0x134] = (byte)0xFF;
        assertEquals("", RomMetadata.cartridgeTitle("gb", gb));
        gb[0x134] = (byte)'A';
        gb[0x135] = (byte)1;
        assertEquals("", RomMetadata.cartridgeTitle("gb", gb));
    }

    /** One title whatever the file's byte order; the first 0x80 tells which. */
    @Test public void readsTheN64HeaderInItsThreeByteOrders() {
        byte[] rom = N64RomImage.of(1);
        for (int order : new int[]{N64RomImage.Z64, N64RomImage.V64, N64RomImage.N64}) {
            byte[] file = N64RomImage.ordered(rom, order);
            assertEquals("RAVEN SIXTY-FOUR", RomMetadata.cartridgeTitle("n64", file));
            assertTrue(RomMetadata.plausible("n64", file, file.length));
            assertFalse("No room for a boot program", RomMetadata.plausible("n64", file, 0xfff));
        }
        byte[] full = N64RomImage.of(1);
        System.arraycopy("ABCDEFGHIJKLMNOPQRST".getBytes(StandardCharsets.US_ASCII), 0, full, 0x20, 20);
        assertEquals("ABCDEFGHIJKLMNOPQRST", RomMetadata.cartridgeTitle("n64", full));
        full[0x20] = (byte) 0xb0;  // a Japanese title: the file's name is shown
        assertEquals("", RomMetadata.cartridgeTitle("n64", full));
        assertTrue(RomMetadata.plausible("n64", full, full.length));
    }

    @Test public void refusesWhatIsNoN64Cartridge() {
        assertFalse(RomMetadata.plausible("n64", new byte[RomMetadata.HEADER_BYTES], 0x2000));
        assertFalse(RomMetadata.plausible("n64", null, 0x2000));
        assertFalse(RomMetadata.plausible("n64", new byte[]{(byte) 0x80}, 0x2000));
        assertFalse("A 64DD disk is no cartridge", RomMetadata.plausible("ndd", N64RomImage.of(1), 0x2000));
        assertFalse("A DS game under another name", RomMetadata.plausible("n64", NdsRomImage.of(1), NdsRomImage.SIZE));
        assertTrue(RomMetadata.plausible("nds", NdsRomImage.of(1), NdsRomImage.SIZE));
        assertEquals("", RomMetadata.cartridgeTitle("n64", new byte[0x40]));
        assertEquals("", RomMetadata.cartridgeTitle("n64", new byte[0x3f]));
    }

    /** GBATEK's CRC16 is the reflected 0xA001 polynomial from 0xFFFF: the
     * check value of "123456789" is 0x4B37. */
    @Test public void theDsHeaderCrcIsGbateks() {
        assertEquals(0x4b37, RomMetadata.crc16("123456789".getBytes(StandardCharsets.US_ASCII), 9));
        assertEquals(0xffff, RomMetadata.crc16(new byte[0], 0));
    }

    @Test public void aDsHeaderIsAcceptedAsRavenCoreAcceptsIt() {
        byte[] rom = NdsRomImage.of(1);
        assertTrue(RomMetadata.plausibleNds(rom, rom.length));
        assertEquals("RAVEN DS", RomMetadata.cartridgeTitle("nds", rom));
        assertFalse("Shorter than its header", RomMetadata.plausibleNds(rom, 0x1ff));
        assertFalse("Its ARM7 binary past the end", RomMetadata.plausibleNds(rom, 0x8ff));
        assertFalse(RomMetadata.plausibleNds(null, rom.length));
        assertFalse(RomMetadata.plausibleNds(new byte[0x1ff], rom.length));

        rom[0x15e] ^= 1;
        assertFalse("A wrong CRC16", RomMetadata.plausibleNds(rom, rom.length));

        rom = NdsRomImage.of(1);
        NdsRomImage.put32(rom, 0x28, 0x023bff00L);
        assertFalse("An ARM9 binary past main RAM", RomMetadata.plausibleNds(NdsRomImage.sealed(rom), rom.length));
        rom = NdsRomImage.of(1);
        NdsRomImage.put32(rom, 0x38, 0x02000000L);
        assertTrue("An ARM7 binary in main RAM", RomMetadata.plausibleNds(NdsRomImage.sealed(rom), rom.length));
        NdsRomImage.put32(rom, 0x38, 0x03807e00L - 0xffL);
        assertFalse("An ARM7 binary past its WRAM", RomMetadata.plausibleNds(NdsRomImage.sealed(rom), rom.length));
        NdsRomImage.put32(rom, 0x38, 0x037f8000L);
        NdsRomImage.put32(rom, 0x3c, 0xffffffffL);
        assertFalse("A size that wraps", RomMetadata.plausibleNds(NdsRomImage.sealed(rom), rom.length));
    }
}
