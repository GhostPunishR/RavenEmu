package com.ravenemu.app.ui.player;

import android.content.Intent;
import android.graphics.Insets;
import android.opengl.GLSurfaceView;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.bridge.NativeAchievements;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.data.library.NdsRomImage;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.data.skins.DeltaSkin;
import com.ravenemu.app.data.skins.DeltaSkinFixtures;
import com.ravenemu.app.data.skins.DeltaSkins;
import com.ravenemu.app.settings.AchievementAccount;
import com.ravenemu.app.settings.ConsoleSettings;
import com.ravenemu.app.settings.PlaybackSettings;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.FakeHttp;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** A Nintendo DS game in the player: the core reads it from its checked file,
 * the controls gain X, Y and the touch screen, a DS Delta skin, when one is
 * chosen, takes their place with its own touch screen, and RetroAchievements
 * follows it without the game's bytes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w320dp-h568dp-mdpi",
        shadows = {QueuedGl.class, FakeNative.class, FakeAchievements.class, ClearSealer.class, FakeHttp.class})
public final class PlayerNintendoDsTest {
    @Test public void aDsGameOpensFromItsFileWithItsControlsAndTouchScreen() throws Exception {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        android.app.Application app = RuntimeEnvironment.getApplication();
        RomLibrary.Entry entry = RomLibrary.importRom(app.getFilesDir(), "Démo tactile.nds",
                new ByteArrayInputStream(NdsRomImage.of(1)));
        Intent intent = new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, entry.key);
        ActivityController<PlayerActivity> controller = Robolectric.buildActivity(PlayerActivity.class, intent)
                .create().start().resume().visible();
        try {
            PlayerActivity activity = controller.get();
            activity.onWindowFocusChanged(true);
            pump(activity.surface);
            assertEquals(entry.key, activity.activeSaveKey);
            assertEquals("nds", FakeNative.openCore);
            assertEquals(new File(app.getFilesDir(), "native-library/" + entry.key + ".rom").getAbsolutePath(),
                    FakeNative.openFile);
            assertArrayEquals("Two screens, one above the other, and a console in French",
                    new String[]{"ravenemu_nds_screen_layout", "top_bottom", "ravenemu_nds_language", "fr"},
                    FakeNative.openOptions);
            assertEquals("nds", activity.activeCore);
            assertEquals(View.VISIBLE, activity.gameControls.getVisibility());
            assertEquals("The bar over the classic controls", View.VISIBLE, activity.header.getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "X").getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "Y").getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "L").getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "Écran tactile").getVisibility());
            assertEquals("Démo tactile", activity.gameTitle.getText().toString());

            // The stylus reaches the core through the same gate as the buttons.
            activity.inputPart.setTouch(true, 0.5f, 0.75f);
            activity.inputPart.setTouch(false, 0f, 0f);
            assertEquals(java.util.List.of("0.500,0.750", "up"), FakeNative.touches);

            // Side by side, chosen during the game: the overlay's corner follows.
            layOut(activity);
            android.graphics.Rect stacked = activity.achievementOverlay.pictureRect();
            assertEquals(1.5, (double) stacked.height() / stacked.width(), 0.02);
            ConsoleSettings.DEFAULTS.withNdsLayout(ConsoleSettings.NDS_LEFT_RIGHT).withNdsLanguage(1).save(app);
            controller.pause().resume();
            pump(activity.surface);
            layOut(activity);
            assertArrayEquals(new String[]{"ravenemu_nds_screen_layout", "left_right"}, FakeNative.liveOptions);
            android.graphics.Rect wide = activity.achievementOverlay.pictureRect();
            assertEquals(0.375, (double) wide.height() / wide.width(), 0.02);
        } finally {
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
    }

    @Test public void aChosenDsSkinTakesTheControlsPlaceAndItsTouchScreenIsTheStylus() throws Exception {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        android.app.Application app = RuntimeEnvironment.getApplication();
        File work = new File(app.getCacheDir(), "skin-work");
        assertTrue(work.isDirectory() || work.mkdirs());
        DeltaSkinFixtures.installDs(DeltaSkins.root(app), work, "DS");
        app.getSharedPreferences(PlaybackSettings.PREFERENCES, 0).edit()
                .putString("skins.selected.nds", DeltaSkinFixtures.DS_IDENTIFIER).commit();
        ConsoleSettings.DEFAULTS.withNdsLayout(ConsoleSettings.NDS_BOTTOM_TOP).save(app);
        DeltaSkinView.Renderer previous = DeltaSkinView.renderer;
        DeltaSkinView.renderer = (pdf, sha, kind, w, h) ->
                android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        RomLibrary.Entry entry = RomLibrary.importRom(app.getFilesDir(), "Démo.nds",
                new ByteArrayInputStream(NdsRomImage.of(4)));
        Intent intent = new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, entry.key);
        ActivityController<PlayerActivity> controller = Robolectric.buildActivity(PlayerActivity.class, intent)
                .create().start().resume().visible();
        try {
            PlayerActivity activity = controller.get();
            activity.onWindowFocusChanged(true);
            pump(activity.surface);
            settleSkin(activity);
            DeltaSkinView skin = activity.skinView;
            assertTrue(skin.ready());
            assertEquals("The skin replaces the touch controls", View.GONE, activity.gameControls.getVisibility());
            assertEquals("A DS skin with its own Menu takes the bar's place", View.GONE,
                    activity.header.getVisibility());
            View root = (View) activity.skinStage.getParent();
            phoneBars(root);
            assertEquals("And the phone's bars' place", 0, root.getPaddingTop() + root.getPaddingBottom());
            assertEquals(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
                    activity.getWindow().getInsetsController().getSystemBarsBehavior());
            assertEquals("Under the camera too", WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS,
                    activity.getWindow().getAttributes().layoutInDisplayCutoutMode);
            assertEquals("The D-pad and the touch screen are kept from the back gesture", 2,
                    skin.getSystemGestureExclusionRects().size());
            pump(activity.surface);
            assertArrayEquals("The skin frames each screen: its own layout, whatever the settings say",
                    new String[]{"ravenemu_nds_screen_layout", "top_bottom"}, FakeNative.liveOptions);
            DeltaSkinLayout layout = skin.layout();
            assertEquals("The two screens in the skin's frame", Math.round(layout.gameArea.height()),
                    activity.pictureFrame.getLayoutParams().height);

            // The skin's touch screen (51, 164, 218 × 164 of 320 × 568) is the
            // lower screen: its middle is the picture's (0.5, 0.75).
            float sx = (float) (layout.panel.width() / 320), sy = (float) (layout.panel.height() / 568);
            float left = (float) layout.panel.left, top = (float) layout.panel.top;
            touchSkin(skin, MotionEvent.ACTION_DOWN, left + 160 * sx, top + 246 * sy);
            touchSkin(skin, MotionEvent.ACTION_MOVE, left + 40 * sx, top + 100 * sy);
            touchSkin(skin, MotionEvent.ACTION_UP, left + 40 * sx, top + 100 * sy);
            assertEquals("Kept on the screen while the finger slides off",
                    java.util.List.of("0.500,0.750", "0.000,0.500", "up"), FakeNative.touches);
            assertEquals("No button", 0, FakeNative.buttons);

            // X (203, 378, 51 × 51) is the DS's.
            touchSkin(skin, MotionEvent.ACTION_DOWN, left + 228 * sx, top + 403 * sy);
            assertEquals(NativeBridge.X, FakeNative.buttons & NativeBridge.X);
            touchSkin(skin, MotionEvent.ACTION_UP, left + 228 * sx, top + 403 * sy);
            assertEquals(0, FakeNative.buttons);
            assertEquals("A button is no stylus", 3, FakeNative.touches.size());

            // A pause lifts the stylus.
            touchSkin(skin, MotionEvent.ACTION_DOWN, left + 160 * sx, top + 246 * sy);
            skin.setEnabled(false);
            assertEquals("up", FakeNative.touches.get(FakeNative.touches.size() - 1));

            FakeNative.liveOptions = null;
            controller.pause().resume();
            pump(activity.surface);
            settleSkin(activity);
            assertArrayEquals("Still its own layout, back from the settings",
                    new String[]{"ravenemu_nds_screen_layout", "top_bottom"}, FakeNative.liveOptions);

            activity.skinPart.showClassicControls();
            assertEquals("The bar back with the classic controls", View.VISIBLE, activity.header.getVisibility());
            phoneBars(root);
            assertEquals("Under the phone's status bar", 24, root.getPaddingTop());
            assertEquals("Above its navigation", 48, root.getPaddingBottom());
            pump(activity.surface);
            assertArrayEquals("And the chosen layout", new String[]{"ravenemu_nds_screen_layout", "bottom_top"},
                    FakeNative.liveOptions);
        } finally {
            DeltaSkinView.renderer = previous;
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
    }

    /** As in Delta: a DS skin takes the bar's place only when every
     * representation of the orientation opens the game menu itself. */
    @Test public void onlyADsSkinWithItsOwnMenuTakesTheBarsPlace() throws Exception {
        String manifest = DeltaSkinFixtures.dsManifest("DS");
        DeltaSkin.Representation menu = DeltaSkin.parse(manifest).portrait(DeltaSkin.Kind.STANDARD);
        DeltaSkin.Representation none = DeltaSkin.parse(manifest.replace(
                "{\"inputs\":[\"menu\"],\"frame\":{\"x\":8,\"y\":533,\"width\":21,\"height\":21}},", ""))
                .portrait(DeltaSkin.Kind.STANDARD);
        assertTrue(PlayerSkins.takesTheBar(DeltaSkin.Console.NDS, List.of(menu)));
        assertFalse("One without a Menu keeps the bar", PlayerSkins.takesTheBar(DeltaSkin.Console.NDS, List.of(menu, none)));
        assertFalse(PlayerSkins.takesTheBar(DeltaSkin.Console.NDS, List.of()));
        assertFalse("The other consoles keep the beta's bar", PlayerSkins.takesTheBar(DeltaSkin.Console.GB_GBC, List.of(menu)));
        assertFalse(PlayerSkins.takesTheBar(DeltaSkin.Console.GBA, List.of(menu)));
    }

    @Test public void aDamagedDsFileIsNotOpened() throws Exception {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        android.app.Application app = RuntimeEnvironment.getApplication();
        RomLibrary.Entry entry = RomLibrary.importRom(app.getFilesDir(), "Démo.nds",
                new ByteArrayInputStream(NdsRomImage.of(2)));
        byte[] damaged = NdsRomImage.of(3);
        java.nio.file.Files.write(new File(app.getFilesDir(), "native-library/" + entry.key + ".rom").toPath(),
                damaged);
        Intent intent = new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, entry.key);
        ActivityController<PlayerActivity> controller = Robolectric.buildActivity(PlayerActivity.class, intent)
                .create().start().resume().visible();
        try {
            PlayerActivity activity = controller.get();
            activity.onWindowFocusChanged(true);
            pump(activity.surface);
            assertEquals(0, FakeNative.opens);
            assertNull(activity.activeSaveKey);
        } finally {
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
    }

    @Test public void aSignedInAccountFollowsADsGameWithoutReadingItsBytes() throws Exception {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        android.app.Application app = RuntimeEnvironment.getApplication();
        new AchievementAccount("Raven", "TOKEN-1", "Raven Rouge", "", 34, 12).save(app);
        RomLibrary.Entry entry = RomLibrary.importRom(app.getFilesDir(), "Démo succès.nds",
                new ByteArrayInputStream(NdsRomImage.of(5)));
        Intent intent = new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, entry.key);
        ActivityController<PlayerActivity> controller = Robolectric.buildActivity(PlayerActivity.class, intent)
                .create().start().resume().visible();
        try {
            PlayerActivity activity = controller.get();
            activity.onWindowFocusChanged(true);
            pump(activity.surface);
            assertEquals(entry.key, activity.activeSaveKey);
            assertEquals("Raven", FakeAchievements.startUser);
            assertEquals(NativeAchievements.NINTENDO_DS, FakeAchievements.startConsole);
            assertEquals("Hashed natively from the file the core mapped", -1, FakeAchievements.startRomLength);

            // "Réessayer" starts it again, still without reading the game.
            FakeAchievements.startConsole = 0;
            activity.achievementPart.restartAchievements();
            pump(activity.surface);
            assertEquals(NativeAchievements.NINTENDO_DS, FakeAchievements.startConsole);
            assertEquals(-1, FakeAchievements.startRomLength);
        } finally {
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
    }

    private static View labelled(PlayerActivity activity, String name) {
        GameControlsView controls = activity.gameControls;
        for (int i = 0; i < controls.getChildCount(); i++) {
            View child = controls.getChildAt(i);
            if (name.contentEquals(child.getContentDescription())) return child;
        }
        throw new AssertionError("Missing control: " + name);
    }

    /** A phone's status bar, 24 high, and its three-button navigation, 48. */
    private static void phoneBars(View root) {
        root.dispatchApplyWindowInsets(new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 48)).build());
    }

    /** The skin read, laid out on the whole screen and drawn. */
    private static void settleSkin(PlayerActivity activity) throws Exception {
        java.util.concurrent.ExecutorService skins = PlayerActivity.SKINS;
        for (int i = 0; i < 3; i++) {
            skins.submit(() -> {}).get(5, TimeUnit.SECONDS);
            shadowOf(Looper.getMainLooper()).idle();
            layOut(activity);
            DeltaSkinView.RENDER.submit(() -> {}).get(5, TimeUnit.SECONDS);
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    private static void layOut(PlayerActivity activity) {
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(568, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 320, 568);
    }

    private static void touchSkin(View skin, int action, float x, float y) {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
        try { skin.dispatchTouchEvent(event); } finally { event.recycle(); }
    }

    private static void pump(GLSurfaceView surface) throws Exception {
        QueuedGl gl = Shadow.extract(surface);
        for (int i = 0; i < 5; i++) {
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
            gl.drain();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
