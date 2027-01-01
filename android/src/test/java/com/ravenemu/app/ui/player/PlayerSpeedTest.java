package com.ravenemu.app.ui.player;

import android.content.Intent;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import android.widget.TextView;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.data.library.N64RomImage;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.FakeHttp;
import com.ravenemu.app.settings.PlaybackSettings;
import java.io.ByteArrayInputStream;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Fast forward in the player, from each of its controls, and the speed shown
 * over the picture. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w411dp-h786dp-mdpi",
        shadows = {QueuedGl.class, FakeNative.class, FakeAchievements.class, ClearSealer.class, FakeHttp.class})
public final class PlayerSpeedTest {
    private static final long SECOND = 1_000_000_000L;
    private android.app.Application app;
    private ActivityController<PlayerActivity> controller;

    @Before public void prepare() {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        app = RuntimeEnvironment.getApplication();
    }

    @After public void close() throws Exception {
        if (controller != null) controller.pause().stop().destroy();
        SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
    }

    @Test public void theBarsButtonTurnsFastForwardOnAndOffAndThePictureShowsTheSpeed() throws Exception {
        PlayerActivity activity = open(intent("Libre.gb", new byte[0x180]));
        View button = find(activity.getWindow().getDecorView(), "Avance rapide");
        assertTrue(button.isShown());
        assertEquals("", speed(activity));
        button.performClick();
        pump(activity);
        assertTrue(FakeNative.fastForward);
        assertEquals("Arrêter l'avance rapide", button.getContentDescription());
        assertEquals("»", speed(activity));
        // 239 frames in the second after the first picture: four times 59.73.
        measure(activity, 4, 60, 239, SECOND);
        assertEquals("»  ×4", speed(activity));
        // A pause is not a slow game: counted again from the next picture.
        activity.speedPart.drawn(0, false, 5 * SECOND);
        measure(activity, 0, 8 * SECOND, 149, SECOND);
        assertEquals("»  ×2,5", speed(activity));

        button.performClick();
        pump(activity);
        assertFalse(FakeNative.fastForward);
        assertEquals("Avance rapide", button.getContentDescription());
        assertEquals("", speed(activity));
        measure(activity, 0, 20 * SECOND, 60, SECOND);
        assertEquals("Nothing to show at the normal speed", "", speed(activity));
    }

    @Test public void theMenusSwitchDoesTheSameAndShowsIt() throws Exception {
        PlayerActivity activity = open(intent("Libre.gba", new byte[0x200]));
        activity.menuPart.togglePlayerMenu();
        pump(activity);
        Switch control = menuSwitch();
        assertFalse(control.isChecked());
        control.performClick();
        pump(activity);
        assertTrue(FakeNative.fastForward);
        assertTrue(activity.speedPart.fastForward());
        assertTrue("The menu stays open, as in the beta", activity.playerMenu.isShowing());
        activity.playerMenu.dismiss();
        pump(activity);
        assertTrue("Still on once the game resumes", FakeNative.fastForward);
        // Opened again, the menu shows what runs.
        activity.menuPart.togglePlayerMenu();
        pump(activity);
        assertTrue(menuSwitch().isChecked());
        menuSwitch().performClick();
        pump(activity);
        assertFalse(FakeNative.fastForward);
    }

    @Test public void theRightSticksClickTurnsItWhereTheConsoleLeavesItFree() throws Exception {
        PlayerActivity activity = open(intent("Libre.gb", new byte[0x180]));
        assertTrue(activity.onKeyDown(KeyEvent.KEYCODE_BUTTON_THUMBR, key(KeyEvent.ACTION_DOWN, 0)));
        // Held, it repeats: one press, one change.
        assertTrue(activity.onKeyDown(KeyEvent.KEYCODE_BUTTON_THUMBR, key(KeyEvent.ACTION_DOWN, 1)));
        assertTrue(activity.onKeyUp(KeyEvent.KEYCODE_BUTTON_THUMBR, key(KeyEvent.ACTION_UP, 0)));
        pump(activity);
        assertTrue(FakeNative.fastForward);
        assertEquals("No button for the game", 0, FakeNative.buttons);
    }

    @Test public void onTheNintendo64TheRightSticksClickStaysTheGames() throws Exception {
        PlayerActivity activity = open(intent("Démo.z64", N64RomImage.of(1)));
        assertTrue(activity.onKeyDown(KeyEvent.KEYCODE_BUTTON_THUMBR, key(KeyEvent.ACTION_DOWN, 0)));
        pump(activity);
        assertEquals(NativeBridge.R3, FakeNative.buttons);
        assertFalse(FakeNative.fastForward);
        find(activity.getWindow().getDecorView(), "Avance rapide").performClick();
        pump(activity);
        assertTrue(FakeNative.fastForward);
    }

    @Test public void linkedGamesHaveNoFastForward() throws Exception {
        byte[] other = new byte[0x180];
        other[0x134] = 'B';
        String second = importRom("Autre.gb", other);
        PlayerActivity activity = open(intent("Libre.gb", new byte[0x180])
                .putExtra(PlayerActivity.EXTRA_LINK_ROM_KEY, second));
        assertTrue(FakeNative.linked);
        assertNull(find(activity.getWindow().getDecorView(), "Avance rapide"));
        assertFalse(activity.speedPart.toggle());
        pump(activity);
        assertFalse(FakeNative.fastForward);
        assertEquals("", speed(activity));
    }

