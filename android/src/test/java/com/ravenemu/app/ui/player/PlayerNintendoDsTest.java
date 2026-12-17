package com.ravenemu.app.ui.player;

import android.content.Intent;
import android.opengl.GLSurfaceView;
import android.os.Looper;
import android.view.View;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.data.library.NdsRomImage;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.FakeHttp;
import java.io.ByteArrayInputStream;
import java.io.File;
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
 * the controls gain X, Y and the touch screen, and no Delta skin stands in. */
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
            assertEquals("The core's defaults: two screens, one above the other", 0, FakeNative.openOptions.length);
            assertEquals("nds", activity.activeCore);
            assertEquals(View.VISIBLE, activity.gameControls.getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "X").getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "Y").getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "L").getVisibility());
            assertEquals(View.VISIBLE, labelled(activity, "Écran tactile").getVisibility());
            assertEquals("Démo tactile", activity.gameTitle.getText().toString());

            // The stylus reaches the core through the same gate as the buttons.
            activity.inputPart.setTouch(true, 0.5f, 0.75f);
            activity.inputPart.setTouch(false, 0f, 0f);
            assertEquals(java.util.List.of("0.500,0.750", "up"), FakeNative.touches);
        } finally {
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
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

    private static View labelled(PlayerActivity activity, String name) {
        GameControlsView controls = activity.gameControls;
        for (int i = 0; i < controls.getChildCount(); i++) {
            View child = controls.getChildAt(i);
            if (name.contentEquals(child.getContentDescription())) return child;
        }
        throw new AssertionError("Missing control: " + name);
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
