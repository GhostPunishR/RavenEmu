package com.ravenemu.app.ui.player;

import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import com.ravenemu.app.settings.ConsoleSettings;

/** The Nintendo DS's touch screen, wherever the game's picture shows it
 * (DsScreens), touched by a finger as by the stylus. One point at a time, as the console
 * reads one. The lowest of GameControlsView's children and as large as it:
 * a button drawn over the screen wins, and a finger kept on the D-pad leaves
 * the other free to touch. Where the picture is follows RavenEmu's GLES2
 * renderer (AchievementOverlay.fit); the core gets the point as fractions of
 * the whole picture. No emulation or JNI here: the listener sends it. */
final class TouchScreenView extends View {
    interface Listener { void onTouch(boolean down, float x, float y); }

    private final GameControlsView controls;
    private Listener listener;
    /** The view the renderer draws in; null before a DS game. */
    private View picture;
    private DsScreens screens = DsScreens.of(ConsoleSettings.NDS_TOP_BOTTOM);
    private boolean integerScale;
    /** The finger on the screen, or -1; the picture where it went down. */
    private int pointer = -1;
    private final Rect drawn = new Rect();

    TouchScreenView(GameControlsView controls) {
        super(controls.getContext());
        this.controls = controls;
        setContentDescription("Écran tactile");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(GONE);
    }

    void setListener(Listener listener) { this.listener = listener; }

    /** `view` is where the renderer draws; `shown` where the two screens are
     * in it; `integer` Settings → Vidéo → Pixels entiers. */
    void setPicture(View view, DsScreens shown, boolean integer) {
        release();
        picture = view;
        screens = shown;
        integerScale = integer;
    }

    void setIntegerScale(boolean integer) { integerScale = integer; }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled() || controls.editing) {
            release();
            return false;
        }
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                // A new gesture: nothing of an earlier one is still held.
                if (action == MotionEvent.ACTION_DOWN) release();
                if (pointer == -1 && locate() && onScreen(event.getX(index), event.getY(index))) {
                    pointer = event.getPointerId(index);
                    send(event.getX(index), event.getY(index));
                    return true;
                }
                // A first finger elsewhere is not this view's; later ones are ignored.
                return action != MotionEvent.ACTION_DOWN;
            case MotionEvent.ACTION_MOVE:
                int moved = pointer == -1 ? -1 : event.findPointerIndex(pointer);
                if (moved >= 0) send(event.getX(moved), event.getY(moved));
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(index) == pointer) release();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                return true;
            default:
                return true;
        }
    }

    /** The stylus lifted: on a menu, a pause or the finger's end. */
    void release() {
        if (pointer == -1) return;
        pointer = -1;
        if (listener != null) listener.onTouch(false, 0f, 0f);
    }

    /** Within the lower screen of the picture as located. */
    private boolean onScreen(float x, float y) {
        return screens.touch.contains((x - drawn.left) / drawn.width(), (y - drawn.top) / drawn.height());
    }

    /** A drag past the screen's edge stays on its edge, on the lower screen. */
    private void send(float x, float y) {
        float fx = (x - drawn.left) / drawn.width(), fy = (y - drawn.top) / drawn.height();
        fx = Math.max(screens.touch.left, Math.min(screens.touch.right, fx));
        fy = Math.max(screens.touch.top, Math.min(screens.touch.bottom, fy));
        if (listener != null) listener.onTouch(true, fx, fy);
    }

    /** The picture in this view's coordinates; false when not known. */
    private boolean locate() {
        View view = picture;
        if (view == null || view.getWidth() == 0 || view.getHeight() == 0) return false;
        // The picture's origin through its ancestors, up to the controls' parent.
        int x = 0, y = 0;
        View step = view;
        ViewParent shared = controls.getParent();
        while (step != null && step != shared) {
            x += step.getLeft();
            y += step.getTop();
            ViewParent parent = step.getParent();
            step = parent instanceof View ? (View) parent : null;
        }
        if (step == null) return false;
        Rect fit = AchievementOverlay.fit(view.getWidth(), view.getHeight(), screens.width, screens.height, integerScale);
        fit.offset(x - controls.getLeft() - getLeft(), y - controls.getTop() - getTop());
        drawn.set(fit);
        return true;
    }
}