    @Test public void theCounterShowsHowFastTheGameRunsAndFollowsTheSettings() throws Exception {
        PlaybackSettings.DEFAULTS.withFrameCounter(true).save(app);
        PlayerActivity activity = open(intent("Libre.gb", new byte[0x180]));
        assertEquals("Not measured yet", "", speed(activity));
        measure(activity, 1, 60, 60, SECOND);
        assertEquals("60 FPS · 100 %", speed(activity));
        activity.speedPart.drawn(48, true, 60 + 2 * SECOND);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("48 FPS · 80 %", speed(activity));
        // Fast forward starts another count.
        activity.speedPart.toggle();
        pump(activity);
        assertEquals("»", speed(activity));
        measure(activity, 4, 10 * SECOND, 240, SECOND);
        assertEquals("»  240 FPS · 402 %", speed(activity));
        activity.speedPart.toggle();
        pump(activity);

        // Turned off in the settings, it goes on the way back to the game.
        PlaybackSettings.DEFAULTS.save(app);
        controller.pause().resume();
        pump(activity);
        measure(activity, 1, 20 * SECOND, 60, SECOND);
        assertEquals("", speed(activity));
    }

    @Test public void theRateIsMeasuredOverTheTimeItTook() {
        SpeedMeter meter = new SpeedMeter();
        assertEquals("The first picture starts the count", -1, meter.add(4, 100), 0);
        assertEquals(-1, meter.add(30, 100 + SECOND / 2), 0);
        assertEquals(40, meter.add(20, 100 + SECOND * 5 / 4), 1e-9);
        // The next second starts where the last one ended.
        assertEquals(-1, meter.add(30, 100 + SECOND * 2), 0);
        assertEquals(60, meter.add(30, 100 + SECOND * 9 / 4), 1e-9);
        meter.restart();
        assertEquals(-1, meter.add(50, 100 + SECOND * 9), 0);
        assertEquals("Nothing ran", 0, meter.add(0, 100 + SECOND * 10), 0);
    }

    @Test public void theSpeedIsWrittenAsItIs() {
        assertEquals("", PlayerSpeed.label(false, false, 60, 60));
        assertEquals("»", PlayerSpeed.label(true, false, -1, 60));
        assertEquals("»", PlayerSpeed.label(true, false, 60, 0));
        assertEquals("»  ×4", PlayerSpeed.label(true, false, 240.2, 60));
        assertEquals("»  ×1,7", PlayerSpeed.label(true, false, 102, 60));
        assertEquals("", PlayerSpeed.label(false, true, -1, 60));
        assertEquals("", PlayerSpeed.label(false, true, 0, 0));
        assertEquals("60 FPS · 100 %", PlayerSpeed.label(false, true, 59.73, 59.7275));
        assertEquals("41 FPS · 82 %", PlayerSpeed.label(false, true, 41, 50));
        assertEquals("»  239 FPS · 400 %", PlayerSpeed.label(true, true, 238.9, 59.7275));
    }

    /** The emulation thread's pictures: a first one of `first` frames at
     * `start`, then `frames` more within `elapsed`. */
    private static void measure(PlayerActivity activity, int first, long start, int frames, long elapsed) {
        activity.speedPart.drawn(first, true, start);
        activity.speedPart.drawn(frames, true, start + elapsed);
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** What is written over the picture, empty when nothing shows. */
    private static String speed(PlayerActivity activity) {
        for (int i = 0; i < activity.pictureFrame.getChildCount(); i++) {
            View child = activity.pictureFrame.getChildAt(i);
            if (child instanceof TextView)
                return child.getVisibility() == View.VISIBLE ? ((TextView) child).getText().toString() : "";
        }
        throw new AssertionError("No speed over the picture");
    }

    private static Switch menuSwitch() {
        View found = find(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "Avance rapide");
        assertTrue(String.valueOf(found), found instanceof Switch);
        return (Switch) found;
    }

    /** The view whose spoken label starts so. */
    private static View find(View view, String label) {
        CharSequence description = view.getContentDescription();
        if (description != null && description.toString().startsWith(label)) return view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            View found = find(((ViewGroup) view).getChildAt(i), label);
            if (found != null) return found;
        }
        return null;
    }

    private static KeyEvent key(int action, int repeat) {
        return new KeyEvent(0, 0, action, KeyEvent.KEYCODE_BUTTON_THUMBR, repeat);
    }

    private String importRom(String title, byte[] rom) throws Exception {
        // A Nintendo 64 game is read as a stream, a smaller cartridge whole.
        return title.endsWith(".z64")
                ? RomLibrary.importRom(app.getFilesDir(), title, new ByteArrayInputStream(rom)).key
                : RomLibrary.importRom(app.getFilesDir(), title, rom).key;
    }

    private Intent intent(String title, byte[] rom) throws Exception {
        return new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, importRom(title, rom));
    }

    private PlayerActivity open(Intent intent) throws Exception {
        controller = Robolectric.buildActivity(PlayerActivity.class, intent).create().start().resume().visible();
        PlayerActivity activity = controller.get();
        activity.onWindowFocusChanged(true);
        pump(activity);
        return activity;
    }

    private static void pump(PlayerActivity activity) throws Exception {
        QueuedGl gl = Shadow.extract(activity.surface);
        for (int i = 0; i < 5; i++) {
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
            gl.drain();
            shadowOf(Looper.getMainLooper()).idle();
        }
    }
}
