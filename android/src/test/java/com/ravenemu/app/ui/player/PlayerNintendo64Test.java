package com.ravenemu.app.ui.player;

import android.content.Intent;
import android.opengl.GLSurfaceView;
import android.os.Looper;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.bridge.NativeAchievements;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.data.library.N64RomImage;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.data.skins.DeltaSkinFixtures;
import com.ravenemu.app.data.skins.DeltaSkins;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.FakeHttp;
import com.ravenemu.app.settings.AchievementAccount;
import com.ravenemu.app.settings.ConsoleSettings;
import com.ravenemu.app.settings.ControlLayout;
import com.ravenemu.app.settings.PlaybackSettings;
import java.io.ByteArrayInputStream;
import java.io.File;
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
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** A Nintendo 64 game in the player: read from its checked file, played with
 * its own controls, analog sticks included, its accessory chosen in the
 * settings, and followed by RetroAchievements without its bytes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w411dp-h786dp-mdpi",
        shadows = {QueuedGl.class, FakeNative.class, FakeAchievements.class, ClearSealer.class, FakeHttp.class})
public final class PlayerNintendo64Test {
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

    @Test public void anN64GameOpensFromItsFileWithItsOwnControls() throws Exception {
        ControlLayout.DEFAULT.with(1, 30f, 0f).save(app, "gba", false);
        ControlLayout.DEFAULT.with(9, 6f, -8f).save(app, "n64", false);
        RomLibrary.Entry entry = importRom("Démo.v64", N64RomImage.ordered(N64RomImage.of(1), N64RomImage.V64));
        PlayerActivity activity = open(entry);
        assertEquals(entry.key, activity.activeSaveKey);
        assertEquals("n64", FakeNative.openCore);
        assertEquals("n64", activity.activeCore);
        assertEquals(new File(app.getFilesDir(), "native-library/" + entry.key + ".rom").getAbsolutePath(),
                FakeNative.openFile);
        assertArrayEquals(new String[]{"ravenemu_n64_accessory_1", "controller_pak"}, FakeNative.openOptions);
        for (String name : new String[]{"Stick analogique", "Boutons C", "Z", "L", "R"})
            assertEquals(name, View.VISIBLE, labelled(activity, name).getVisibility());
        for (String name : new String[]{"SELECT", "X", "Y", "Écran tactile"})
            assertEquals(name, View.GONE, labelled(activity, name).getVisibility());
        ControlLayout places = activity.gameControls.controlLayout();
        assertEquals("The places chosen for this console", 6f, places.dx(9), 0f);
        assertEquals("Not those of the others", 0f, places.dx(1), 0f);
    }

    @Test public void theTouchStickWinsOverTheControllersWhileItIsTilted() throws Exception {
        PlayerActivity activity = open(importRom("Démo.z64", N64RomImage.of(2)));
        assertTrue(activity.dispatchGenericMotionEvent(joystick(-1f, 0f, 0f, 1f, 1f)));
        assertArrayEquals(new float[]{-1f, 0f, 0f, 1f}, FakeNative.sticks, .001f);
        assertEquals("The left trigger, as an axis", NativeBridge.L2, FakeNative.buttons);
        activity.inputPart.setTouchStick(.5f, .25f);
        assertArrayEquals(new float[]{.5f, .25f, 0f, 1f}, FakeNative.sticks, .001f);
        activity.inputPart.setTouchStick(0f, 0f);
        assertArrayEquals(new float[]{-1f, 0f, 0f, 1f}, FakeNative.sticks, .001f);
        assertTrue(activity.onKeyDown(KeyEvent.KEYCODE_BUTTON_A,
                new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A)));
        assertEquals("The lower button is A, RavenN64's B", NativeBridge.L2 | NativeBridge.B, FakeNative.buttons);

