package com.ravenemu.app.settings;


import org.junit.Test;
import static org.junit.Assert.*;

/** The settings, as the RavenCore Libretro cores name their options. */
public final class CoreOptionsTest {
    private static final ConsoleSettings CONSOLE = ConsoleSettings.DEFAULTS;
    private static final CartridgeSettings CARTRIDGE = CartridgeSettings.DEFAULTS;

    /** One core, the Game Boy Color's, for both consoles: the console it
     * emulates comes with the game, the image settings of both apply. */
    @Test public void defaultsAreTheCoresOwnValues() {
        PlaybackSettings defaults = PlaybackSettings.DEFAULTS;
        String[] gameBoy = {"ravenemu_gbc_palette", "dmg", "ravenemu_gbc_color_correction", "disabled",
                "ravenemu_gbc_frame_blending", "disabled", "ravenemu_gbc_dmg_colors", "auto",
                "ravenemu_gbc_device_sensors", "enabled"};
        assertArrayEquals(with(gameBoy, "ravenemu_gbc_hardware", "gb"),
                CoreOptions.atLoad("gbc", CONSOLE.hardwareFor("gb"), defaults, CONSOLE, CARTRIDGE, false));
        assertArrayEquals(with(gameBoy, "ravenemu_gbc_hardware", "gbc"),
                CoreOptions.atLoad("gbc", CONSOLE.hardwareFor("gbc"), defaults, CONSOLE, CARTRIDGE, false));
        assertArrayEquals(new String[]{"ravenemu_gba_color_correction", "disabled",
                "ravenemu_gba_frame_blending", "disabled", "ravenemu_gba_device_sensors", "enabled",
                "ravenemu_gba_solar_light", "sensor", "ravenemu_gba_bios", "disabled"},
                CoreOptions.atLoad("gba", CONSOLE.hardwareFor("gba"), defaults, CONSOLE, CARTRIDGE, false));
    }

    private static String[] with(String[] options, String key, String value) {
        String[] longer = java.util.Arrays.copyOf(options, options.length + 2);
        longer[options.length] = key;
        longer[options.length + 1] = value;
        return longer;
    }

    @Test public void eachCoreGetsOnlyItsOwnImageSettings() {
        PlaybackSettings chosen = PlaybackSettings.DEFAULTS.withImage(PlaybackSettings.PALETTE_GRAY, true, false,
                PlaybackSettings.BLENDING_MIX);
        assertArrayEquals("The Game Boy's palette, the Game Boy Color's correction",
                new String[]{"ravenemu_gbc_palette", "gray", "ravenemu_gbc_color_correction", "enabled",
                        "ravenemu_gbc_frame_blending", "mix", "ravenemu_gbc_dmg_colors", "auto",
                        "ravenemu_gbc_device_sensors", "enabled"},
                CoreOptions.live("gbc", chosen, CONSOLE, CARTRIDGE));
        assertEquals("disabled", option(CoreOptions.live("gba", chosen, CONSOLE, CARTRIDGE),
                "ravenemu_gba_color_correction"));
        assertEquals("mix", option(CoreOptions.live("gba", chosen, CONSOLE, CARTRIDGE),
                "ravenemu_gba_frame_blending"));
        PlaybackSettings pocket = chosen.withImage(PlaybackSettings.PALETTE_POCKET, false, true,
                PlaybackSettings.BLENDING_GHOSTING);
        assertEquals("pocket", option(CoreOptions.live("gbc", pocket, CONSOLE, CARTRIDGE), "ravenemu_gbc_palette"));
        assertEquals("ghosting", option(CoreOptions.live("gbc", pocket, CONSOLE, CARTRIDGE),
                "ravenemu_gbc_frame_blending"));
        assertEquals("enabled", option(CoreOptions.live("gba", pocket, CONSOLE, CARTRIDGE),
                "ravenemu_gba_color_correction"));
    }

    @Test public void consoleOptionsFollowRavenCoresValues() {
        PlaybackSettings image = PlaybackSettings.DEFAULTS;
        ConsoleSettings colors = CONSOLE.withGbInColor(true).withGbColors(3).withGbcOnGba(true);
        String[] gb = CoreOptions.atLoad("gbc", colors.hardwareFor("gb"), image, colors, CARTRIDGE, false);
        assertEquals("a_up", option(gb, "ravenemu_gbc_dmg_colors"));
        assertEquals("gba", option(gb, "ravenemu_gbc_hardware"));
        assertEquals("b_right", option(CoreOptions.live("gbc", image,
                colors.withGbColors(ConsoleSettings.GB_COLORS.length - 1), CARTRIDGE), "ravenemu_gbc_dmg_colors"));
        assertEquals("grayscale", option(CoreOptions.live("gbc", image, colors.withGbColors(1), CARTRIDGE),
                "ravenemu_gbc_dmg_colors"));
    }

    @Test public void theRealBiosOnlyWhenOneIsInstalled() {
        PlaybackSettings image = PlaybackSettings.DEFAULTS;
        ConsoleSettings real = CONSOLE.withGbaBios(ConsoleSettings.BIOS_REAL);
        assertEquals("enabled", option(CoreOptions.atLoad("gba", null, image, real, CARTRIDGE, true), "ravenemu_gba_bios"));
        assertEquals("disabled", option(CoreOptions.atLoad("gba", null, image, real, CARTRIDGE, false), "ravenemu_gba_bios"));
        ConsoleSettings quick = CONSOLE.withGbaBios(ConsoleSettings.BIOS_REAL_SKIP_INTRO);
        assertEquals("skip_intro", option(CoreOptions.atLoad("gba", null, image, quick, CARTRIDGE, true),
                "ravenemu_gba_bios"));
        assertEquals("disabled", option(CoreOptions.atLoad("gba", null, image, CONSOLE, CARTRIDGE, true),
                "ravenemu_gba_bios"));
    }

