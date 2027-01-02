package com.ravenemu.app.ui.settings;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.settings.ConsoleSettings;
import com.ravenemu.app.settings.PlaybackSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** A long list of choices is one row, and a dialog that holds them all. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "fr-rFR-w320dp-h640dp-mdpi", shadows = {FakeAchievements.class, ClearSealer.class})
public final class ChoiceSelectorTest {
    private static final String LANGUAGE = "Langue de la console : Français (défaut), changer";
    private ActivityController<PlaybackSettingsActivity> controller;

    @Before public void prepare() {
        RuntimeEnvironment.getApplication().getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE)
                .edit().clear().commit();
        controller = Robolectric.buildActivity(PlaybackSettingsActivity.class,
                new android.content.Intent().putExtra(PlaybackSettingsActivity.EXTRA_PAGE,
                        PlaybackSettingsActivity.CONSOLE_NDS)).setup();
    }

    @After public void close() {
        if (controller != null) controller.pause().stop().destroy();
    }

    @Test public void theRowShowsTheChoiceMadeAndTheDialogAllOfThem() {
        for (String language : ConsoleSettings.NDS_LANGUAGES)
            assertNull("No row of its own: " + language, described(language));
        described(LANGUAGE).performClick();
        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        assertEquals("Langue de la console", shadowOf(dialog).getTitle().toString());
        ListView list = dialog.getListView();
        assertEquals(ConsoleSettings.NDS_LANGUAGES.length, list.getCount());
        for (int i = 0; i < list.getCount(); i++) assertEquals(ConsoleSettings.NDS_LANGUAGES[i], list.getItemAtPosition(i));
        assertEquals("The one made is marked", 0, list.getCheckedItemPosition());

        list.performItemClick(null, 4, 4);
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse("One tap is enough", dialog.isShowing());
        assertEquals(4, ConsoleSettings.load(controller.get()).ndsLanguage);
        assertNotNull(described("Langue de la console : Espagnol, changer"));
    }

    @Test public void cancellingOrLeavingChangesNothing() {
        described(LANGUAGE).performClick();
        AlertDialog cancelled = (AlertDialog) ShadowDialog.getLatestDialog();
        cancelled.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(cancelled.isShowing());
        assertEquals(0, ConsoleSettings.load(controller.get()).ndsLanguage);

        described(LANGUAGE).performClick();
        AlertDialog left = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotSame(cancelled, left);
        controller.pause().stop().destroy();
        controller = null;
        assertFalse("Gone with its page", left.isShowing());
    }

    private View described(String description) {
        return find(controller.get().getWindow().getDecorView(), description);
    }

    private static View find(View root, String description) {
        if (root.getContentDescription() != null && description.contentEquals(root.getContentDescription())) return root;
        if (!(root instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) root;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = find(group.getChildAt(i), description);
            if (found != null) return found;
        }
        return null;
    }
}
