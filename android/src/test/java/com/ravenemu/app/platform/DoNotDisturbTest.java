package com.ravenemu.app.platform;

import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import com.ravenemu.app.settings.PlaybackSettings;
import com.ravenemu.app.ui.library.HomeActivity;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS;
import static android.app.NotificationManager.INTERRUPTION_FILTER_ALL;
import static android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** The phone's "Ne pas déranger" during a game: only when asked for and
 * allowed, never over the player's own, and always given back. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class DoNotDisturbTest {
    private final Context context = RuntimeEnvironment.getApplication();
    private final NotificationManager manager = context.getSystemService(NotificationManager.class);

    @Before public void prepare() {
        context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE).edit().clear().commit();
        shadowOf(manager).setNotificationPolicyAccessGranted(true);
        policy(NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS | NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA);
        manager.setInterruptionFilter(INTERRUPTION_FILTER_ALL);
    }

    @Test public void nothingChangesUnlessThePlayerAsksAndAndroidAllows() {
        DoNotDisturb.begin(context);
        assertEquals("Off by default", INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
        DoNotDisturb.setWanted(context, true);
        shadowOf(manager).setNotificationPolicyAccessGranted(false);
        assertFalse(DoNotDisturb.allowed(context));
        DoNotDisturb.begin(context);
        DoNotDisturb.end(context);
        assertEquals(INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
    }

    @Test public void thePhoneIsQuietDuringTheGameAndAsBeforeAfterIt() {
        DoNotDisturb.setWanted(context, true);
        DoNotDisturb.begin(context);
        assertEquals("With the player's exceptions", INTERRUPTION_FILTER_PRIORITY, manager.getCurrentInterruptionFilter());
        // Switched off in the settings meanwhile: what was turned on is still turned off.
        DoNotDisturb.setWanted(context, false);
        DoNotDisturb.end(context);
        assertEquals(INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
    }

    @Test public void aQuietModeAlreadyOnIsNotRavenEmus() {
        DoNotDisturb.setWanted(context, true);
        manager.setInterruptionFilter(INTERRUPTION_FILTER_PRIORITY);
        DoNotDisturb.begin(context);
        DoNotDisturb.end(context);
        assertEquals(INTERRUPTION_FILTER_PRIORITY, manager.getCurrentInterruptionFilter());
    }

    /** Before Android 15 the state is the whole phone's. */
    @Test public void aModeThePlayerChangedDuringTheGameIsKept() {
        final int sdk = Build.VERSION.SDK_INT;
        ReflectionHelpers.setStaticField(Build.VERSION.class, "SDK_INT", 34);
        try {
            DoNotDisturb.setWanted(context, true);
            DoNotDisturb.begin(context);
            manager.setInterruptionFilter(INTERRUPTION_FILTER_ALARMS);
            DoNotDisturb.end(context);
            assertEquals(INTERRUPTION_FILTER_ALARMS, manager.getCurrentInterruptionFilter());
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION.class, "SDK_INT", sdk);
        }
    }

    @Test public void aModeThatWouldSilenceTheGameStaysOff() {
        DoNotDisturb.setWanted(context, true);
        policy(NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS);
        assertTrue(DoNotDisturb.mutesGames(context));
        DoNotDisturb.begin(context);
        assertEquals(INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
    }

    /** The game crashed: nothing gave the phone back, the library does. */
    @Test public void theLibraryGivesThePhoneBackAfterACrash() {
        DoNotDisturb.setWanted(context, true);
        DoNotDisturb.begin(context);
        ActivityController<HomeActivity> library = Robolectric.buildActivity(HomeActivity.class).create();
        try {
            assertEquals(INTERRUPTION_FILTER_ALL, manager.getCurrentInterruptionFilter());
        } finally {
            library.destroy();
        }
    }

    private void policy(int categories) {
        manager.setNotificationPolicy(new NotificationManager.Policy(categories, 0, 0));
    }
}
