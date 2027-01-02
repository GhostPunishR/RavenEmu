package com.ravenemu.app.platform;


import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.graphics.Insets;

/**
 * Protects RavenEmu's Java layouts from Android's status/navigation bars,
 * display cutouts and the keyboard. Android 15 enforces edge-to-edge for
 * targetSdk 35, so hard-coded top/bottom margins are not sufficient.
 *
 * The padding is always recomputed from the original values: dispatching
 * insets repeatedly must not shift the toolbar or footer twice.
 *
 * A game's skin made for the whole screen takes it instead: setFullScreen.
 */
public final class SystemBarInsets {
    /** Android 8-10: measured edge-to-edge, as Android 15 does. */
    private static final int LAYOUT_FLAGS = View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    private final Window window;
    private final View root;
    private boolean fullScreen;

    private SystemBarInsets(Window window, View root) {
        this.window = window;
        this.root = root;
    }

    static int[] contentPadding(int[] base, int[] bars, int[] ime) {
        if (base == null || bars == null || ime == null ||
                base.length != 4 || bars.length != 4 || ime.length != 4)
            throw new IllegalArgumentException("Expected left/top/right/bottom insets");
        return new int[]{
                base[0] + Math.max(0, bars[0]),
                base[1] + Math.max(0, bars[1]),
                base[2] + Math.max(0, bars[2]),
                base[3] + Math.max(Math.max(0, bars[3]), Math.max(0, ime[3]))
        };
    }

    /** Must be called before setContentView, once per Activity root. */
    public static SystemBarInsets install(Activity activity, View root) {
        Window window = activity.getWindow();
        // install runs before setContentView: create the decor before asking
        // PhoneWindow for its insets controller (API 30+).
        View decor = window.getDecorView();
        window.setStatusBarColor(0xff000000);
        window.setNavigationBarColor(0xff000000);
        if (Build.VERSION.SDK_INT >= 29) {
            window.setNavigationBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS |
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            decor.setSystemUiVisibility(LAYOUT_FLAGS);
        }

        final int[] original = {
                root.getPaddingLeft(), root.getPaddingTop(),
                root.getPaddingRight(), root.getPaddingBottom()
        };
        final SystemBarInsets installed = new SystemBarInsets(window, root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (installed.fullScreen) {
                // Whatever shows for a moment, a swipe's bars or a menu's,
                // goes over the game without moving it.
                view.setPadding(original[0], original[1], original[2], original[3]);
                return insets;
            }
            final int[] bars;
            final int[] ime;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets system = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets keyboard = insets.getInsets(WindowInsets.Type.ime());
                bars = new int[]{system.left, system.top, system.right, system.bottom};
                ime = new int[]{keyboard.left, keyboard.top, keyboard.right, keyboard.bottom};
            } else {
                bars = new int[]{
                        insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom()
                };
                ime = new int[]{0, 0, 0, 0};
            }
            int[] p = contentPadding(original, bars, ime);
            view.setPadding(p[0], p[1], p[2], p[3]);
            return insets; // Preserve Insets for children and Android system views.
        });
        root.requestApplyInsets();
        return installed;
    }

    /** The whole screen, the cutout's side included: the system bars hide, and
     * come back over the game for a moment at a swipe from the edge. Off, the
     * root keeps clear of them again. */
    public void setFullScreen(boolean on) {
        if (on == fullScreen) return;
        fullScreen = on;
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode = !on
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                    : Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }
        applyVisibility();
        root.requestApplyInsets();
    }

    /** The window is in front again: a dialog over it had shown the bars. */
    public void focused() {
        if (fullScreen) applyVisibility();
    }

    private void applyVisibility() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller == null) return;
            if (fullScreen) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            } else controller.show(WindowInsets.Type.systemBars());
        } else {
            window.getDecorView().setSystemUiVisibility(!fullScreen ? LAYOUT_FLAGS : LAYOUT_FLAGS |
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }
}
