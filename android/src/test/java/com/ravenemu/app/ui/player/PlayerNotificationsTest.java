package com.ravenemu.app.ui.player;

import android.app.NotificationManager;
import android.content.Intent;
import android.os.Process;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.DoNotDisturb;
import com.ravenemu.app.platform.FakeHttp;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** The phone's notifications and the player: quiet only while it is on
 * screen, and an emulation thread that other apps' work does not delay. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w411dp-h786dp-mdpi",
        shadows = {QueuedGl.class, FakeNative.class, FakeAchievements.class, ClearSealer.class, FakeHttp.class})
public final class PlayerNotificationsTest {
    @Test public void theOtherAppsAreQuietWhileThePlayerIsOnScreen() throws Exception {
        FakeNative.reset();
        FakeAchievements.reset();
        FakeHttp.reset();
        android.app.Application app = RuntimeEnvironment.getApplication();
        NotificationManager manager = app.getSystemService(NotificationManager.class);
        shadowOf(manager).setNotificationPolicyAccessGranted(true);
        manager.setNotificationPolicy(new NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA, 0, 0));
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        DoNotDisturb.setWanted(app, true);
        RomLibrary.Entry entry = RomLibrary.importRom(app.getFilesDir(), "Libre.gb", new byte[0x180]);
        ActivityController<PlayerActivity> controller = Robolectric.buildActivity(PlayerActivity.class,
                new Intent(app, PlayerActivity.class).putExtra(PlayerActivity.EXTRA_ROM_KEY, entry.key))
                .create().start().resume().visible();
        final int priority = Process.getThreadPriority(Process.myTid());
        try {
            assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, manager.getCurrentInterruptionFilter());
            controller.pause();
            assertEquals("The settings, another app or the phone asleep: as before",
                    NotificationManager.INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
            controller.resume();
            assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, manager.getCurrentInterruptionFilter());

            controller.get().onSurfaceCreated(null, null);
            assertEquals(Process.THREAD_PRIORITY_URGENT_DISPLAY, Process.getThreadPriority(Process.myTid()));
        } finally {
            Process.setThreadPriority(priority);
            controller.pause().stop().destroy();
            SaveStorage.IO.submit(() -> {}).get(5, TimeUnit.SECONDS);
        }
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
    }
}
