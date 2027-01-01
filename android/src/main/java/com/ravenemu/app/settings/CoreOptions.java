package com.ravenemu.app.settings;


import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The settings as the RavenCore Libretro cores name their options, for
 * NativeBridge: alternating keys and values. The C frontend skips any the
 * open core does not declare. */
public final class CoreOptions {
    /** RavenCore's values for ConsoleSettings.GB_COLORS, in the same order. */
    private static final String[] GB_COLOR_VALUES = {
            "auto", "grayscale", "up", "a_up", "b_up", "left", "a_left", "b_left",
            "down", "a_down", "b_down", "right", "a_right", "b_right",
    };

    /** RavenCore's values for ConsoleSettings.n64Accessory, in the same order. */
    private static final String[] N64_ACCESSORY_VALUES = {"controller_pak", "rumble_pak", "none"};

    /** RavenCore's values for ConsoleSettings.NDS_LAYOUTS and NDS_LANGUAGES, in the same order. */
    private static final String[] NDS_LAYOUT_VALUES = {
            "top_bottom", "left_right", "bottom_top", "top_only", "bottom_only",
    };
    private static final String[] NDS_LANGUAGE_VALUES = {"fr", "en", "de", "it", "es", "ja"};

    private CoreOptions() {}

    /** Every option of the core ("gbc", "gba", "nds" or "n64"), set before the
     * game loads: for the Game Boy Color core, the console it emulates
     * (`hardware`, from ConsoleSettings.hardwareFor); the Nintendo DS's
     * language. The real GBA BIOS only when one is installed, so the core never
     * runs another BIOS than the state identity says. */
    public static String[] atLoad(String core, String hardware, PlaybackSettings image, ConsoleSettings console,
                                  CartridgeSettings cartridge, boolean gbaBiosInstalled) {
        List<String> options = new ArrayList<>(Arrays.asList(live(core, image, console, cartridge)));
        if ("gbc".equals(core) && hardware != null) {
            options.add("ravenemu_gbc_hardware");
            options.add(hardware);
        } else if ("gba".equals(core)) {
            options.add("ravenemu_gba_bios");
            options.add(!gbaBiosInstalled || console.gbaBios == ConsoleSettings.BIOS_RAVENCORE ? "disabled"
                    : console.gbaBios == ConsoleSettings.BIOS_REAL ? "enabled" : "skip_intro");
        } else if ("nds".equals(core)) {
            options.add("ravenemu_nds_language");
            options.add(NDS_LANGUAGE_VALUES[console.ndsLanguage]);
        }
        return options.toArray(new String[0]);
    }

    /** The options the core rereads during the game: the image ones (the
     * Game Boy's palette, the color consoles' correction), the colors of the
     * Game Boy games on the Game Boy Color, the phone's sensors and Boktai's sun;
     * on the Nintendo 64, the controller's accessory, as if it were swapped; on
     * the Nintendo DS, where its two screens go. */
    public static String[] live(String core, PlaybackSettings image, ConsoleSettings console,
                                CartridgeSettings cartridge) {
        if ("n64".equals(core))
            return new String[]{"ravenemu_n64_accessory_1", N64_ACCESSORY_VALUES[console.n64Accessory]};
        if ("nds".equals(core)) return ndsLayout(console.ndsLayout);
        if (!"gbc".equals(core) && !"gba".equals(core)) return new String[0];
        String blending = PlaybackSettings.BLENDING_OFF.equals(image.frameBlending)
                ? "disabled" : image.frameBlending;
        String prefix = "ravenemu_" + core + "_";
        String sensors = enabled(cartridge.sensors);
        switch (core) {
            case "gbc":
                return new String[]{prefix + "palette", palette(image.gbPalette),
                        prefix + "color_correction", enabled(image.lcdCorrectionGbc),
                        prefix + "frame_blending", blending,
                        prefix + "dmg_colors", GB_COLOR_VALUES[console.gbColors],
                        prefix + "device_sensors", sensors};
            default:
                return new String[]{prefix + "color_correction", enabled(image.lcdCorrectionGba),
                        prefix + "frame_blending", blending, prefix + "device_sensors", sensors,
                        "ravenemu_gba_solar_light", cartridge.solarFromSensor()
                                ? "sensor" : String.valueOf(cartridge.solarLevel)};
        }
    }

    /** Where the Nintendo DS's screens go: an index in ConsoleSettings.NDS_LAYOUTS. */
    public static String[] ndsLayout(int layout) {
        return new String[]{"ravenemu_nds_screen_layout", NDS_LAYOUT_VALUES[layout]};
    }

    /** The beta's "Original" is RavenCore's own Game Boy green: "dmg". */
    private static String palette(String profile) {
        if (PlaybackSettings.PALETTE_POCKET.equals(profile)) return "pocket";
        if (PlaybackSettings.PALETTE_GRAY.equals(profile)) return "gray";
        return "dmg";
    }

    private static String enabled(boolean value) {
        return value ? "enabled" : "disabled";
    }
}
