package com.ravenemu.app.settings;


import android.content.Context;
import android.content.SharedPreferences;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class ControlLayoutTest {
    private Context context;
    private SharedPreferences preferences;

    @Before public void prepare() {
        context = RuntimeEnvironment.getApplication();
        preferences = context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
    }

    @Test public void everyControlStartsAtItsOwnPlace() {
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(context, "gb", false));
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(context, "gb", true));
        assertTrue(ControlLayout.DEFAULT.isDefault());
        for (int i = 0; i < ControlLayout.CONTROLS.length; i++) {
            assertEquals(0f, ControlLayout.DEFAULT.dx(i), 0f);
            assertEquals(0f, ControlLayout.DEFAULT.dy(i), 0f);
        }
        assertTrue(preferences.getAll().isEmpty());
    }

    @Test public void portraitAndLandscapeKeepTheirOwnLayout() {
        ControlLayout portrait = ControlLayout.DEFAULT.with(1, 12.34f, -40f);
        ControlLayout landscape = ControlLayout.DEFAULT.with(0, -8f, 120.5f).with(6, 3f, 0f);
        portrait.save(context, "gb", false);
        landscape.save(context, "gb", true);
        ControlLayout readPortrait = ControlLayout.load(context, "gb", false);
        assertEquals("A tenth of a dp, as stored", portrait, readPortrait);
        assertEquals(12.3f, readPortrait.dx(1), 0f);
        assertEquals(-40f, readPortrait.dy(1), 0f);
        assertEquals(landscape, ControlLayout.load(context, "gb", true));
        assertFalse(readPortrait.isDefault());
        ControlLayout.reset(context);
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(context, "gb", false));
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(context, "gb", true));
    }

    /** Its controls have other places: its layouts are its own. */
    @Test public void theNintendo64KeepsItsOwnLayouts() {
        ControlLayout shared = ControlLayout.DEFAULT.with(1, 10f, 0f);
        ControlLayout own = ControlLayout.DEFAULT.with(9, 5f, -30f).with(11, 0f, 8f);
        shared.save(context, "gba", false);
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(context, "n64", false));
        own.save(context, "n64", false);
        own.save(context, "n64", true);
        assertEquals(own, ControlLayout.load(context, "n64", false));
        assertEquals("One for the other consoles, and before a game", shared, ControlLayout.load(context, "nds", false));
        assertEquals(shared, ControlLayout.load(context, null, false));
        ControlLayout.reset(context);
        assertTrue(ControlLayout.load(context, "n64", false).isDefault());
        assertTrue(ControlLayout.load(context, "n64", true).isDefault());
        assertTrue(ControlLayout.load(context, "gba", false).isDefault());
    }

    @Test public void aDamagedLayoutIsTheDefaultOne() {
        String[] damaged = {"", "1,2,3", "a,b,c,d,e,f,g,h,i,j,k,l,m,n", "0,0,0,0,0,0,0,0,0,0,0,0,0,NaN",
                "0,0,0,0,0,0,0,0,0,0,0,0,0,1e9", "0,0,0,0,0,0,0,0,0,0,0,0,0,Infinity",
                "0,0,0,0,0,0,0,0,0,0,0,0,0,0,0"};
        for (String value : damaged) {
            preferences.edit().putString("controls.layout.portrait", value).commit();
            assertEquals(value, ControlLayout.DEFAULT, ControlLayout.load(context, "gb", false));
        }
        preferences.edit().putInt("controls.layout.portrait", 4).commit();
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(context, "gb", false));
        assertEquals(4000f, ControlLayout.DEFAULT.with(2, 1e9f, Float.NaN).dx(2), 0f);
        assertEquals(0f, ControlLayout.DEFAULT.with(2, 1e9f, Float.NaN).dy(2), 0f);
    }

    /** A layout saved before the Nintendo DS keeps its places; X and Y at theirs. */
    @Test public void aLayoutOfSevenControlsKeepsItsPlaces() {
        preferences.edit().putString("controls.layout.portrait", "0,0,12.5,-40,0,0,0,0,0,0,0,0,3,0").commit();
        ControlLayout read = ControlLayout.load(context, "gb", false);
        assertEquals(12.5f, read.dx(1), 0f);
        assertEquals(-40f, read.dy(1), 0f);
        assertEquals(3f, read.dx(6), 0f);
        assertEquals(0f, read.dx(7), 0f);
        assertEquals(0f, read.dy(8), 0f);
        assertEquals(12, ControlLayout.CONTROLS.length);
        ControlLayout moved = read.with(8, -6f, 2f);
        moved.save(context, "gb", false);
        assertEquals(moved, ControlLayout.load(context, "gb", false));
        assertEquals(24, ControlLayout.load(context, "gb", false).toString().split(",").length);
    }

    /** One of nine, from before the Nintendo 64, too. */
    @Test public void aLayoutOfNineControlsKeepsItsPlaces() {
        preferences.edit().putString("controls.layout.portrait", "0,0,1,0,0,0,0,0,0,0,0,0,0,0,0,0,-7,2.5").commit();
        ControlLayout read = ControlLayout.load(context, "nds", false);
        assertEquals(ControlLayout.DEFAULT.with(1, 1f, 0f).with(8, -7f, 2.5f), read);
        assertEquals(0f, read.dx(9), 0f);
        assertEquals(0f, read.dy(11), 0f);
    }
}
