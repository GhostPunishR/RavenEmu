package com.ravenemu.app.ui.library;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import android.widget.TextView;
import com.ravenemu.app.data.library.NdsRomImage;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveRepository;
import com.ravenemu.app.settings.PlaybackSettings;
import com.ravenemu.app.ui.common.GameDetailsSheet;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** The game sheet's « Retirer de la bibliothèque ». */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "fr-rFR-w320dp-h568dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class GameRemovalUiTest {
    private static final String REMOVE = "Retirer de la bibliothèque";
    private final File files = RuntimeEnvironment.getApplication().getFilesDir();
    private ActivityController<HomeActivity> controller;

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
        RuntimeEnvironment.getApplication().getSharedPreferences(PlaybackSettings.PREFERENCES, 0).edit().clear().commit();
    }

    @Test public void aGameLeavesOnceConfirmedAndItsSaveStays() throws Exception {
        RomLibrary.Entry alpha = RomLibrary.importRom(files, "Alpha.gb", rom(1));
        RomLibrary.importRom(files, "Bêta.gb", rom(2));
        SaveRepository.write(files, alpha.key, "srm", new byte[]{7});
        HomeActivity activity = open();
        GridView grid = grid(activity);
        assertEquals(2, grid.getAdapter().getCount());

        Dialog sheet = showFirst(activity);
        text(sheet, REMOVE).performClick();
        AlertDialog cancelled = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue("It names the game", shadowOf(cancelled).getMessage().toString().startsWith("Alpha.gb"));
        cancelled.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idleIo(activity);
        assertTrue("The sheet is still there", sheet.isShowing());
        assertEquals(2, RomLibrary.list(files).size());

        text(sheet, REMOVE).performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idleIo(activity);
        assertFalse(sheet.isShowing());
        List<RomLibrary.Entry> left = RomLibrary.list(files);
        assertEquals(1, left.size());
        assertEquals("Bêta.gb", left.get(0).title);
        assertEquals("The library shows it at once", 1, grid.getAdapter().getCount());
        assertEquals("Jeu retiré : Alpha.gb", ShadowToast.getTextOfLatestToast());
        assertArrayEquals(new byte[]{7}, SaveRepository.read(files, alpha.key, "srm"));
    }

    /** Right under « Jouer » for a console without a link cable, and the last
     * game of the library like another. */
    @Test public void aNintendoDsGameHasItRightUnderPlay() throws Exception {
        RomLibrary.importRom(files, "Démo.nds", new ByteArrayInputStream(NdsRomImage.of(1)));
        HomeActivity activity = open();
        Dialog sheet = showFirst(activity);
        View play = text(sheet, "Jouer"), remove = text(sheet, REMOVE);
        ViewGroup panel = (ViewGroup) play.getParent();
        assertEquals(panel.indexOfChild(play) + 1, panel.indexOfChild(remove));
        remove.performClick();
        ((AlertDialog) ShadowDialog.getLatestDialog()).getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idleIo(activity);
        assertTrue(RomLibrary.list(files).isEmpty());
        assertEquals(0, grid(activity).getAdapter().getCount());
    }

    @Test public void theConfirmationGoesWithItsScreen() throws Exception {
        RomLibrary.importRom(files, "Alpha.gb", rom(1));
        text(showFirst(open()), REMOVE).performClick();
        Dialog confirmation = ShadowDialog.getLatestDialog();
        assertTrue(confirmation.isShowing());
        controller.pause().stop().destroy();
        controller = null;
        assertFalse(confirmation.isShowing());
        assertEquals(1, RomLibrary.list(files).size());
    }

    private HomeActivity open() throws Exception {
        controller = Robolectric.buildActivity(HomeActivity.class).setup();
        idleIo(controller.get());
        return controller.get();
    }

    private static Dialog showFirst(HomeActivity activity) {
        GridView grid = grid(activity);
        grid.performItemClick(grid.getAdapter().getView(0, null, grid), 0, 0);
        Dialog sheet = ShadowDialog.getLatestDialog();
        assertTrue(sheet instanceof GameDetailsSheet);
        return sheet;
    }

    /** The removal, then the library read again. */
    private static void idleIo(HomeActivity activity) throws Exception {
        ExecutorService io = ReflectionHelpers.getField(activity, "io");
        for (int i = 0; i < 2; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            io.submit(() -> {}).get(5, TimeUnit.SECONDS);
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private static GridView grid(HomeActivity activity) {
        return (GridView) find(activity.getWindow().getDecorView(), GridView.class::isInstance);
    }

    private static View text(Dialog dialog, String label) {
        View found = find(dialog.getWindow().getDecorView(),
                view -> view instanceof TextView && label.contentEquals(((TextView) view).getText()));
        assertNotNull(label, found);
        return found;
    }

    private static View find(View root, java.util.function.Predicate<View> match) {
        if (match.test(root)) return root;
        if (!(root instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) root;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = find(group.getChildAt(i), match);
            if (found != null) return found;
        }
        return null;
    }

    private static byte[] rom(int id) {
        byte[] rom = new byte[0x180];
        rom[0x134] = (byte) id;
        return rom;
    }
}
