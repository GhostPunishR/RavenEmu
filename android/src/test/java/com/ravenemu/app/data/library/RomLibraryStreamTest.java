package com.ravenemu.app.data.library;

import com.ravenemu.app.data.saves.SaveRepository;
import com.ravenemu.app.data.saves.SaveTransfer;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** A Nintendo DS or Nintendo 64 game is copied from a stream into the library
 * and played from its file, never whole in memory. Robolectric for AtomicFile. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class RomLibraryStreamTest {
    private final File files = RuntimeEnvironment.getApplication().getFilesDir();

    private static InputStream stream(byte[] rom) {
        return new ByteArrayInputStream(rom);
    }

    private String[] staging() {
        String[] left = new File(files, "native-library").list((dir, name) -> name.endsWith(".part"));
        return left == null ? new String[0] : left;
    }

    @Test public void aDsGameIsCopiedFromAStreamAndCheckedAsItsFile() throws Exception {
        byte[] rom = NdsRomImage.of(1);
        RomLibrary.Entry entry = RomLibrary.importRom(files, "Démo (Europe).nds", stream(rom));
        assertEquals("nds", entry.system);
        assertEquals(rom.length, entry.size);
        assertEquals("RAVEN DS", entry.cartridgeTitle);
        assertEquals("The key a game in memory would have", SaveRepository.keyFor("nds", rom), entry.key);
        assertEquals(1, RomLibrary.list(files).size());
        assertEquals("Démo (Europe).nds", RomLibrary.list(files).get(0).title);

        File file = RomLibrary.verifiedFile(files, entry);
        assertArrayEquals(rom, Files.readAllBytes(file.toPath()));
        assertEquals(SaveTransfer.sha256(rom), RomLibrary.sha256(files, entry));
        assertEquals("No copy left behind", 0, staging().length);
    }

    /** Its twenty-letter title outlives the index; its file keeps its byte order. */
    @Test public void anN64GameIsKeptAsItsFileIs() throws Exception {
        byte[] rom = N64RomImage.of(1);
        System.arraycopy("RAVEN TWENTY LETTERS".getBytes("US-ASCII"), 0, rom, 0x20, 20);
        byte[] file = N64RomImage.ordered(rom, N64RomImage.V64);
        RomLibrary.Entry entry = RomLibrary.importRom(files, "Démo (Europe).v64", stream(file));
        assertEquals("n64", entry.system);
        assertEquals("RAVEN TWENTY LETTERS", RomLibrary.list(files).get(0).cartridgeTitle);
        assertArrayEquals(file, Files.readAllBytes(RomLibrary.verifiedFile(files, entry).toPath()));
        try {
            RomLibrary.importRom(files, "Faux.z64", stream(new byte[N64RomImage.SIZE]));
            fail();
        } catch (RomLibrary.InvalidRom expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("Nintendo 64"));
        }
        assertEquals(1, RomLibrary.list(files).size());
        assertEquals(0, staging().length);
    }

    /** Beyond the console's largest cartridge, the copy stops there. */
    @Test public void anN64GameLargerThanItsLargestCartridgeIsRefused() throws Exception {
        InputStream endless = new InputStream() {
            @Override public int read() { return 0x80; }
            @Override public int read(byte[] buffer, int offset, int length) {
                java.util.Arrays.fill(buffer, offset, offset + length, (byte) 0x80);
                return length;
            }
        };
        try {
            RomLibrary.importRom(files, "Sans fin.z64", endless);
            fail();
        } catch (RomLibrary.InvalidRom expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("64 Mio"));
        }
        assertTrue(RomLibrary.list(files).isEmpty());
        assertEquals(0, staging().length);
    }

    @Test public void aDamagedFileIsNotPlayed() throws Exception {
        byte[] rom = NdsRomImage.of(2);
        RomLibrary.Entry entry = RomLibrary.importRom(files, "Démo.nds", stream(rom));
        File file = new File(files, "native-library/" + entry.key + ".rom");
        byte[] damaged = rom.clone();
        damaged[0x400] ^= 1;
        Files.write(file.toPath(), damaged);
        try { RomLibrary.verifiedFile(files, entry); fail(); } catch (IOException expected) {}
        Files.write(file.toPath(), new byte[]{1});
        try { RomLibrary.verifiedFile(files, entry); fail(); } catch (IOException expected) {}
        assertTrue(file.delete());
        try { RomLibrary.sha256(files, entry); fail(); } catch (IOException expected) {}
    }

    @Test public void aWrongHeaderIsRefusedAndLeavesNothing() throws Exception {
        byte[] rom = NdsRomImage.of(3);
        rom[0x15e] ^= 1;
        try {
            RomLibrary.importRom(files, "Faux.nds", stream(rom));
            fail();
        } catch (RomLibrary.InvalidRom expected) {
            assertTrue(expected.getMessage().contains("en-tête"));
        }
        try {
            RomLibrary.importRom(files, "Vide.nds", stream(new byte[0]));
            fail();
        } catch (RomLibrary.InvalidRom expected) {}
        try {
            RomLibrary.importRom(files, "Pas un jeu DS.gba", stream(NdsRomImage.of(3)));
            fail();
        } catch (RomLibrary.InvalidRom expected) {}
        assertTrue(RomLibrary.list(files).isEmpty());
        assertEquals(0, staging().length);
    }

    @Test public void aSourceThatFailsIsUnreadableAndLeavesNothing() throws Exception {
        InputStream failing = new InputStream() {
            int read;
            @Override public int read() throws IOException {
                if (++read > 0x300) throw new IOException("Document retiré");
                return 0;
            }
        };
        try {
            RomLibrary.importRom(files, "Coupé.nds", failing);
            fail();
        } catch (RomLibrary.UnreadableRom expected) {}
        assertTrue(RomLibrary.list(files).isEmpty());
        assertEquals(0, staging().length);
    }

    @Test public void aDsGameIsNeverReadWholeIntoMemory() throws Exception {
        try {
            RomLibrary.importRom(files, "Démo.nds", NdsRomImage.of(4));
            fail();
        } catch (IOException expected) {}
        assertTrue(RomLibrary.list(files).isEmpty());
    }

    @Test public void theSameGameAgainKeepsItsTitleAndRepairsADamagedCopy() throws Exception {
        byte[] rom = NdsRomImage.of(5);
        RomLibrary.Entry entry = RomLibrary.importRom(files, "Original.nds", stream(rom));
        SaveRepository.write(files, entry.key, "srm", new byte[]{1, 2});

        RomLibrary.ImportResult again = RomLibrary.storeRom(files, "Autre nom.nds", stream(rom));
        assertEquals(RomLibrary.Change.DUPLICATE, again.change);
        assertEquals("Original.nds", again.entry.title);

        File file = new File(files, "native-library/" + entry.key + ".rom");
        byte[] damaged = rom.clone();
        damaged[0x400] ^= 1;
        Files.write(file.toPath(), damaged);
        assertEquals("Same length, other bytes", RomLibrary.Change.REPAIRED,
                RomLibrary.storeRom(files, "Copie.nds", stream(rom)).change);
        assertTrue(file.delete());
        assertEquals(RomLibrary.Change.REPAIRED, RomLibrary.storeRom(files, "Copie.nds", stream(rom)).change);
        assertArrayEquals(rom, Files.readAllBytes(RomLibrary.verifiedFile(files, entry).toPath()));
        assertEquals(1, RomLibrary.list(files).size());
        assertArrayEquals(new byte[]{1, 2}, SaveRepository.read(files, entry.key, "srm"));
        assertEquals(0, staging().length);
    }
}