    @Test public void thePhonesSensorsAndTheSunFollowTheCartridgeSettings() {
        PlaybackSettings image = PlaybackSettings.DEFAULTS;
        CartridgeSettings off = CARTRIDGE.withSensors(false).withSolarLevel(70);
        for (String core : new String[]{"gbc", "gba"})
            assertEquals("disabled", option(CoreOptions.live(core, image, CONSOLE, off),
                    "ravenemu_" + core + "_device_sensors"));
        assertEquals("Without the sensors, the chosen sun", "70",
                option(CoreOptions.live("gba", image, CONSOLE, off), "ravenemu_gba_solar_light"));
        assertEquals("0", option(CoreOptions.live("gba", image, CONSOLE,
                CARTRIDGE.withSolarAuto(false).withSolarLevel(0)), "ravenemu_gba_solar_light"));
        assertEquals("100", option(CoreOptions.live("gba", image, CONSOLE,
                CARTRIDGE.withSolarAuto(false).withSolarLevel(100)), "ravenemu_gba_solar_light"));
        assertNull("Only the GBA core has a solar sensor",
                option(CoreOptions.live("gbc", image, CONSOLE, CARTRIDGE), "ravenemu_gba_solar_light"));
    }

    @Test public void theConsoleAndTheBiosAreNeverChangedDuringTheGame() {
        ConsoleSettings everything = CONSOLE.withGbcOnGba(true).withGbaBios(ConsoleSettings.BIOS_REAL);
        for (String core : new String[]{"gbc", "gba"}) {
            String[] live = CoreOptions.live(core, PlaybackSettings.DEFAULTS, everything, CARTRIDGE);
            assertNull(option(live, "ravenemu_gbc_hardware"));
            assertNull(option(live, "ravenemu_gba_bios"));
        }
    }

    /** Swapped during the game, as on the console. */
    @Test public void theN64ControllerHoldsTheChosenAccessory() {
        PlaybackSettings image = PlaybackSettings.DEFAULTS;
        assertArrayEquals(new String[]{"ravenemu_n64_accessory_1", "controller_pak"},
                CoreOptions.atLoad("n64", null, image, CONSOLE, CARTRIDGE, true));
        assertArrayEquals(new String[]{"ravenemu_n64_accessory_1", "rumble_pak"}, CoreOptions.live("n64", image,
                CONSOLE.withN64Accessory(ConsoleSettings.RUMBLE_PAK), CARTRIDGE));
        assertEquals("none", option(CoreOptions.live("n64", image,
                CONSOLE.withN64Accessory(ConsoleSettings.NO_ACCESSORY), CARTRIDGE), "ravenemu_n64_accessory_1"));
    }

    /** Every name of the two lists, as RavenNDS spells it. The screens move
     * during the game; the console's language is read as it starts. */
    @Test public void theNintendoDsGetsItsScreensAndItsLanguage() {
        PlaybackSettings image = PlaybackSettings.DEFAULTS;
        assertArrayEquals(new String[]{"ravenemu_nds_screen_layout", "top_bottom", "ravenemu_nds_language", "fr"},
                CoreOptions.atLoad("nds", null, image, CONSOLE, CARTRIDGE, false));
        String[] layouts = {"top_bottom", "left_right", "bottom_top", "top_only", "bottom_only"};
        assertEquals(layouts.length, ConsoleSettings.NDS_LAYOUTS.length);
        for (int i = 0; i < layouts.length; i++)
            assertArrayEquals(new String[]{"ravenemu_nds_screen_layout", layouts[i]},
                    CoreOptions.live("nds", image, CONSOLE.withNdsLayout(i).withNdsLanguage(1), CARTRIDGE));
        String[] languages = {"fr", "en", "de", "it", "es", "ja"};
        assertEquals(languages.length, ConsoleSettings.NDS_LANGUAGES.length);
        for (int i = 0; i < languages.length; i++)
            assertEquals(languages[i], option(CoreOptions.atLoad("nds", null, image, CONSOLE.withNdsLanguage(i),
                    CARTRIDGE, false), "ravenemu_nds_language"));
    }

    @Test public void anUnknownCoreGetsNoOption() {
        assertEquals(0, CoreOptions.atLoad("nes", null, PlaybackSettings.DEFAULTS, CONSOLE, CARTRIDGE, true).length);
        assertEquals("The retired Game Boy core gets nothing either", 0,
                CoreOptions.live("gb", PlaybackSettings.DEFAULTS, CONSOLE, CARTRIDGE).length);
        assertEquals(0, CoreOptions.live(null, PlaybackSettings.DEFAULTS, CONSOLE, CARTRIDGE).length);
    }

    /** The value given to `key`, or null without it; keys and values alternate. */
    private static String option(String[] options, String key) {
        assertEquals("Keys and values alternate", 0, options.length % 2);
        for (int i = 0; i < options.length; i += 2) if (options[i].equals(key)) return options[i + 1];
        return null;
    }
}