        // Paused, everything is let go, and the stick waits for a new touch.
        activity.inputPart.setTouchStick(1f, 0f);
        activity.inputPart.releaseInput();
        assertArrayEquals(new float[4], FakeNative.sticks, 0f);
        assertEquals(0, activity.gamepad.mask());
        // Switched off, the controller holds nothing any more.
        activity.dispatchGenericMotionEvent(joystick(1f, 0f, 0f, 0f, 0f));
        activity.inputPart.controllerRemoved(3);
        assertArrayEquals(new float[4], FakeNative.sticks, 0f);
    }

    @Test public void theRumblePakIsSwappedDuringTheGame() throws Exception {
        PlayerActivity activity = open(importRom("Démo.n64", N64RomImage.ordered(N64RomImage.of(3), N64RomImage.N64)));
        ConsoleSettings.DEFAULTS.withN64Accessory(ConsoleSettings.RUMBLE_PAK).save(app);
        controller.pause().resume();
        pump(activity.surface);
        assertArrayEquals(new String[]{"ravenemu_n64_accessory_1", "rumble_pak"}, FakeNative.liveOptions);
    }

    /** RavenEmu reads no N64 skin yet: a chosen Game Boy one stays out of it. */
    @Test public void aSkinOfAnotherConsoleLeavesTheControlsInPlace() throws Exception {
        assertNull(DeltaSkins.console("n64"));
        File work = new File(app.getCacheDir(), "skin-work");
        assertTrue(work.isDirectory() || work.mkdirs());
        DeltaSkinFixtures.installDs(DeltaSkins.root(app), work, "DS");
        app.getSharedPreferences(PlaybackSettings.PREFERENCES, 0).edit()
                .putString("skins.selected.nds", DeltaSkinFixtures.DS_IDENTIFIER)
                .putString("skins.selected.gb_gbc", DeltaSkinFixtures.DS_IDENTIFIER).commit();
        PlayerActivity activity = open(importRom("Démo.z64", N64RomImage.of(4)));
        PlayerActivity.SKINS.submit(() -> {}).get(5, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
        assertNull(activity.skinView.configuration());
        assertEquals(View.VISIBLE, activity.gameControls.getVisibility());
        assertEquals(View.VISIBLE, activity.header.getVisibility());
    }

    @Test public void aSignedInAccountFollowsAnN64GameWithoutReadingItsBytes() throws Exception {
        new AchievementAccount("Raven", "TOKEN-1", "Raven Rouge", "", 34, 12).save(app);
        open(importRom("Démo succès.z64", N64RomImage.of(5)));
        assertEquals("Raven", FakeAchievements.startUser);
        assertEquals(NativeAchievements.NINTENDO_64, FakeAchievements.startConsole);
        assertEquals("Hashed natively from the file the core mapped", -1, FakeAchievements.startRomLength);
    }

    private RomLibrary.Entry importRom(String title, byte[] rom) throws Exception {
        return RomLibrary.importRom(app.getFilesDir(), title, new ByteArrayInputStream(rom));
    }

    private PlayerActivity open(RomLibrary.Entry entry) throws Exception {
        controller = Robolectric.buildActivity(PlayerActivity.class,
                new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, entry.key))
                .create().start().resume().visible();
        PlayerActivity activity = controller.get();
        activity.onWindowFocusChanged(true);
        pump(activity.surface);
        return activity;
    }

    private static View labelled(PlayerActivity activity, String name) {
        GameControlsView controls = activity.gameControls;
        for (int i = 0; i < controls.getChildCount(); i++)
            if (name.contentEquals(controls.getChildAt(i).getContentDescription())) return controls.getChildAt(i);
        throw new AssertionError("Missing control: " + name);
    }

    private static MotionEvent joystick(float x, float y, float rightX, float rightY, float leftTrigger) {
        MotionEvent.PointerProperties[] properties = {new MotionEvent.PointerProperties()};
        properties[0].toolType = MotionEvent.TOOL_TYPE_UNKNOWN;
        MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
        coords[0].setAxisValue(MotionEvent.AXIS_X, x);
        coords[0].setAxisValue(MotionEvent.AXIS_Y, y);
        coords[0].setAxisValue(MotionEvent.AXIS_Z, rightX);
        coords[0].setAxisValue(MotionEvent.AXIS_RZ, rightY);
        coords[0].setAxisValue(MotionEvent.AXIS_LTRIGGER, leftTrigger);
        return MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 1, properties, coords, 0, 0, 1f, 1f, 0, 0,
                InputDevice.SOURCE_JOYSTICK, 0);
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
