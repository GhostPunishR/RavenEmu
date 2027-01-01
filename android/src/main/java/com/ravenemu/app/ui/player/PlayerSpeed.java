package com.ravenemu.app.ui.player;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.ui.common.RavenIcon;
import java.util.Locale;

/** Fast forward, as in the beta: the game runs up to four times faster, as far
 * as the phone can, from the bar's », the game menu's switch or the click of a
 * controller's right stick. Off for each new game, and never for linked ones.
 * Its speed shows over the picture, as does any game's with Settings → Vidéo →
 * Compteur d'images par seconde. UI thread, but for drawn(). */
final class PlayerSpeed {
    private final PlayerActivity activity;
    private boolean fastForward, counter;
    /** The bar's button, null for linked games; the speed over the picture. */
    private ImageView button;
    private TextView badge;
    /** The console frames run in a second, -1 until they are measured. */
    private double rate = -1;
    /** Whether the emulation thread counts the frames. */
    private volatile boolean measuring;
    /** Emulation thread. */
    private final SpeedMeter meter = new SpeedMeter();

    PlayerSpeed(PlayerActivity activity) {
        this.activity = activity;
    }

    boolean fastForward() { return fastForward; }

    /** The bar's », hidden until a game is open. */
    View button() {
        button = RavenIcon.button(activity, RavenIcon.Glyph.FAST_FORWARD, activity.theme.text, 24, "Avance rapide");
        button.setVisibility(View.GONE);
        button.setOnClickListener(view -> toggle());
        return button;
    }

    /** Over the top left corner of the picture, under a skin too. */
    void addBadge(FrameLayout picture) {
        badge = new TextView(activity);
        badge.setTextColor(activity.theme.accent);
        badge.setTextSize(13);
        badge.setTypeface(null, Typeface.BOLD);
        badge.setSingleLine(true);
        badge.setPadding(activity.dp(10), activity.dp(4), activity.dp(10), activity.dp(4));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xcc000000);
        background.setCornerRadius(activity.dp(8));
        badge.setBackground(background);
        // It changes every second: the button says what matters.
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        badge.setVisibility(View.GONE);
        FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        place.setMargins(activity.dp(10), activity.dp(10), activity.dp(10), activity.dp(10));
        picture.addView(badge, place);
    }

    /** A game opened, at its own speed: the native side starts each one so. */
    void gameOpened() {
        fastForward = false;
        if (button != null) button.setVisibility(View.VISIBLE);
        refresh();
    }

    /** Returns whether the game takes it: not without a game, nor linked ones. */
    boolean toggle() {
        if (!available()) return false;
        setFastForward(!fastForward);
        return true;
    }

    void setFastForward(boolean on) {
        if (on == fastForward || !available()) return;
        fastForward = on;
        activity.queueCore(() -> {
            NativeBridge.setFastForward(on);
            meter.restart();
        });
        refresh();
    }

    /** Settings → Vidéo → Compteur d'images par seconde, linked games' too. */
    void setCounter(boolean shown) {
        if (shown == counter) return;
        counter = shown;
        refresh();
    }

    private boolean available() {
        return !activity.disposed.get() && !activity.linkMode && activity.loadedSystem != null;
    }

    private void refresh() {
        rate = -1;
        measuring = fastForward || counter;
        if (button != null) {
            ((RavenIcon) button.getDrawable()).setTint(fastForward ? activity.theme.accent : activity.theme.text);
            button.setContentDescription(fastForward ? "Arrêter l'avance rapide" : "Avance rapide");
        }
        if (activity.playerMenu != null) activity.playerMenu.setFastForward(fastForward);
        showBadge();
    }

    /** Emulation thread: the console frames run for the picture just drawn. */
    void drawn(int frames, boolean playing, long now) {
        if (!measuring || !playing) {
            meter.restart();
            return;
        }
        double measured = meter.add(frames, now);
        if (measured >= 0) activity.runOnUiThread(() -> {
            if (activity.disposed.get()) return;
            rate = measured;
            showBadge();
        });
    }

    private void showBadge() {
        if (badge == null) return;
        String text = label(fastForward, counter, rate, activity.gameFps);
        if (text.contentEquals(badge.getText())) return;
        badge.setText(text);
        badge.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** What the picture shows: « »  ×3,5 » in fast forward, « 60 FPS · 100 % »
     * with the counter; until the speed is measured, « » » or nothing. */
    static String label(boolean fastForward, boolean counter, double rate, double consoleRate) {
        if (rate < 0 || !(consoleRate > 0)) return fastForward ? "»" : "";
        if (counter) return (fastForward ? "»  " : "")
                + Math.round(rate) + " FPS · " + Math.round(100 * rate / consoleRate) + " %";
        if (!fastForward) return "";
        String speed = String.format(Locale.FRANCE, "%.1f", rate / consoleRate);
        return "»  ×" + (speed.endsWith(",0") ? speed.substring(0, speed.length() - 2) : speed);
    }
}
