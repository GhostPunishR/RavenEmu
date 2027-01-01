package com.ravenemu.app.settings;


import android.content.Context;
import java.util.Map;

/** The beta's Settings → Console: the console that runs the games. Stored
 * with the playback preferences of the native preview; no beta data is read. */
public final class ConsoleSettings {
    public static final int BIOS_RAVENCORE = 0;
    public static final int BIOS_REAL = 1;
    public static final int BIOS_REAL_SKIP_INTRO = 2;

    /** What the Nintendo 64's controller holds: the memory card some games
     * save on, or the motor of others, never both. */
    public static final int CONTROLLER_PAK = 0;
    public static final int RUMBLE_PAK = 1;
    public static final int NO_ACCESSORY = 2;

    /** The colors a Game Boy game can get on a Game Boy Color, in RavenCore's
     * order: the boot ROM's choice, then the combinations held during its logo. */
    public static final String[] GB_COLORS = {
            "Celles de la boot ROM, jeu par jeu", "Gris", "Haut : brun", "A + Haut : rouge", "B + Haut : sépia",
            "Gauche : bleu", "A + Gauche : bleu-violet", "B + Gauche : gris", "Bas : pastel",
            "A + Bas : jaune et rouge", "B + Bas : jaune et brun", "Droite : vert et rouge",
            "A + Droite : vert et bleu", "B + Droite : négatif",
    };

    /** Where the Nintendo DS's two screens go in the picture, in RavenCore's order. */
    public static final int NDS_TOP_BOTTOM = 0;
    public static final int NDS_LEFT_RIGHT = 1;
    public static final int NDS_BOTTOM_TOP = 2;
    public static final int NDS_TOP_ONLY = 3;
    public static final int NDS_BOTTOM_ONLY = 4;
    public static final String[] NDS_LAYOUTS = {
            "Haut, puis bas (défaut)", "Côte à côte", "Bas, puis haut", "Écran du haut seul", "Écran du bas seul",
    };

    /** The Nintendo DS's own language, which its games in several languages follow. */
    public static final String[] NDS_LANGUAGES = {
            "Français (défaut)", "Anglais", "Allemand", "Italien", "Espagnol", "Japonais",
    };

    public static final ConsoleSettings DEFAULTS = new ConsoleSettings(false, 0, false, BIOS_RAVENCORE,
            CONTROLLER_PAK, NDS_TOP_BOTTOM, 0);

    /** Game Boy games run on the Game Boy Color, which colors them. */
    public final boolean gbInColor;
    /** Their colors: an index in GB_COLORS. */
    public final int gbColors;
    /** GB and GBC games on the GBC inside a Game Boy Advance. */
    public final boolean gbcOnGba;
    /** RavenCore's GBA BIOS, the player's real one, or the real one without its animation. */
    public final int gbaBios;
    /** CONTROLLER_PAK, RUMBLE_PAK or NO_ACCESSORY. */
    public final int n64Accessory;
    /** An index in NDS_LAYOUTS, and one in NDS_LANGUAGES. */
    public final int ndsLayout, ndsLanguage;

    private ConsoleSettings(boolean gbInColor, int gbColors, boolean gbcOnGba, int gbaBios, int n64Accessory,
                            int ndsLayout, int ndsLanguage) {
        this.gbInColor = gbInColor;
        this.gbColors = clamp(gbColors, 0, GB_COLORS.length - 1);
        this.gbcOnGba = gbcOnGba;
        this.gbaBios = clamp(gbaBios, BIOS_RAVENCORE, BIOS_REAL_SKIP_INTRO);
        this.n64Accessory = clamp(n64Accessory, CONTROLLER_PAK, NO_ACCESSORY);
        this.ndsLayout = clamp(ndsLayout, 0, NDS_LAYOUTS.length - 1);
        this.ndsLanguage = clamp(ndsLanguage, 0, NDS_LANGUAGES.length - 1);
    }

    public ConsoleSettings withGbInColor(boolean value) {
        return new ConsoleSettings(value, gbColors, gbcOnGba, gbaBios, n64Accessory, ndsLayout, ndsLanguage);
    }

