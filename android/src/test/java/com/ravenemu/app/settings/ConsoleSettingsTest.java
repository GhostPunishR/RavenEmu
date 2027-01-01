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
public final class ConsoleSettingsTest {
    private Context context;
    private SharedPreferences preferences;

    @Before public void prepare() {
        context = RuntimeEnvironment.getApplication();
        preferences = context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
    }

    @Test public void defaultsRunEachGameOnItsOwnConsoleAndReadingNeverWrites() {
        ConsoleSettings value = ConsoleSettings.load(context);
        assertFalse(value.gbInColor);
        assertEquals(0, value.gbColors);
        assertFalse(value.gbcOnGba);
        assertEquals(ConsoleSettings.BIOS_RAVENCORE, value.gbaBios);
        assertEquals("The Game Boy Color core runs the Game Boy's games too", "gbc", value.coreFor("gb"));
        assertEquals("gbc", value.coreFor("gbc"));
        assertEquals("gba", value.coreFor("gba"));
        assertEquals("The Nintendo DS has its own core", "nds", value.coreFor("nds"));
        assertNull(value.hardwareFor("nds"));
        assertEquals("", value.stateVariant("nds", null));
        assertEquals("n64", value.coreFor("n64"));
        assertNull(value.hardwareFor("n64"));
        assertEquals("", value.stateVariant("n64", null));
        assertEquals(ConsoleSettings.NDS_TOP_BOTTOM, value.ndsLayout);
        assertEquals("In French, as the frontend tells the core", 0, value.ndsLanguage);
        assertEquals("The memory card some games save on", ConsoleSettings.CONTROLLER_PAK, value.n64Accessory);
        assertEquals("gb", value.hardwareFor("gb"));
        assertEquals("gbc", value.hardwareFor("gbc"));
        assertNull(value.hardwareFor("gba"));
        assertTrue(preferences.getAll().isEmpty());
    }

    @Test public void gameBoyGamesInColorRunOnTheGameBoyColor() {
        ConsoleSettings color = ConsoleSettings.DEFAULTS.withGbInColor(true);
        assertEquals("gbc", color.coreFor("gb"));
        assertEquals("gbc", color.hardwareFor("gb"));
        assertEquals("gbc", color.hardwareFor("gbc"));
        assertNull(color.hardwareFor("gba"));
        assertNull("Not a console of the Game Boy core", color.hardwareFor("nes"));
    }

    @Test public void theGbcOfAGbaRunsTheGamesThatAreInColor() {
        ConsoleSettings advance = ConsoleSettings.DEFAULTS.withGbcOnGba(true);
        assertEquals("A Game Boy game without its colors stays on the Game Boy", "gb", advance.hardwareFor("gb"));
        assertEquals("gba", advance.hardwareFor("gbc"));
        assertEquals("gba", advance.withGbInColor(true).hardwareFor("gb"));
    }

    @Test public void settingsPersistAlongsideThePlaybackOnes() {
        PlaybackSettings.DEFAULTS.withAudio(false, 30).save(context);
        ConsoleSettings.DEFAULTS.withNdsLayout(ConsoleSettings.NDS_LEFT_RIGHT).withNdsLanguage(3)
                .withGbInColor(true).withGbColors(5).withGbcOnGba(true)
                .withGbaBios(ConsoleSettings.BIOS_REAL_SKIP_INTRO).withN64Accessory(ConsoleSettings.RUMBLE_PAK)
                .save(context);
        ConsoleSettings saved = ConsoleSettings.load(context);
        assertTrue(saved.gbInColor);
        assertEquals(5, saved.gbColors);
        assertTrue(saved.gbcOnGba);
        assertEquals(ConsoleSettings.BIOS_REAL_SKIP_INTRO, saved.gbaBios);
        assertEquals(ConsoleSettings.RUMBLE_PAK, saved.n64Accessory);
        assertEquals(ConsoleSettings.NDS_LEFT_RIGHT, saved.ndsLayout);
        assertEquals(3, saved.ndsLanguage);
        assertEquals("Console settings must keep the sound ones", 30, PlaybackSettings.load(context).audioVolume);
        ConsoleSettings changed = saved.withGbColors(2);
        assertTrue(changed.gbInColor);
        assertTrue(changed.gbcOnGba);
        assertEquals(ConsoleSettings.BIOS_REAL_SKIP_INTRO, changed.gbaBios);
        assertEquals(ConsoleSettings.RUMBLE_PAK, changed.withGbaBios(ConsoleSettings.BIOS_REAL).n64Accessory);
        assertEquals(ConsoleSettings.NO_ACCESSORY,
                changed.withN64Accessory(ConsoleSettings.NO_ACCESSORY).withGbInColor(false).n64Accessory);
        assertEquals("One DS setting keeps the other", 3, changed.withNdsLayout(ConsoleSettings.NDS_TOP_ONLY).ndsLanguage);
        assertEquals(ConsoleSettings.NDS_LEFT_RIGHT, changed.withNdsLanguage(0).ndsLayout);
    }

    @Test public void malformedOrOutOfRangeValuesFallBackOnTheirOwn() {
        preferences.edit().putString("console.gb_in_color", "yes").putInt("console.gb_colors", 99)
                .putBoolean("console.gbc_on_gba", true).putInt("console.gba_bios", -4)
                .putInt("console.n64_accessory", 7).putInt("console.nds_layout", -1)
                .putInt("console.nds_language", 40).commit();
        ConsoleSettings value = ConsoleSettings.load(context);
        assertFalse(value.gbInColor);
        assertEquals(ConsoleSettings.GB_COLORS.length - 1, value.gbColors);
        assertTrue(value.gbcOnGba);
        assertEquals(ConsoleSettings.BIOS_RAVENCORE, value.gbaBios);
        assertEquals(ConsoleSettings.NO_ACCESSORY, value.n64Accessory);
        assertEquals(ConsoleSettings.NDS_TOP_BOTTOM, value.ndsLayout);
        assertEquals(ConsoleSettings.NDS_LANGUAGES.length - 1, value.ndsLanguage);
    }

    @Test public void anotherConsoleThanTheGamesOwnAndARealBiosSetStatesApart() {
        ConsoleSettings defaults = ConsoleSettings.DEFAULTS;
        assertEquals("", defaults.stateVariant("gb", null));
        assertEquals("", defaults.stateVariant("gbc", null));
        assertEquals("", defaults.stateVariant("gba", "0123456789abcdef"));
        assertEquals("|gbc-on-gba", defaults.withGbcOnGba(true).stateVariant("gbc", null));
        assertEquals("", defaults.withGbcOnGba(true).stateVariant("gb", null));
        assertEquals("One core: a Game Boy game in color is told apart", "|gbc",
                defaults.withGbInColor(true).stateVariant("gb", null));
        assertEquals("|gbc-on-gba", defaults.withGbInColor(true).withGbcOnGba(true).stateVariant("gb", null));
        assertEquals("", defaults.withGbInColor(true).stateVariant("gbc", null));
        ConsoleSettings real = defaults.withGbaBios(ConsoleSettings.BIOS_REAL);
        assertEquals("|gba-bios-0123456789abcdef", real.stateVariant("gba", "0123456789abcdef"));
        assertEquals("No BIOS installed: RavenCore's own runs", "", real.stateVariant("gba", null));
        assertEquals("With or without its animation, the same BIOS",
                real.stateVariant("gba", "00"), real.withGbaBios(ConsoleSettings.BIOS_REAL_SKIP_INTRO)
                        .stateVariant("gba", "00"));
    }
}
