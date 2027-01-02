package com.ravenemu.app.ui.settings;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;
import com.ravenemu.app.platform.DoNotDisturb;
import com.ravenemu.app.settings.LatencySettings;

import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.GENERAL_EMULATION;
import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.GENERAL_LATENCY;
import static com.ravenemu.app.ui.settings.PlaybackSettingsActivity.GENERAL_NOTIFICATIONS;

/** Settings → Général: the automatic pause, the phone's notifications and the latency. */
final class GeneralSettingsPages {
    private final PlaybackSettingsActivity activity;
    private final SettingsWidgets widgets;

    GeneralSettingsPages(PlaybackSettingsActivity activity, SettingsWidgets widgets) {
        this.activity = activity;
        this.widgets = widgets;
    }

    /** The beta's Général page; its link cable, online covers and diagnostics
     * wait for those native features, as the beta hides them without them. */
    void generalPage() {
        widgets.category("Émulation", "Pause automatique", GENERAL_EMULATION, null);
        widgets.category("Notifications", "Ne pas déranger pendant le jeu", GENERAL_NOTIFICATIONS, null);
        widgets.category("Latence", "Images préventives", GENERAL_LATENCY, null);
    }

    /** The phone's own quiet mode, a native addition at the owner's request. */
    void generalNotificationsPage() {
        widgets.settingSwitch("Ne pas déranger pendant le jeu",
                "Tant que le jeu est à l'écran, le téléphone passe en mode « Ne pas déranger » : les autres "
                        + "applications ne sonnent plus et, selon les réglages de ce mode, n'affichent plus de "
                        + "bannière. Vos exceptions (alarmes, appels autorisés) passent toujours. Le téléphone "
                        + "redevient comme avant dès que vous quittez le jeu. Si ce mode est déjà actif, RavenEmu "
                        + "n'y touche pas.",
                DoNotDisturb.wanted(activity), enabled -> {
                    DoNotDisturb.setWanted(activity, enabled);
                    if (enabled && !DoNotDisturb.allowed(activity)) openAccess();
                    activity.showPage(GENERAL_NOTIFICATIONS);
                });
        if (!DoNotDisturb.wanted(activity)) return;
        if (!DoNotDisturb.allowed(activity)) {
            widgets.description("Autorisation à donner",
                    "Sans elle, rien ne change. Android la donne dans sa page « Accès Ne pas déranger » : "
                            + "activez-y RavenEmu, puis revenez ici.");
            widgets.textButton("Ouvrir la page d'Android", activity.theme().accent)
                    .setOnClickListener(view -> openAccess());
        } else if (DoNotDisturb.mutesGames(activity)) {
            widgets.description("Votre mode coupe aussi le son des jeux",
                    "RavenEmu ne l'active donc pas. Dans les réglages « Ne pas déranger » d'Android, autorisez les "
                            + "sons multimédias.");
        } else {
            widgets.description("Autorisation donnée", "Le mode s'active à l'ouverture d'un jeu.");
        }
    }

    private void openAccess() {
        try {
            activity.startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(activity, "Ce téléphone n'a pas cette page", Toast.LENGTH_LONG).show();
        }
    }

    void generalEmulationPage() {
        widgets.description("Pause automatique",
                "Le jeu et son audio sont suspendus lorsque RavenEmu passe en arrière-plan ou lorsque le "
                        + "panneau de jeu est ouvert. Ce comportement est fixe pour protéger la partie.");
    }

    /** A native addition after RetroArch's preemptive frames (the C frontend). */
    void generalLatencyPage() {
        widgets.description("Images préventives",
                "Quand une touche change, RavenEmu rejoue aussitôt les dernières images avec elle : le jeu "
                        + "répond une à trois images plus tôt (environ 17 ms chacune). Chaque appui fait émuler "
                        + "ces images en plus ; si le téléphone ne suit pas, le réglage baisse de lui-même pour "
                        + "le jeu en cours. Au-delà du retard propre au jeu, l'image saute : commencez par une.");
        widgets.selector("Images préventives",
                new String[]{"Désactivées (défaut)", "1 image", "2 images", "3 images"},
                new String[]{"0", "1", "2", "3"}, String.valueOf(LatencySettings.load(activity).preemptiveFrames),
                value -> new LatencySettings(Integer.parseInt(value)).save(activity));
    }
}
