package com.ravenemu.app.ui.settings;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.ravenemu.app.data.saves.GbaBiosRepository;
import com.ravenemu.app.settings.ConsoleSettings;
import com.ravenemu.app.ui.common.RavenTheme;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntConsumer;

import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.CONSOLE_GB;
import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.CONSOLE_GBA;
import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.CONSOLE_N64;
import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.CONSOLE_NDS;
import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.PICK_BIOS;

/** Settings → Console: the Game Boy's colours, the GBC of a GBA, the GBA BIOS,
 * the Nintendo DS's screens and language, and the Nintendo 64 controller's
 * accessory. */
final class ConsoleSettingsPages {
    private final PlaybackSettingsActivity activity;
    private final SettingsWidgets widgets;
    private final RavenTheme theme;
    private ConsoleSettings console;
    private boolean biosInstalled;

    ConsoleSettingsPages(PlaybackSettingsActivity activity, SettingsWidgets widgets) {
        this.activity = activity;
        this.widgets = widgets;
        this.theme = activity.theme();
        console = ConsoleSettings.load(activity);
        biosInstalled = GbaBiosRepository.installed(activity.getFilesDir());
    }

    /** The beta's Console page: the console that runs the games. Taken at the
     * game's launch, except what its page says changes at once. */
    void consolePage() {
        widgets.category("Game Boy et GBC", "Jeux Game Boy en couleurs et GBC d'une GBA", CONSOLE_GB, null);
        widgets.category("Game Boy Advance", "BIOS et son fichier", CONSOLE_GBA, null);
        widgets.category("Nintendo DS", "Disposition des écrans et langue", CONSOLE_NDS, null);
        widgets.category("Nintendo 64", "Accessoire de la manette", CONSOLE_N64, null);
    }

    void consoleGameBoyPage() {
        LinearLayout[] colors = new LinearLayout[1];
        widgets.settingSwitch("Jeux Game Boy en couleurs",
                "Les jeux Game Boy tournent sur une Game Boy Color, qui leur donne des couleurs : celles que sa "
                        + "boot ROM choisit pour chaque jeu (Pokémon Rouge en rouge, Bleu en bleu…), ou celles "
                        + "choisies ci-dessous. Un état pris dans l'autre mode ne se recharge pas. Pris en compte "
                        + "au lancement du jeu.",
                console.gbInColor, enabled -> {
                    updateConsole(console.withGbInColor(enabled));
                    widgets.setChoicesEnabled(colors[0], enabled);
                });
        widgets.description("Couleurs des jeux Game Boy",
                "Les combinaisons sont celles que l'on tenait pendant le logo de la console. Changées aussitôt, "
                        + "même en jeu.");
        colors[0] = listed("Couleurs des jeux Game Boy", ConsoleSettings.GB_COLORS, console.gbColors,
                index -> updateConsole(console.withGbColors(index)));
        widgets.setChoicesEnabled(colors[0], console.gbInColor);
        widgets.settingSwitch("Game Boy Color d'une Game Boy Advance",
                "La GBC intégrée à une Game Boy Advance : des jeux comme Zelda Oracle ou Shantae débloquent alors "
                        + "leurs bonus. Un état pris avec l'autre console ne se recharge pas. Pris en compte au "
                        + "lancement du jeu.",
                console.gbcOnGba, enabled -> updateConsole(console.withGbcOnGba(enabled)));
    }

    void consoleAdvancePage() {
        widgets.description("BIOS",
                "RavenCore répond lui-même aux appels du BIOS. Le vrai BIOS, celui de votre console, joue son "
                        + "animation de démarrage (sauf si vous la sautez) : choisissez son fichier (16 Kio), aucun "
                        + "BIOS n'est fourni. Un état ne se recharge qu'avec le BIOS qui l'a créé. Pris en compte au "
                        + "lancement du jeu.");
        widgets.choices(new String[]{"BIOS de RavenCore (défaut)", "Vrai BIOS", "Vrai BIOS, sans animation"},
                new String[]{String.valueOf(ConsoleSettings.BIOS_RAVENCORE), String.valueOf(ConsoleSettings.BIOS_REAL),
                        String.valueOf(ConsoleSettings.BIOS_REAL_SKIP_INTRO)},
                String.valueOf(console.gbaBios), value -> updateConsole(console.withGbaBios(Integer.parseInt(value))));
        TextView file = widgets.text(biosInstalled ? "Fichier du BIOS : installé" : "Fichier du BIOS : absent", 13,
                biosInstalled ? theme.text : theme.muted);
        widgets.add(file, 10);
        Button choose = widgets.textButton(biosInstalled ? "Remplacer le fichier du BIOS" : "Choisir le fichier du BIOS",
                theme.accent);
        choose.setOnClickListener(view -> pickBios());
        if (biosInstalled) {
            Button remove = widgets.textButton("Retirer le fichier du BIOS", theme.muted);
            remove.setOnClickListener(view -> activity.io.execute(() -> {
                GbaBiosRepository.remove(activity.getFilesDir());
                biosChanged(null);
            }));
        }
    }

