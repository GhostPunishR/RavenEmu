package com.ravenemu.app.ui.settings;
import com.ravenemu.app.ui.common.RavenIcon;
import com.ravenemu.app.ui.common.RavenTheme;
import com.ravenemu.app.bridge.FakeAchievements;
import com.ravenemu.app.data.saves.GbaBiosRepository;
import com.ravenemu.app.platform.ClearSealer;
import com.ravenemu.app.settings.AchievementAccount;
import com.ravenemu.app.settings.AchievementSettings;
import com.ravenemu.app.settings.AwardJournal;
import com.ravenemu.app.settings.CartridgeSettings;
import com.ravenemu.app.settings.ConsoleSettings;
import com.ravenemu.app.settings.ControlLayout;
import com.ravenemu.app.settings.ControlSettings;
import com.ravenemu.app.settings.LatencySettings;
import com.ravenemu.app.settings.PlaybackSettings;

import org.robolectric.shadows.ShadowDialog;
import android.widget.ListView;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** Exercises the real Java controls and persistence, without JNI: the
 * RetroAchievements module and the Keystore are stood in for. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "fr-rFR-w320dp-h320dp-mdpi", shadows = {FakeAchievements.class, ClearSealer.class})
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class PlaybackSettingsActivityTest {
    private final List<ActivityController<PlaybackSettingsActivity>> activities = new ArrayList<>();
    private SharedPreferences preferences;

    @Before public void prepare() {
        preferences = RuntimeEnvironment.getApplication().getSharedPreferences(
                PlaybackSettings.PREFERENCES, Context.MODE_PRIVATE);
        preferences.edit().clear().commit();
        GbaBiosRepository.remove(RuntimeEnvironment.getApplication().getFilesDir());
        AchievementAccount.clear(RuntimeEnvironment.getApplication());
        FakeAchievements.reset();
    }

    @After public void close() {
        for (ActivityController<PlaybackSettingsActivity> controller : activities)
            controller.pause().stop().destroy();
    }

    @Test public void everyCategoryHasItsOwnDrawnIconConsoleIncluded() {
        PlaybackSettingsActivity activity = open(null, null).get();
        String[][] expected = {{"retroachievements", "TROPHY"}, {"général", "SLIDERS"}, {"audio", "SPEAKER"},
                {"vidéo", "MONITOR"}, {"console", "GB"}, {"interface", "GAMEPAD"}, {"sauvegardes cloud", "CLOUD"},
                {"à propos", "INFO"}};
        java.util.Set<RavenIcon.Glyph> seen = new java.util.HashSet<>();
        for (String[] row : expected) {
            View category = described(activity, "Ouvrir les réglages " + row[0]);
            View icon = find(category, view -> view instanceof android.widget.ImageView
                    && ((android.widget.ImageView) view).getDrawable() instanceof RavenIcon
                    && ((RavenIcon) ((android.widget.ImageView) view).getDrawable()).glyph() != RavenIcon.Glyph.CHEVRON);
            assertNotNull(row[0], icon);
            RavenIcon.Glyph glyph = ((RavenIcon) ((android.widget.ImageView) icon).getDrawable()).glyph();
            assertEquals(row[0], RavenIcon.Glyph.valueOf(row[1]), glyph);
            assertTrue("One icon per category: " + row[0], seen.add(glyph));
        }
        View close = described(activity, "Fermer les paramètres");
        assertEquals(RavenTheme.RAVENEMU.accent,
                ((RavenIcon) ((android.widget.ImageView) close).getDrawable()).tint());
        assertNull("No chevron typed as text", find(activity, view -> view instanceof TextView
                && "›".contentEquals(((TextView) view).getText())));
    }

    @Test public void openingAnInvalidPageUsesCategoriesWithoutWritingDefaults() {
        PlaybackSettingsActivity activity = open("unknown", null).get();
        assertNotNull(described(activity, "Ouvrir les réglages audio"));
        assertNotNull(described(activity, "Ouvrir les réglages vidéo"));
        assertNotNull(text(activity, "Paramètres"));
        assertTrue(preferences.getAll().isEmpty());
        described(activity, "Ouvrir les réglages audio").performClick();
        described(activity, "Ouvrir les réglages son du jeu").performClick();
        assertTrue(toggle(activity, "Activer le son").isChecked());
        assertEquals(100, slider(activity, "Volume").getProgress());
        assertNotNull("The beta's note on the start fade",
                text(activity, "Le fondu de démarrage de 180 ms reste inchangé."));
        assertTrue(preferences.getAll().isEmpty());
    }

    @Test public void toolbarAndAndroidBackClimbOneLevelAtATime() {
        PlaybackSettingsActivity activity = open(null, null).get();
        described(activity, "Ouvrir les réglages audio").performClick();
        described(activity, "Ouvrir les réglages son du jeu").performClick();
        assertNotNull(toggle(activity, "Activer le son"));
        described(activity, "Retour aux réglages audio").performClick();
        assertNotNull(described(activity, "Ouvrir les réglages qualité du son"));
        described(activity, "Retour aux paramètres").performClick();
        assertFalse(activity.isFinishing());
        described(activity, "Ouvrir les réglages vidéo").performClick();
        described(activity, "Ouvrir les réglages taille et réglages").performClick();
        assertNotNull(toggle(activity, "Pixels entiers"));
        activity.onBackPressed();
        assertFalse(activity.isFinishing());
        assertNotNull(described(activity, "Ouvrir les réglages couleurs"));
        activity.onBackPressed();
        assertNotNull(described(activity, "Ouvrir les réglages audio"));
        activity.onBackPressed();
        assertTrue(activity.isFinishing());
    }

    @Test public void everyCategoryListsItsSubPagesInOrderAndEachComesBackToIt() {
        String[][] tree = {
                {"général", "émulation", "latence"},
                {"audio", "son du jeu", "qualité du son"},
                {"vidéo", "couleurs", "rendu", "taille et réglages"},
                {"console", "game boy et gbc", "game boy advance", "nintendo 64"},
                {"interface", "commandes tactiles", "cartouche"},
        };
        PlaybackSettingsActivity activity = open(null, null).get();
        for (String[] branch : tree) {
            described(activity, "Ouvrir les réglages " + branch[0]).performClick();
            layout(activity);
            int previous = -1;
            for (int i = 1; i < branch.length; i++) {
                View row = described(activity, "Ouvrir les réglages " + branch[i]);
                assertTrue(branch[i] + " comes after the one before", row.getTop() > previous);
                previous = row.getTop();
            }
            for (int i = 1; i < branch.length; i++) {
                described(activity, "Ouvrir les réglages " + branch[i]).performClick();
                assertNotNull(branch[i], described(activity, "Retour aux réglages " + branch[0]));
                activity.onBackPressed();
                assertNotNull(described(activity, "Ouvrir les réglages " + branch[1]));
            }
            described(activity, "Retour aux paramètres").performClick();
            assertNotNull(described(activity, "Ouvrir les réglages audio"));
        }
        assertTrue("Browsing writes nothing", preferences.getAll().isEmpty());
    }

    @Test public void oneTapMuteKeepsVolumeAndReenablingRestoresItsControl() {
        new PlaybackSettings(true, 37, true, 12, 120).save(RuntimeEnvironment.getApplication());
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.AUDIO_SOUND, null).get();
        Switch sound = toggle(activity, "Activer le son");
        SeekBar volume = slider(activity, "Volume");
        assertEquals(37, volume.getProgress());
        sound.performClick();
        assertFalse(PlaybackSettings.load(activity).audioEnabled);
        assertFalse(volume.isEnabled());
        assertEquals(37, PlaybackSettings.load(activity).audioVolume);
        sound.performClick();
        assertTrue(PlaybackSettings.load(activity).audioEnabled);
        assertTrue(volume.isEnabled());
        setAsUser(volume, 64);
        assertEquals(64, PlaybackSettings.load(activity).audioVolume);
        assertNotNull(find(activity, view -> view instanceof TextView &&
                "64 %".contentEquals(((TextView)view).getText())));
    }

    @Test public void audioPageChoosesTheResamplerAndKeepsTheVolume() {
        new PlaybackSettings(true, 37, true, 12, 120).save(RuntimeEnvironment.getApplication());
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.AUDIO_QUALITY, null).get();
        assertNotNull(text(activity, "Rééchantillonnage"));
        assertNotNull(choice(activity, "Sinc (défaut), choisi"));
        choice(activity, "Linéaire").performClick();
        assertEquals(PlaybackSettings.RESAMPLER_LINEAR, PlaybackSettings.load(activity).resampler);
        assertEquals(37, PlaybackSettings.load(activity).audioVolume);
        assertNotNull(choice(activity, "Linéaire, choisi"));
        choice(activity, "Sinc (défaut)").performClick();
        assertEquals(PlaybackSettings.RESAMPLER_SINC, PlaybackSettings.load(activity).resampler);
    }

    @Test public void videoAdjustmentsPersistAndResetPreservesAudioPreferences() {
        new PlaybackSettings(false, 23, false, 0, 100).save(RuntimeEnvironment.getApplication());
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.VIDEO_PICTURE, null).get();
        toggle(activity, "Pixels entiers").performClick();
        setAsUser(slider(activity, "Luminosité"), 72); // -50 + 72 = 22
        setAsUser(slider(activity, "Contraste"), 82); // 50 + 82 = 132
        PlaybackSettings changed = PlaybackSettings.load(activity);
        assertTrue(changed.integerScale);
        assertEquals(22, changed.brightness);
        assertEquals(132, changed.contrast);
        assertFalse(changed.frameCounter);
        toggle(activity, "Compteur d'images par seconde").performClick();
        assertTrue(PlaybackSettings.load(activity).frameCounter);
        // The reset sits on the Vidéo page, for every one of its sub-pages.
        activity.onBackPressed();
        text(activity, "Rétablir l'affichage d'origine").performClick();
        PlaybackSettings restored = PlaybackSettings.load(activity);
        assertFalse(restored.integerScale);
        assertEquals(0, restored.brightness);
        assertEquals(100, restored.contrast);
        assertFalse(restored.frameCounter);
        assertFalse(restored.audioEnabled);
        assertEquals(23, restored.audioVolume);
        described(activity, "Ouvrir les réglages taille et réglages").performClick();
        assertFalse(toggle(activity, "Pixels entiers").isChecked());
        assertEquals(50, slider(activity, "Luminosité").getProgress());
        assertEquals(50, slider(activity, "Contraste").getProgress());
    }

    @Test public void imageOptionsFollowTheBetaChoicesAndResetWithThePicture() {
        new PlaybackSettings(false, 23, false, 0, 100).save(RuntimeEnvironment.getApplication());
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.VIDEO_COLORS, null).get();
        assertNotNull(text(activity, "Profil de couleurs"));
        assertNotNull(choice(activity, "Original, choisi"));
        choice(activity, "Pocket gris").performClick();
        assertEquals(PlaybackSettings.PALETTE_POCKET, PlaybackSettings.load(activity).gbPalette);
        assertNotNull("The page shows the new choice", choice(activity, "Pocket gris, choisi"));
        toggle(activity, "Game Boy Color").performClick();
        toggle(activity, "Game Boy Advance").performClick();
        activity.onBackPressed();
        described(activity, "Ouvrir les réglages rendu").performClick();
        choice(activity, "Rémanence").performClick();
        assertNotNull(choice(activity, "Aucun (défaut), choisi"));
        choice(activity, "Lissage net").performClick();
        assertEquals(PlaybackSettings.EFFECT_SHARP, PlaybackSettings.load(activity).screenEffect);
        choice(activity, "Grille LCD").performClick();
        PlaybackSettings changed = PlaybackSettings.load(activity);
        assertEquals(PlaybackSettings.EFFECT_LCD, changed.screenEffect);
        assertTrue(changed.lcdCorrectionGbc);
        assertTrue(changed.lcdCorrectionGba);
        assertEquals(PlaybackSettings.BLENDING_GHOSTING, changed.frameBlending);
        assertEquals(PlaybackSettings.PALETTE_POCKET, changed.gbPalette);
        assertEquals(23, changed.audioVolume);
        activity.onBackPressed();
        text(activity, "Rétablir l'affichage d'origine").performClick();
        PlaybackSettings restored = PlaybackSettings.load(activity);
        assertEquals(PlaybackSettings.PALETTE_ORIGINAL, restored.gbPalette);
        assertFalse(restored.lcdCorrectionGbc);
        assertFalse(restored.lcdCorrectionGba);
        assertEquals(PlaybackSettings.BLENDING_OFF, restored.frameBlending);
        assertEquals(PlaybackSettings.EFFECT_NONE, restored.screenEffect);
        assertFalse(restored.audioEnabled);
        assertEquals(23, restored.audioVolume);
        described(activity, "Ouvrir les réglages rendu").performClick();
        assertNotNull(choice(activity, "Désactivé (défaut), choisi"));
        assertNotNull(choice(activity, "Aucun (défaut), choisi"));
        activity.onBackPressed();
        described(activity, "Ouvrir les réglages couleurs").performClick();
        assertNotNull(choice(activity, "Original, choisi"));
    }

    @Test public void consolePageFollowsTheBetaAndKeepsTheOtherSettings() {
        new PlaybackSettings(false, 23, false, 0, 100).save(RuntimeEnvironment.getApplication());
        PlaybackSettingsActivity home = open(null, null).get();
        described(home, "Ouvrir les réglages console").performClick();
        described(home, "Ouvrir les réglages game boy et gbc").performClick();
        assertNotNull(toggle(home, "Jeux Game Boy en couleurs"));
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.CONSOLE_GB, null).get();
        assertTrue("Opening the page writes nothing",
                preferences.getAll().keySet().stream().noneMatch(key -> key.startsWith("console.")));
        View bootColors = choice(activity, "Couleurs des jeux Game Boy : Celles de la boot ROM, jeu par jeu, changer");
        assertFalse("The colors wait for Game Boy games in color", bootColors.isEnabled());
        assertEquals(0, ConsoleSettings.load(activity).gbColors);

        toggle(activity, "Jeux Game Boy en couleurs").performClick();
        assertTrue(ConsoleSettings.load(activity).gbInColor);
        assertTrue(bootColors.isEnabled());
        pick(bootColors, "A + Haut : rouge");
        assertEquals(3, ConsoleSettings.load(activity).gbColors);
        assertNotNull("The page shows the new choice", choice(activity,
                "Couleurs des jeux Game Boy : A + Haut : rouge, changer"));
        toggle(activity, "Game Boy Color d'une Game Boy Advance").performClick();
        activity.onBackPressed();
        described(activity, "Ouvrir les réglages game boy advance").performClick();
        choice(activity, "Vrai BIOS, sans animation").performClick();
        ConsoleSettings changed = ConsoleSettings.load(activity);
        assertTrue(changed.gbInColor);
        assertEquals(3, changed.gbColors);
        assertTrue(changed.gbcOnGba);
        assertEquals(ConsoleSettings.BIOS_REAL_SKIP_INTRO, changed.gbaBios);
        assertEquals(23, PlaybackSettings.load(activity).audioVolume);
        assertFalse(PlaybackSettings.load(activity).audioEnabled);
        assertNotNull(text(activity, "Fichier du BIOS : absent"));
        assertNull(find(activity, view -> view instanceof TextView
                && "Retirer le fichier du BIOS".contentEquals(((TextView)view).getText())));
    }

    @Test public void theNintendoDsScreensAndLanguageAreChosenOnItsPage() {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.CONSOLE_NDS, null).get();
        pick(choice(activity, "Disposition des écrans : Haut, puis bas (défaut), changer"), "Côte à côte");
        pick(choice(activity, "Langue de la console : Français (défaut), changer"), "Allemand");
        ConsoleSettings chosen = ConsoleSettings.load(activity);
        assertEquals(ConsoleSettings.NDS_LEFT_RIGHT, chosen.ndsLayout);
        assertEquals(2, chosen.ndsLanguage);
        assertNotNull(choice(activity, "Disposition des écrans : Côte à côte, changer"));
        assertNotNull(choice(activity, "Langue de la console : Allemand, changer"));
        activity.onBackPressed();
        assertNotNull(described(activity, "Ouvrir les réglages nintendo ds"));
    }

    @Test public void theNintendo64ControllersAccessoryIsChosenOnItsPage() {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.CONSOLE_N64, null).get();
        assertNotNull(choice(activity, "Controller Pak (défaut), choisi"));
        choice(activity, "Rumble Pak").performClick();
        assertEquals(ConsoleSettings.RUMBLE_PAK, ConsoleSettings.load(activity).n64Accessory);
        assertNotNull(choice(activity, "Rumble Pak, choisi"));
        choice(activity, "Aucun").performClick();
        assertEquals(ConsoleSettings.NO_ACCESSORY, ConsoleSettings.load(activity).n64Accessory);
        activity.onBackPressed();
        assertNotNull(described(activity, "Ouvrir les réglages nintendo 64"));
    }

    @Test public void theBiosFileIsChosenCheckedAndRemoved() throws Exception {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.CONSOLE_GBA, null).get();
        text(activity, "Choisir le fichier du BIOS").performClick();
        ShadowActivity.IntentForResult pick = shadowOf(activity).getNextStartedActivityForResult();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, pick.intent.getAction());
        assertTrue(pick.intent.hasCategory(Intent.CATEGORY_OPENABLE));

        // A synthetic 16 KiB file stands for the player's BIOS.
        byte[] bios = new byte[GbaBiosRepository.SIZE];
        Arrays.fill(bios, (byte)0x2c);
        activity.onActivityResult(pick.requestCode, Activity.RESULT_OK,
                new Intent().setData(Uri.fromFile(file(activity, "gba_bios_dump.bin", bios))));
        idleIo(activity);
        assertEquals("BIOS GBA installé", ShadowToast.getTextOfLatestToast());
        assertArrayEquals(bios, GbaBiosRepository.read(activity.getFilesDir()));
        assertNotNull(text(activity, "Fichier du BIOS : installé"));
        assertNotNull(text(activity, "Remplacer le fichier du BIOS"));

        activity.onActivityResult(pick.requestCode, Activity.RESULT_OK,
                new Intent().setData(Uri.fromFile(file(activity, "rom.gba", new byte[4096]))));
        idleIo(activity);
        assertTrue(ShadowToast.getTextOfLatestToast().contains("16 Kio"));
        assertArrayEquals("A refused file keeps the installed BIOS", bios,
                GbaBiosRepository.read(activity.getFilesDir()));

        activity.onActivityResult(pick.requestCode, Activity.RESULT_CANCELED, null);
        text(activity, "Retirer le fichier du BIOS").performClick();
        idleIo(activity);
        assertNull(GbaBiosRepository.read(activity.getFilesDir()));
        assertNotNull(text(activity, "Fichier du BIOS : absent"));
        assertNotNull(text(activity, "Choisir le fichier du BIOS"));
    }

    @Test public void theCategoriesAreTheBetasInItsOrderAndEachOpensItsPage() {
        PlaybackSettingsActivity activity = open(null, null).get();
        String[] categories = {"retroachievements", "général", "audio", "vidéo", "console", "interface", "à propos"};
        int previous = -1;
        for (String category : categories) {
            View row = described(activity, "Ouvrir les réglages " + category);
            int top = row.getTop();
            assertTrue(category + " comes after the one before", top > previous);
            previous = top;
        }
        assertNull("No placeholder text", find(activity, view -> view instanceof TextView
                && ((TextView)view).getText().toString().contains("seront activés")));
        described(activity, "Ouvrir les réglages général").performClick();
        assertNotNull(text(activity, "Général"));
        assertNotNull(text(activity, "Pause automatique"));
        activity.onBackPressed();
        described(activity, "Ouvrir les réglages à propos").performClick();
        assertNotNull(text(activity, "À propos"));
    }

    @Test public void signingInKeepsTheTokenSealedAndNeverThePassword() throws Exception {
        FakeAchievements.afterAnswer.add(new String[]{"login", "Raven", "Raven Rouge", "TOKEN-9", "", ""});
        PlaybackSettingsActivity activity = retroPage();
        EditText user = (EditText)described(activity, "Nom d'utilisateur");
        EditText password = (EditText)described(activity, "Mot de passe");
        Button signIn = (Button)text(activity, "Se connecter");
        assertFalse("Nothing to send yet", signIn.isEnabled());
        user.setText("Raven");
        assertFalse(signIn.isEnabled());
        password.setText("pässwörd-secret");
        assertTrue(signIn.isEnabled());
        signIn.performClick();
        assertEquals("The field is emptied as it is sent", "", password.getText().toString());
        idleNetwork(activity);
        assertEquals("Raven", FakeAchievements.lastUser);
        assertEquals("pässwörd-secret", FakeAchievements.lastPassword);
        assertTrue("The account page's instance is closed", FakeAchievements.log.stream().anyMatch(l -> l.startsWith("destroy ")));
        AchievementAccount stored = AchievementAccount.load(activity);
        assertEquals("TOKEN-9", stored.token);
        assertEquals("Raven Rouge", stored.displayName);
        assertEquals(34, stored.softcorePoints);
        assertEquals(12, stored.hardcorePoints);
        assertNotNull(text(activity, "Raven Rouge"));
        assertNotNull(text(activity, "@Raven"));
        assertNotNull(text(activity, "Softcore : 34 points  ·  Hardcore : 12 points"));
        assertTrue("Signing in writes no preference", preferences.getAll().isEmpty());
        File data = activity.getFilesDir().getParentFile();
        assertFalse("The password is stored nowhere", contains(data, "pässwörd-secret"));
        assertFalse("The token is never in plain text", contains(data, "TOKEN-9"));
        // Réessayer checks the stored token; Déconnexion forgets it.
        FakeAchievements.afterAnswer.add(new String[]{"login", "Raven", "Raven Rouge", "TOKEN-9", "", ""});
        described(activity, "Actualiser le compte RetroAchievements").performClick();
        idleNetwork(activity);
        assertEquals("TOKEN-9", FakeAchievements.lastToken);
        assertNotNull(text(activity, "Raven Rouge"));
        assertTrue(AwardJournal.open(activity).remember(new AwardJournal.Award("Raven",
                "https://retroachievements.org/dorequest.php", "r=awardachievement&u=Raven&t=TOKEN-9&a=1&h=0&v=s",
                "application/x-www-form-urlencoded")));
        // Asked first, with the unlock it would lose; "Annuler" keeps everything.
        described(activity, "Se déconnecter de RetroAchievements").performClick();
        idleIo(activity);
        AlertDialog asked = ShadowAlertDialog.getLatestAlertDialog();
        assertEquals(AchievementAccount.SIGN_OUT_TITLE, shadowOf(asked).getTitle().toString());
        assertEquals(AchievementAccount.signOutMessage(1), shadowOf(asked).getMessage().toString());
        assertTrue(shadowOf(asked).getMessage().toString().startsWith("1 succès gagné hors ligne"));
        asked.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idleIo(activity);
        assertNotNull(AchievementAccount.load(activity));
        assertEquals(1, AwardJournal.open(activity).forAccount("Raven").size());
        described(activity, "Se déconnecter de RetroAchievements").performClick();
        idleIo(activity);
        // The account is still being forgotten (the storage thread held): Réessayer waits.
        java.util.concurrent.CountDownLatch forgetting = new java.util.concurrent.CountDownLatch(1);
        ExecutorService io = ReflectionHelpers.getField(activity, "io");
        io.execute(() -> {
            try { forgetting.await(5, TimeUnit.SECONDS); } catch (InterruptedException stop) {
                Thread.currentThread().interrupt();
            }
        });
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse("Until the account is forgotten, Réessayer cannot save it back",
                described(activity, "Actualiser le compte RetroAchievements").isEnabled());
        forgetting.countDown();
        idleIo(activity);
        assertNull(AchievementAccount.load(activity));
        assertTrue("The unlocks still waiting go with the account",
                AwardJournal.open(activity).forAccount("Raven").isEmpty());
        assertNotNull(described(activity, "Nom d'utilisateur"));
    }

    /** Stored but unreadable (another key, damaged bytes): said so above the
     * form, never shown as merely signed out; the file is left as it is. */
    @Test public void anUnreadableStoredAccountIsToldNotShownSignedOut() throws Exception {
        File stored = new File(RuntimeEnvironment.getApplication().getNoBackupFilesDir(), "retroachievements.account");
        byte[] damaged = {1, 2, 3};
        Files.write(stored.toPath(), damaged);
        PlaybackSettingsActivity activity = retroPage();
        assertNotNull(text(activity, AchievementAccount.UNREADABLE));
        assertNotNull("Signing in again replaces it", described(activity, "Nom d'utilisateur"));
        assertArrayEquals("Nothing deleted", damaged, Files.readAllBytes(stored.toPath()));
    }

    @Test public void aRefusedOrUnreachableLoginSaysWhyAndStoresNothing() throws Exception {
        FakeAchievements.afterAnswer.add(new String[]{"login_error", "Invalid User/Password combination. Please try again",
                "", "refused", "", ""});
        PlaybackSettingsActivity activity = retroPage();
        ((EditText)described(activity, "Nom d'utilisateur")).setText("Raven");
        ((EditText)described(activity, "Mot de passe")).setText("wrong");
        text(activity, "Se connecter").performClick();
        idleNetwork(activity);
        assertNotNull(text(activity, "Invalid User/Password combination. Please try again"));
        assertNull(AchievementAccount.load(activity));
        assertEquals("The name typed is kept", "Raven",
                ((EditText)described(activity, "Nom d'utilisateur")).getText().toString());
        FakeAchievements.afterAnswer.add(new String[]{"login_error", "", "", "offline", "", ""});
        ((EditText)described(activity, "Mot de passe")).setText("again");
        text(activity, "Se connecter").performClick();
        idleNetwork(activity);
        assertNotNull(text(activity, "RetroAchievements est injoignable. Vérifiez la connexion puis réessayez."));
        assertNull(AchievementAccount.load(activity));
    }

    @Test public void notificationsFollowTheBetaAndHardcoreWaitsForApproval() throws Exception {
        PlaybackSettingsActivity activity = retroPage();
        assertTrue("Opening the page writes nothing", preferences.getAll().isEmpty());
        toggle(activity, "Déblocages et bilan").performClick();
        toggle(activity, "Progression des succès").performClick();
        toggle(activity, "Son des succès").performClick();
        // RetroArch's six anchors, the centred top one chosen.
        pick(choice(activity, "Position des popups : En haut au centre (défaut), changer"), "En bas à droite");
        assertEquals(AchievementSettings.BOTTOM_RIGHT, AchievementSettings.load(activity).position);
        pick(choice(activity, "Position des popups : En bas à droite, changer"), "En bas au centre");
        setAsUser(slider(activity, "Durée des déblocages"), 10 - AchievementSettings.POPUP_MIN);
        setAsUser(slider(activity, "Durée des progressions"), 0);
        AchievementSettings saved = AchievementSettings.load(activity);
        assertFalse(saved.unlockPopups);
        assertFalse(saved.progressPopups);
        assertFalse(saved.sound);
        assertEquals(AchievementSettings.BOTTOM, saved.position);
        assertEquals(10, saved.popupSeconds);
        assertEquals(1, saved.progressSeconds);
        assertNotNull(text(activity, "Mode Hardcore indisponible"));
        assertNull("No Hardcore switch before RetroAchievements approves RavenEmu", find(activity, view ->
                view instanceof Switch && view.getContentDescription() != null
                        && view.getContentDescription().toString().startsWith("Mode Hardcore")));
        assertNotNull(text(activity, "Mode Softcore · SDK officiel rcheevos/12.5"));
    }

    @Test @Config(shadows = {FakeAchievements.class, ClearSealer.class, com.ravenemu.app.settings.ApprovedHardcore.class})
    public void onceApprovedHardcoreHasItsSwitch() throws Exception {
        PlaybackSettingsActivity activity = retroPage();
        assertNull(find(activity, view -> view instanceof TextView
                && "Mode Hardcore indisponible".contentEquals(((TextView)view).getText())));
        toggle(activity, "Mode Hardcore").performClick();
        assertTrue(AchievementSettings.load(activity).hardcore);
    }

    @Test public void aboutOpensTheLegalDocumentsAndTheLicencesInTheAppAndTheSourcesOnline() {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.ABOUT, null).get();
        find(activity, view -> view.getContentDescription() != null
                && view.getContentDescription().toString().startsWith("Licences et crédits.")).performClick();
        Intent licences = shadowOf(activity).getNextStartedActivity();
        assertEquals(LicensesActivity.class.getName(), licences.getComponent().getClassName());
        find(activity, view -> view.getContentDescription() != null
                && view.getContentDescription().toString().startsWith("RavenCore.")).performClick();
        Intent source = shadowOf(activity).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, source.getAction());
        assertEquals("https://github.com/GhostPunishR/RavenCore", source.getDataString());
        // Read inside the app, as in the beta, never on GitHub.
        find(activity, view -> view.getContentDescription() != null
                && view.getContentDescription().toString().startsWith("Politique de confidentialité.")).performClick();
        Intent privacy = shadowOf(activity).getNextStartedActivity();
        assertEquals(LegalDocumentActivity.class.getName(), privacy.getComponent().getClassName());
        assertEquals(LegalDocumentActivity.PRIVACY, privacy.getStringExtra(LegalDocumentActivity.EXTRA_DOCUMENT));
        find(activity, view -> view.getContentDescription() != null
                && view.getContentDescription().toString().startsWith("Conditions d'utilisation.")).performClick();
        Intent terms = shadowOf(activity).getNextStartedActivity();
        assertEquals(LegalDocumentActivity.class.getName(), terms.getComponent().getClassName());
        assertEquals(LegalDocumentActivity.TERMS, terms.getStringExtra(LegalDocumentActivity.EXTRA_DOCUMENT));
    }

    @Test public void interfacePageSetsTheTouchControlsAndResetsThem() {
        new PlaybackSettings(false, 23, false, 0, 100).save(RuntimeEnvironment.getApplication());
        PlaybackSettingsActivity home = open(null, null).get();
        described(home, "Ouvrir les réglages interface").performClick();
        described(home, "Ouvrir les réglages commandes tactiles").performClick();
        assertNotNull(toggle(home, "Retour haptique"));
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.INTERFACE_CONTROLS, null).get();
        assertTrue("Opening the page writes nothing",
                preferences.getAll().keySet().stream().noneMatch(key -> key.startsWith("controls.")));
        assertEquals(20, slider(activity, "Taille des commandes").getProgress());
        assertEquals(26, slider(activity, "Espacement vertical").getProgress());
        assertNotNull(choice(activity, "Classique (défaut), choisi"));

        toggle(activity, "Retour haptique").performClick();
        setAsUser(slider(activity, "Taille des commandes"), 32); // 80 + 32 = 112 %
        setAsUser(slider(activity, "Espacement vertical"), 10); // 20 + 10 = 30 dp
        assertNotNull(text(activity, "30 dp"));
        choice(activity, "Contraste élevé").performClick();
        ControlSettings changed = ControlSettings.load(activity);
        assertTrue(changed.haptics);
        assertEquals(112, changed.scale);
        assertEquals(30, changed.gap);
        assertTrue(changed.highContrast());
        assertNotNull(choice(activity, "Contraste élevé, choisi"));
        assertEquals(23, PlaybackSettings.load(activity).audioVolume);

        ControlLayout.DEFAULT.with(1, 40, 0).save(activity, "gb", false);
        ControlLayout.DEFAULT.with(0, 0, -60).save(activity, "gb", true);
        assertNotNull(find(activity, view -> view instanceof TextView
                && ((TextView)view).getText().toString().contains("« Déplacer les boutons »")));
        text(activity, "Réinitialiser les commandes").performClick();
        assertEquals("The buttons go back too", ControlLayout.DEFAULT, ControlLayout.load(activity, "gb", false));
        assertEquals(ControlLayout.DEFAULT, ControlLayout.load(activity, "gb", true));
        ControlSettings restored = ControlSettings.load(activity);
        assertFalse(restored.haptics);
        assertEquals(100, restored.scale);
        assertEquals(46, restored.gap);
        assertFalse(restored.highContrast());
        assertFalse(toggle(activity, "Retour haptique").isChecked());
        assertEquals(20, slider(activity, "Taille des commandes").getProgress());
        assertNotNull(choice(activity, "Classique (défaut), choisi"));
        assertFalse(PlaybackSettings.load(activity).audioEnabled);
    }

    @Test public void generalPageSetsThePreemptiveFrames() {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.GENERAL_LATENCY, null).get();
        assertNotNull(text(activity, "Images préventives"));
        assertTrue("Opening the page writes nothing",
                preferences.getAll().keySet().stream().noneMatch(key -> key.startsWith("latency.")));
        pick(choice(activity, "Images préventives : Désactivées (défaut), changer"), "2 images");
        assertEquals(2, LatencySettings.load(activity).preemptiveFrames);
        assertNotNull(choice(activity, "Images préventives : 2 images, changer"));
        PlaybackSettingsActivity reopened = open(PlaybackSettingsActivity.GENERAL_LATENCY, null).get();
        pick(choice(reopened, "Images préventives : 2 images, changer"), "Désactivées (défaut)");
        assertEquals(0, LatencySettings.load(reopened).preemptiveFrames);
    }

    @Test public void theSkinDeltaPageChoosesAndDeletesTheInstalledSkins() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        File work = new File(app.getCacheDir(), "skin-work");
        assertTrue(work.isDirectory() || work.mkdirs());
        PlaybackSettingsActivity empty = open(PlaybackSettingsActivity.INTERFACE_SKINS, null).get();
        idleIo(empty);
        assertNotNull(text(empty, "Aucun skin installé : commandes classiques."));
        assertNotNull(text(empty, "Importer un fichier .deltaskin"));

        com.ravenemu.app.data.skins.DeltaSkinFixtures.install(com.ravenemu.app.data.skins.DeltaSkins.root(app), work, "Test");
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.INTERFACE_SKINS, null).get();
        idleIo(activity);
        assertNotNull(text(activity, "Test"));
        assertNotNull(text(activity, "Game Boy / Game Boy Color"));
        described(activity, "Utiliser le skin Test").performClick();
        idleIo(activity);
        assertEquals(com.ravenemu.app.data.skins.DeltaSkinFixtures.IDENTIFIER,
                preferences.getString("skins.selected.gb_gbc", null));
        assertNotNull(text(activity, "Game Boy / Game Boy Color · utilisé"));
        described(activity, "Retirer le skin Test").performClick();
        idleIo(activity);
        assertNull("Back to the classic controls", preferences.getString("skins.selected.gb_gbc", null));
        described(activity, "Utiliser le skin Test").performClick();
        idleIo(activity);

        described(activity, "Supprimer le skin Test").performClick();
        android.app.AlertDialog confirm = (android.app.AlertDialog) org.robolectric.shadows.ShadowAlertDialog
                .getLatestAlertDialog();
        assertTrue(confirm.isShowing());
        confirm.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        idleIo(activity);
        assertEquals("Skin supprimé", ShadowToast.getTextOfLatestToast());
        assertNotNull(text(activity, "Aucun skin installé : commandes classiques."));
        assertNull("A deleted skin is no longer chosen", preferences.getString("skins.selected.gb_gbc", null));
    }

    @Test public void aFileThatIsNotADeltaSkinIsRefusedWithTheBetasMessage() throws Exception {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.INTERFACE, null).get();
        described(activity, "Ouvrir les réglages skin delta").performClick();
        idleIo(activity);
        text(activity, "Importer un fichier .deltaskin").performClick();
        ShadowActivity.IntentForResult pick = shadowOf(activity).getNextStartedActivityForResult();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, pick.intent.getAction());
        activity.onActivityResult(pick.requestCode, Activity.RESULT_OK,
                new Intent().setData(Uri.fromFile(file(activity, "skin.zip", new byte[]{'P', 'K', 3, 4}))));
        idleIo(activity);
        assertEquals("Le fichier doit porter l'extension .deltaskin", ShadowToast.getTextOfLatestToast());
        assertNotNull(text(activity, "Aucun skin installé : commandes classiques."));
    }

    @Test public void theThemePageRecolorsTheSettingsAtOnceAndStaysOnItsPage() {
        ActivityController<PlaybackSettingsActivity> controller = open(PlaybackSettingsActivity.INTERFACE, null);
        PlaybackSettingsActivity activity = controller.get();
        assertSame(RavenTheme.RAVENEMU, activity.theme());
        described(activity, "Ouvrir les réglages thème").performClick();
        assertNotNull(described(activity, "Retour aux réglages interface"));
        assertNotNull(described(activity, "RavenEmu (défaut), choisi"));
        assertNotNull(described(activity, "NVIDIA"));
        assertNull("Opening the page writes nothing", preferences.getString("interface.theme", null));

        described(activity, "NVIDIA").performClick();
        assertEquals("nvidia", preferences.getString("interface.theme", null));
        shadowOf(Looper.getMainLooper()).idle();
        PlaybackSettingsActivity recreated = controller.get();
        assertNotSame("Created again in the new colours", activity, recreated);
        layout(recreated);
        assertSame(RavenTheme.NVIDIA, recreated.theme());
        View chosen = described(recreated, "NVIDIA, choisi");
        assertEquals("MaterialUI's highlight", RavenTheme.NVIDIA.selected,
                ((android.graphics.drawable.ColorDrawable) chosen.getBackground()).getColor());
        View back = described(recreated, "Retour aux réglages interface");
        assertEquals(RavenTheme.NVIDIA.accent, ((RavenIcon) ((android.widget.ImageView) back).getDrawable()).tint());
        View root = find(recreated, view -> "playback.settings.root".equals(view.getTag()));
        assertEquals(RavenTheme.NVIDIA.background,
                ((android.graphics.drawable.ColorDrawable) root.getBackground()).getColor());

        described(recreated, "RavenEmu (défaut)").performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("ravenemu", preferences.getString("interface.theme", null));
        assertSame(RavenTheme.RAVENEMU, controller.get().theme());
    }

    @Test public void nvidiaSwitchesTakeRetroArchsColours() {
        RavenTheme.store(RuntimeEnvironment.getApplication(), RavenTheme.NVIDIA);
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.INTERFACE_CARTRIDGE, null).get();
        Switch rumble = toggle(activity, "Vibration de la cartouche");
        int[] on = {android.R.attr.state_checked}, off = {};
        assertEquals(RavenTheme.NVIDIA.switchOn, rumble.getThumbTintList().getColorForState(on, 0));
        assertEquals(RavenTheme.NVIDIA.switchOnTrack, rumble.getTrackTintList().getColorForState(on, 0));
        assertEquals(RavenTheme.NVIDIA.switchOff, rumble.getThumbTintList().getColorForState(off, 0));
        assertEquals(RavenTheme.NVIDIA.switchOffTrack, rumble.getTrackTintList().getColorForState(off, 0));
    }

    @Test public void interfacePageSetsTheCartridgeMotorTheSensorsAndTheSun() {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.INTERFACE_CARTRIDGE, null).get();
        assertTrue("Opening the page writes nothing",
                preferences.getAll().keySet().stream().noneMatch(key -> key.startsWith("cartridge.")));
        assertTrue(toggle(activity, "Vibration de la cartouche").isChecked());
        assertTrue(toggle(activity, "Capteurs du téléphone").isChecked());
        Switch solarAuto = toggle(activity, "Soleil automatique (Boktai)");
        SeekBar sun = slider(activity, "Soleil (Boktai)");
        assertTrue(solarAuto.isChecked());
        assertTrue(solarAuto.isEnabled());
        assertFalse("The light sensor sets the sun", sun.isEnabled());
        assertEquals("By tens: 50 %", 5, sun.getProgress());
        assertEquals(10, sun.getMax());

        toggle(activity, "Vibration de la cartouche").performClick();
        assertFalse(CartridgeSettings.load(activity).rumble);
        toggle(activity, "Capteurs du téléphone").performClick();
        assertFalse("Without the sensors, no automatic sun", solarAuto.isEnabled());
        assertTrue(sun.isEnabled());
        ((View)solarAuto.getParent()).performClick();
        assertTrue("A greyed-out row stays as it is", CartridgeSettings.load(activity).solarAuto);
        setAsUser(sun, 8);
        assertNotNull(text(activity, "80 %"));
        CartridgeSettings saved = CartridgeSettings.load(activity);
        assertFalse(saved.rumble);
        assertFalse(saved.sensors);
        assertTrue(saved.solarAuto);
        assertEquals(80, saved.solarLevel);

        toggle(activity, "Capteurs du téléphone").performClick();
        toggle(activity, "Soleil automatique (Boktai)").performClick();
        assertTrue("The chosen sun, with the sensors on", sun.isEnabled());
        // As in the beta, resetting the controls leaves the cartridge alone.
        activity.onBackPressed();
        described(activity, "Ouvrir les réglages commandes tactiles").performClick();
        text(activity, "Réinitialiser les commandes").performClick();
        activity.onBackPressed();
        described(activity, "Ouvrir les réglages cartouche").performClick();
        CartridgeSettings kept = CartridgeSettings.load(activity);
        assertFalse(kept.rumble);
        assertTrue(kept.sensors);
        assertFalse(kept.solarAuto);
        assertEquals(80, kept.solarLevel);
        assertEquals(8, slider(activity, "Soleil (Boktai)").getProgress());
        assertTrue(slider(activity, "Soleil (Boktai)").isEnabled());
    }

    @Test public void recreationKeepsVideoPageAndScrollWithoutOverwritingStoredValues() {
        new PlaybackSettings(false, 29, true, 11, 117).save(RuntimeEnvironment.getApplication());
        Map<String, ?> before = preferences.getAll();
        ActivityController<PlaybackSettingsActivity> first = open(PlaybackSettingsActivity.AUDIO, null);
        described(first.get(), "Retour aux paramètres").performClick();
        described(first.get(), "Ouvrir les réglages vidéo").performClick();
        described(first.get(), "Ouvrir les réglages couleurs").performClick();
        layout(first.get());
        ScrollView previous = scroll(first.get());
        previous.scrollTo(0, 60);
        int savedScroll = previous.getScrollY();
        assertTrue("Video settings must remain scrollable on a low landscape-sized screen", savedScroll > 0);
        Bundle saved = new Bundle();
        first.saveInstanceState(saved).pause().stop().destroy();
        activities.remove(first);
        PlaybackSettingsActivity recreated = open(PlaybackSettingsActivity.AUDIO, saved).get();
        assertNotNull(choice(recreated, "Original, choisi"));
        assertEquals(savedScroll, scroll(recreated).getScrollY());
        assertEquals(before, preferences.getAll());
        // Back from the restored sub-page: its category, then the picture's settings.
        described(recreated, "Retour aux réglages vidéo").performClick();
        described(recreated, "Ouvrir les réglages taille et réglages").performClick();
        assertTrue(toggle(recreated, "Pixels entiers").isChecked());
        assertEquals(61, slider(recreated, "Luminosité").getProgress());
        assertEquals(67, slider(recreated, "Contraste").getProgress());
    }

    @Test public void insetsProtectTheToolbarAndBottomAndBackOnlyClosesThisActivity() {
        PlaybackSettingsActivity activity = open(PlaybackSettingsActivity.VIDEO, null).get();
        View root = find(activity, view -> "playback.settings.root".equals(view.getTag()));
        assertNotNull(root);
        WindowInsets insets = new WindowInsets.Builder().setInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout(),
                Insets.of(13, 32, 7, 41)).build();
        root.dispatchApplyWindowInsets(insets);
        root.dispatchApplyWindowInsets(insets);
        assertEquals(13, root.getPaddingLeft());
        assertEquals(32, root.getPaddingTop());
        assertEquals(7, root.getPaddingRight());
        assertEquals(41, root.getPaddingBottom());
        described(activity, "Retour aux paramètres").performClick();
        assertFalse(activity.isFinishing());
        described(activity, "Fermer les paramètres").performClick();
        assertTrue(activity.isFinishing());
    }

    private ActivityController<PlaybackSettingsActivity> open(String page, Bundle saved) {
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), PlaybackSettingsActivity.class)
                .putExtra(PlaybackSettingsActivity.EXTRA_PAGE, page);
        ActivityController<PlaybackSettingsActivity> controller = Robolectric.buildActivity(
                PlaybackSettingsActivity.class, intent).create(saved).start().resume().visible();
        activities.add(controller);
        layout(controller.get());
        return controller;
    }

    private static void layout(PlaybackSettingsActivity activity) {
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 320, 320);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static File file(PlaybackSettingsActivity activity, String name, byte[] bytes) throws IOException {
        File file = new File(activity.getCacheDir(), name);
        try (FileOutputStream out = new FileOutputStream(file)) { out.write(bytes); }
        return file;
    }

    /** The RetroAchievements page, once the stored account was read. */
    private PlaybackSettingsActivity retroPage() throws Exception {
        PlaybackSettingsActivity activity = open(null, null).get();
        described(activity, "Ouvrir les réglages retroachievements").performClick();
        idleIo(activity);
        assertNotNull(text(activity, "RetroAchievements"));
        return activity;
    }

    private static void idleNetwork(PlaybackSettingsActivity activity) throws Exception {
        ExecutorService network = ReflectionHelpers.getField(activity, "network");
        network.submit(() -> {}).get(5, TimeUnit.SECONDS);
        idleIo(activity);
    }

    /** Whether any file under `root` holds the text, in UTF-8. */
    private static boolean contains(File root, String text) throws IOException {
        byte[] wanted = text.getBytes(StandardCharsets.UTF_8);
        File[] children = root.listFiles();
        if (children == null) return false;
        for (File child : children) {
            if (child.isDirectory()) { if (contains(child, text)) return true; continue; }
            byte[] bytes = Files.readAllBytes(child.toPath());
            outer:
            for (int i = 0; i + wanted.length <= bytes.length; i++) {
                for (int j = 0; j < wanted.length; j++) if (bytes[i + j] != wanted[j]) continue outer;
                return true;
            }
        }
        return false;
    }

    private static void idleIo(PlaybackSettingsActivity activity) throws Exception {
        ExecutorService io = ReflectionHelpers.getField(activity, "io");
        io.submit(() -> {}).get(5, TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
        layout(activity);
    }

    private static void setAsUser(SeekBar slider, int progress) {
        slider.setProgress(progress);
        shadowOf(slider).getOnSeekBarChangeListener().onProgressChanged(slider, progress, true);
    }

    private static ScrollView scroll(PlaybackSettingsActivity activity) {
        return (ScrollView)find(activity, view -> "playback.settings.scroll".equals(view.getTag()));
    }

    private static Switch toggle(PlaybackSettingsActivity activity, String label) {
        View view = find(activity, candidate -> candidate instanceof Switch &&
                candidate.getContentDescription() != null &&
                candidate.getContentDescription().toString().startsWith(label + "."));
        assertNotNull(label, view);
        return (Switch)view;
    }

    private static SeekBar slider(PlaybackSettingsActivity activity, String label) {
        View view = find(activity, candidate -> candidate instanceof SeekBar &&
                candidate.getContentDescription() != null &&
                candidate.getContentDescription().toString().startsWith(label + ","));
        assertNotNull(label, view);
        return (SeekBar)view;
    }

    private static View choice(PlaybackSettingsActivity activity, String description) {
        View view = find(activity, candidate -> candidate.isClickable() &&
                description.contentEquals(candidate.getContentDescription() == null ? ""
                        : candidate.getContentDescription()));
        assertNotNull(description, view);
        return view;
    }

    /** Opens a selector and takes one of its choices. */
    private static void pick(View selector, String label) {
        selector.performClick();
        ListView list = ((AlertDialog)ShadowDialog.getLatestDialog()).getListView();
        for (int i = 0; i < list.getCount(); i++) {
            if (!label.contentEquals((CharSequence)list.getItemAtPosition(i))) continue;
            list.performItemClick(null, i, list.getItemIdAtPosition(i));
            shadowOf(Looper.getMainLooper()).idle();
            return;
        }
        fail("No such choice: " + label);
    }

    private static View described(PlaybackSettingsActivity activity, String description) {
        View view = find(activity, candidate -> description.contentEquals(
                candidate.getContentDescription() == null ? "" : candidate.getContentDescription()));
        assertNotNull(description, view);
        return view;
    }

    private static View text(PlaybackSettingsActivity activity, String value) {
        View view = find(activity, candidate -> candidate instanceof TextView &&
                value.contentEquals(((TextView)candidate).getText()));
        assertNotNull(value, view);
        return view;
    }

    private static View find(PlaybackSettingsActivity activity, java.util.function.Predicate<View> match) {
        return find(activity.getWindow().getDecorView(), match);
    }

    private static View find(View root, java.util.function.Predicate<View> match) {
        if (match.test(root)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), match);
                if (found != null) return found;
            }
        }
        return null;
    }
}
