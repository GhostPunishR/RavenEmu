package com.ravenemu.app.ui.settings;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import android.widget.TextView;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.platform.DoNotDisturb;
import com.ravenemu.app.settings.PlaybackSettings;
import java.util.function.Predicate;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Settings → Général → Notifications: the switch, and the access Android
 * alone can give. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "fr-rFR-w320dp-h640dp-mdpi", shadows = {FakeAchievements.class, ClearSealer.class})
public final class NotificationSettingsPageTest {
    private final Context context = RuntimeEnvironment.getApplication();
    private final NotificationManager manager = context.getSystemService(NotificationManager.class);
    private ActivityController<PlaybackSettingsActivity> controller;

    @Before public void prepare() {
        context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE).edit().clear().commit();
        shadowOf(manager).setNotificationPolicyAccessGranted(false);
    }

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
    }

    @Test public void turnedOnItOpensAndroidsPageAndShowsTheAccessOnceGiven() {
        PlaybackSettingsActivity activity = open();
        assertFalse(toggle(activity).isChecked());
        assertNull("Nothing to give while it is off", text(activity, "Autorisation à donner"));
        toggle(activity).performClick();
        assertTrue(DoNotDisturb.wanted(activity));
        assertEquals(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
                shadowOf(activity).getNextStartedActivity().getAction());
        assertNotNull(text(activity, "Autorisation à donner"));
        text(activity, "Ouvrir la page d'Android").performClick();
        assertEquals(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
                shadowOf(activity).getNextStartedActivity().getAction());

        controller.pause().stop();
        give(NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA);
        controller.restart().resume();
        assertNotNull(text(activity, "Autorisation donnée"));
        assertTrue(toggle(activity).isChecked());
        toggle(activity).performClick();
        assertFalse(DoNotDisturb.wanted(activity));
        assertNull("Turning it off asks Android for nothing", shadowOf(activity).getNextStartedActivity());
    }

    @Test public void aModeThatSilencesTheGamesIsSaid() {
        give(0);
        DoNotDisturb.setWanted(context, true);
        assertNotNull(text(open(), "Votre mode coupe aussi le son des jeux"));
    }

    private void give(int categories) {
        shadowOf(manager).setNotificationPolicyAccessGranted(true);
        manager.setNotificationPolicy(new NotificationManager.Policy(categories, 0, 0));
    }

    private PlaybackSettingsActivity open() {
        controller = Robolectric.buildActivity(PlaybackSettingsActivity.class,
                new Intent(context, PlaybackSettingsActivity.class)
                        .putExtra(PlaybackSettingsActivity.EXTRA_PAGE, PlaybackSettingsActivity.GENERAL_NOTIFICATIONS))
                .setup();
        return controller.get();
    }

    private static Switch toggle(PlaybackSettingsActivity activity) {
        return (Switch) find(activity.getWindow().getDecorView(), view -> view instanceof Switch);
    }

    /** The text or the button that says exactly this, or null. */
    private static View text(PlaybackSettingsActivity activity, String value) {
        return find(activity.getWindow().getDecorView(),
                view -> view instanceof TextView && value.contentEquals(((TextView) view).getText()));
    }

    private static View find(View root, Predicate<View> match) {
        if (match.test(root)) return root;
        if (!(root instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) root;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = find(group.getChildAt(i), match);
            if (found != null) return found;
        }
        return null;
    }
}
