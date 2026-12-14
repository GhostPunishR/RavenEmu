package com.ravenemu.app.ui.player;

import android.content.Intent;
import android.content.res.Configuration;
import android.opengl.GLSurfaceView;
import android.os.Looper;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.FakeHttp;
import com.ravenemu.app.ui.player.PlayerActivityTest.FakeNative;
import com.ravenemu.app.ui.player.PlayerActivityTest.QueuedGl;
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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w320dp-h568dp-mdpi",
        shadows = {QueuedGl.class, FakeNative.class, FakeAchievements.class, ClearSealer.class, FakeHttp.class})
public final class PlayerRotationTest {
    @Test public void turningBothWaysKeepsTheSameSurfaceAndRunningGame() throws Exception {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        android.app.Application app = RuntimeEnvironment.getApplication();
        String key = RomLibrary.importRom(app.getFilesDir(), "Rotation.gb", new byte[0x180]).key;
        Intent intent = new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, key);
        ActivityController<PlayerActivity> controller = Robolectric.buildActivity(PlayerActivity.class, intent)
                .create().start().resume().visible();
        try {
            PlayerActivity activity = controller.get();
            activity.onWindowFocusChanged(true);
            GLSurfaceView surface = activity.surface;
            pump(surface);
            assertEquals(key, activity.activeSaveKey);
            byte[] progress = {7, 8, 9};
            FakeNative.state = progress;
            Configuration portrait = new Configuration(activity.getResources().getConfiguration());
            Configuration landscape = new Configuration(portrait);
            landscape.orientation = Configuration.ORIENTATION_LANDSCAPE;
            landscape.screenWidthDp = portrait.screenHeightDp;
            landscape.screenHeightDp = portrait.screenWidthDp;

            controller.configurationChange(landscape);
            assertSame(activity, controller.get());
            assertSame(surface, activity.surface);
            assertNotNull(activity.classicLandscapePicture);
            assertTrue(activity.classicLandscapePicture.leftMargin > 0);
            pump(surface);

            controller.configurationChange(portrait);
            assertSame(activity, controller.get());
            assertSame(surface, activity.surface);
            assertNull(activity.classicLandscapePicture);
            pump(surface);
            assertEquals(1, FakeNative.opens);
            assertFalse(FakeNative.closed);
            assertSame(progress, FakeNative.state);
        } finally {
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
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
