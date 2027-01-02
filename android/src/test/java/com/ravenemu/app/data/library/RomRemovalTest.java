package com.ravenemu.app.data.library;

import android.graphics.Bitmap;
import com.ravenemu.app.data.saves.CheatList;
import com.ravenemu.app.data.saves.CheatRepository;
import com.ravenemu.app.data.saves.SaveRepository;
import com.ravenemu.app.data.saves.StateSlotRepository;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** A game taken out of the library: what goes, and what stays for its return. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class RomRemovalTest {
    private final File files = RuntimeEnvironment.getApplication().getFilesDir();

    @Test public void theRomItsEntryAndItsCoverGoAndThePlayersWorkStays() throws Exception {
        byte[] rom = rom(1), save = {1, 2, 3}, state = {4, 5, 6};
        RomLibrary.Entry game = RomLibrary.importRom(files, "Alpha.gb", rom);
        RomLibrary.Entry other = RomLibrary.importRom(files, "Bêta.gb", rom(2));
        CoverRepository.importImage(files, game.key, picture());
        CoverRepository.importImage(files, other.key, picture());
        SaveRepository.write(files, game.key, "srm", save);
        StateSlotRepository.write(files, game.key, 0, "test", state);
        CheatRepository.write(files, game.key, List.of(new CheatList.Cheat("Vies", "010138CD", true)));

        assertTrue(RomLibrary.remove(files, game.key));

        List<RomLibrary.Entry> left = RomLibrary.list(files);
        assertEquals(1, left.size());
        assertEquals(other.key, left.get(0).key);
        assertFalse(stored(game).exists());
        assertFalse(CoverRepository.exists(files, game.key));
        assertTrue("The other game keeps its file", stored(other).exists());
        assertTrue("and its cover", CoverRepository.exists(files, other.key));

        // The same ROM again, whatever its name: everything is back.
        RomLibrary.Entry back = RomLibrary.importRom(files, "Alpha (France).gb", rom);
        assertEquals(game.key, back.key);
        assertArrayEquals(rom, RomLibrary.readRom(files, back));
        assertArrayEquals(save, SaveRepository.read(files, back.key, "srm"));
        assertArrayEquals(state, StateSlotRepository.read(files, back.key, 0, "test"));
        assertEquals(1, CheatRepository.read(files, back.key).size());
    }

    @Test public void aGameThatIsNotListedRemovesNothing() throws Exception {
        RomLibrary.Entry game = RomLibrary.importRom(files, "Alpha.gb", rom(1));
        assertTrue(RomLibrary.remove(files, game.key));
        assertFalse(RomLibrary.remove(files, game.key));
        assertFalse(RomLibrary.remove(files, "../../shared_prefs/settings"));
        assertTrue(RomLibrary.list(files).isEmpty());
    }

    /** Its file already gone, a game still leaves the library. */
    @Test public void aGameWithoutItsFileIsRemovedToo() throws Exception {
        RomLibrary.Entry game = RomLibrary.importRom(files, "Alpha.gb", rom(1));
        assertTrue(stored(game).delete());
        assertTrue(RomLibrary.remove(files, game.key));
        assertTrue(RomLibrary.list(files).isEmpty());
    }

    /** Were the file still there, the game stays listed: nothing is left behind unseen. */
    @Test public void aFileThatCannotBeDeletedKeepsItsGameListed() throws Exception {
        RomLibrary.Entry game = RomLibrary.importRom(files, "Alpha.gb", rom(1));
        File path = stored(game);
        assertTrue(path.delete());
        // A folder that holds something cannot be deleted as a file.
        assertTrue(new File(path, "occupied").mkdirs());
        assertThrows(java.io.IOException.class, () -> RomLibrary.remove(files, game.key));
        assertEquals(1, RomLibrary.list(files).size());
    }

    private File stored(RomLibrary.Entry game) {
        return new File(files, "native-library/" + game.key + ".rom");
    }

    private static byte[] rom(int id) {
        byte[] rom = new byte[0x180];
        rom[0x134] = (byte) id;
        return rom;
    }

    private static byte[] picture() {
        Bitmap bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, png);
        bitmap.recycle();
        return png.toByteArray();
    }
}