    void consoleNintendo64Page() {
        widgets.description("Accessoire de la manette",
                "La manette n'en tient qu'un à la fois. Le Controller Pak est la carte mémoire où certains jeux "
                        + "gardent leurs parties ; le Rumble Pak fait vibrer le téléphone ou la manette dans les jeux "
                        + "qui s'en servent. Changé aussitôt, même en jeu, comme sur la console : ne changez pas "
                        + "d'accessoire pendant qu'un jeu sauvegarde.");
        widgets.choices(new String[]{"Controller Pak (défaut)", "Rumble Pak", "Aucun"},
                new String[]{String.valueOf(ConsoleSettings.CONTROLLER_PAK), String.valueOf(ConsoleSettings.RUMBLE_PAK),
                        String.valueOf(ConsoleSettings.NO_ACCESSORY)},
                String.valueOf(console.n64Accessory),
                value -> updateConsole(console.withN64Accessory(Integer.parseInt(value))));
    }

    void consoleNintendoDsPage() {
        widgets.description("Disposition des écrans",
                "Où vont les deux écrans dans l'image. Côte à côte remplit mieux un téléphone tenu en paysage. "
                        + "L'écran tactile suit l'écran du bas : avec l'écran du haut seul, il ne répond pas. Changée "
                        + "aussitôt, même en jeu. Un skin Delta place lui-même les deux écrans : ce choix ne "
                        + "s'applique pas sous un skin.");
        listed("Disposition des écrans", ConsoleSettings.NDS_LAYOUTS, console.ndsLayout,
                index -> updateConsole(console.withNdsLayout(index)));
        widgets.description("Langue de la console",
                "La langue réglée dans la console, que suivent les jeux en plusieurs langues ; un jeu en une seule "
                        + "langue n'en change pas. Prise en compte au lancement du jeu.");
        listed("Langue de la console", ConsoleSettings.NDS_LANGUAGES, console.ndsLanguage,
                index -> updateConsole(console.withNdsLanguage(index)));
    }

    /** One choice per name; what is picked is its index. */
    private LinearLayout listed(String title, String[] names, int chosen, IntConsumer picked) {
        String[] indices = new String[names.length];
        for (int i = 0; i < indices.length; i++) indices[i] = String.valueOf(i);
        return widgets.selector(title, names, indices, String.valueOf(chosen),
                value -> picked.accept(Integer.parseInt(value)));
    }

    private void updateConsole(ConsoleSettings updated) {
        console = updated;
        console.save(activity);
    }

    private void pickBios() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("*/*");
        try {
            activity.startActivityForResult(pick, PICK_BIOS);
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(activity, "Aucune application pour choisir un fichier", Toast.LENGTH_LONG).show();
        }
    }

    /** The file picked for the BIOS, copied off the UI thread. */
    void biosPicked(Uri uri) {
        activity.io.execute(() -> {
            String message = "BIOS GBA installé";
            try (InputStream input = activity.getContentResolver().openInputStream(uri)) {
                GbaBiosRepository.install(activity.getFilesDir(), input);
            } catch (IOException | RuntimeException error) {
                message = error.getMessage() != null ? error.getMessage() : "BIOS GBA non installé";
            }
            biosChanged(message);
        });
    }

    /** IO thread: shows the file's new state, and the message if any. */
    private void biosChanged(String message) {
        boolean installed = GbaBiosRepository.installed(activity.getFilesDir());
        activity.runOnUiThread(() -> {
            if (activity.isDestroyed()) return;
            biosInstalled = installed;
            if (message != null) Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
            if (CONSOLE_GBA.equals(activity.page())) activity.showPage(CONSOLE_GBA);
        });
    }
}
