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