    public ConsoleSettings withGbColors(int value) {
        return new ConsoleSettings(gbInColor, value, gbcOnGba, gbaBios, n64Accessory, ndsLayout, ndsLanguage);
    }

    public ConsoleSettings withGbcOnGba(boolean value) {
        return new ConsoleSettings(gbInColor, gbColors, value, gbaBios, n64Accessory, ndsLayout, ndsLanguage);
    }

    public ConsoleSettings withGbaBios(int value) {
        return new ConsoleSettings(gbInColor, gbColors, gbcOnGba, value, n64Accessory, ndsLayout, ndsLanguage);
    }

    public ConsoleSettings withN64Accessory(int value) {
        return new ConsoleSettings(gbInColor, gbColors, gbcOnGba, gbaBios, value, ndsLayout, ndsLanguage);
    }

    public ConsoleSettings withNdsLayout(int value) {
        return new ConsoleSettings(gbInColor, gbColors, gbcOnGba, gbaBios, n64Accessory, value, ndsLanguage);
    }

    public ConsoleSettings withNdsLanguage(int value) {
        return new ConsoleSettings(gbInColor, gbColors, gbcOnGba, gbaBios, n64Accessory, ndsLayout, value);
    }

    /** The RavenCore Libretro core that runs a game of this console: "gbc",
     * the Game Boy Color, which runs the Game Boy's games too, "gba", "nds",
     * the Nintendo DS, or "n64". */
    public String coreFor(String system) {
        if ("nds".equals(system) || "n64".equals(system)) return system;
        return "gba".equals(system) ? "gba" : "gbc";
    }

    /** The console the Game Boy Color core emulates for a game of this console,
     * as its option ravenemu_gbc_hardware names it: "gb", "gbc" or "gba" (the GBC
     * of a Game Boy Advance); null for a GBA game. A Game Boy game stays on
     * the Game Boy unless it gets its colors. */
    public String hardwareFor(String system) {
        if (!"gb".equals(system) && !"gbc".equals(system)) return null;
        if ("gb".equals(system) && !gbInColor) return "gb";
        return gbcOnGba ? "gba" : "gbc";
    }

    /** Added to the core's state identity: a state taken on another console
     * than the game's own (a Game Boy game in color, the GBC of a GBA), or
     * with a real BIOS (its SHA-256 prefix), only reloads in that setup.
     * Empty with the defaults. */
    public String stateVariant(String system, String biosDigest) {
        if ("gba".equals(system))
            return gbaBios != BIOS_RAVENCORE && biosDigest != null ? "|gba-bios-" + biosDigest : "";
        String hardware = hardwareFor(system);
        if ("gba".equals(hardware)) return "|gbc-on-gba";
        return "gb".equals(system) && "gbc".equals(hardware) ? "|gbc" : "";
    }

    public static ConsoleSettings load(Context context) {
        Map<String, ?> values = context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE)
                .getAll();
        return new ConsoleSettings(bool(values, "console.gb_in_color"), integer(values, "console.gb_colors"),
                bool(values, "console.gbc_on_gba"), integer(values, "console.gba_bios"),
                integer(values, "console.n64_accessory"), integer(values, "console.nds_layout"),
                integer(values, "console.nds_language"));
    }

    public void save(Context context) {
        context.getSharedPreferences(PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE).edit()
                .putBoolean("console.gb_in_color", gbInColor).putInt("console.gb_colors", gbColors)
                .putBoolean("console.gbc_on_gba", gbcOnGba).putInt("console.gba_bios", gbaBios)
                .putInt("console.n64_accessory", n64Accessory)
                .putInt("console.nds_layout", ndsLayout).putInt("console.nds_language", ndsLanguage)
                .apply();
    }

    // Every default is false or 0; a malformed value falls back on its own.
    private static boolean bool(Map<String, ?> values, String key) {
        Object value = values.get(key);
        return value instanceof Boolean && (Boolean)value;
    }

    private static int integer(Map<String, ?> values, String key) {
        Object value = values.get(key);
        return value instanceof Integer ? (Integer)value : 0;
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }
}
