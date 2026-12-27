package com.ravenemu.app.ui.player;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** One movable control of GameControlsView: it owns its pointers and tells
 * the controls its buttons, and while editing a drag moves it instead. */
abstract class TouchControl extends View {
    // Custom accessibility actions, separate from the platform's actions.
    static final int MOVE_LEFT = 0x02000011, MOVE_RIGHT = 0x02000012;
    static final int MOVE_UP = 0x02000013, MOVE_DOWN = 0x02000014;
    static final int ACTION_UP = 0x02000001, ACTION_DOWN = 0x02000002;
    static final int ACTION_LEFT = 0x02000003, ACTION_RIGHT = 0x02000004;
    static final float STEP = 8f;
    final GameControlsView controls;
    final int index;
    int mask;
    boolean tracking, dragging;
    /** The player's offset from the default place, in dp. */
    float dx, dy;
    private float dragX, dragY, startDx, startDy;
    final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    LinearGradient normal, contrast, pressed;
    TouchControl(GameControlsView controls, int index, String description) {
        super(controls.getContext());
        this.controls = controls;
        this.index = index;
        line.setStyle(Paint.Style.STROKE);
        frame.setStyle(Paint.Style.STROKE);
        frame.setColor(controls.accent);
        frame.setStrokeWidth(dp(1.5f));
        frame.setPathEffect(new DashPathEffect(new float[]{dp(6), dp(4)}, 0));
        setContentDescription(description);
        setFocusable(true);
        setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    abstract int at(float x, float y);
    boolean acceptsDown(float x, float y) { return at(x, y) != 0; }

    int dp(float size) { return controls.dp(size); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (controls.editing) return drag(event);
        return isEnabled() && press(event);
    }

    /** The fingers on the control, outside editing. */
    boolean press(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            if (!acceptsDown(event.getX(), event.getY())) return false;
            tracking = true;
        } else if (!tracking) return false;
        int next = 0;
        if (action != MotionEvent.ACTION_CANCEL && action != MotionEvent.ACTION_OUTSIDE) {
            for (int i = 0; i < event.getPointerCount(); i++) {
                if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) &&
                        i == event.getActionIndex()) continue;
                next |= at(event.getX(i), event.getY(i));
            }
        }
        boolean clicked = action == MotionEvent.ACTION_UP && mask != 0 && at(event.getX(), event.getY()) != 0;
        // As in the beta: a short vibration when a press starts.
        if (mask == 0 && next != 0 && controls.settings.haptics)
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (mask != next) {
            mask = next;
            invalidate();
            controls.publish();
        }
        if (action == MotionEvent.ACTION_DOWN && getParent() != null)
            getParent().requestDisallowInterceptTouchEvent(true);
        // Touch already produced its press/release. Only announce its click;
        // performClick() is reserved for keyboard/accessibility activation.
        if (clicked) super.performClick();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL ||
                action == MotionEvent.ACTION_OUTSIDE) tracking = false;
        return true;
    }

    /** Nothing held any more, whatever the fingers do until a new press. */
    void release() {
        mask = 0;
        tracking = false;
        invalidate();
    }

    /** The finger moves the control. Its position is read in the parent,
     * which stays put while the control follows the finger. */
    private boolean drag(MotionEvent event) {
        float density = getResources().getDisplayMetrics().density;
        float x = getLeft() + event.getX(), y = getTop() + event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                dragX = x;
                dragY = y;
                startDx = dx;
                startDy = dy;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging) return false;
                moveTo(startDx + (x - dragX) / density, startDy + (y - dragY) / density);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                invalidate();
                return true;
            default:
                return dragging;
        }
    }

    void moveTo(float x, float y) {
        dx = x;
        dy = y;
        controls.requestLayout();
    }

    void paintEditing(Canvas canvas) {
        if (!controls.editing) return;
        frame.setAlpha(dragging ? 255 : 170);
        float inset = frame.getStrokeWidth();
        canvas.drawRect(inset, inset, getWidth() - inset, getHeight() - inset, frame);
    }

    boolean moveBy(int action) {
        switch (action) {
            case MOVE_LEFT: moveTo(dx - STEP, dy); return true;
            case MOVE_RIGHT: moveTo(dx + STEP, dy); return true;
            case MOVE_UP: moveTo(dx, dy - STEP); return true;
            case MOVE_DOWN: moveTo(dx, dy + STEP); return true;
            default: return false;
        }
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (controls.editing && moveBy(action)) return true;
        return super.performAccessibilityAction(action, arguments);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        normal = new LinearGradient(0, 0, 0, Math.max(1, h), controls.faceTop, controls.faceBottom,
                Shader.TileMode.CLAMP);
        contrast = new LinearGradient(0, 0, 0, Math.max(1, h), controls.contrastTop, controls.contrastBottom,
                Shader.TileMode.CLAMP);
        pressed = new LinearGradient(0, 0, 0, Math.max(1, h), controls.pressedTop, controls.pressedBottom,
                Shader.TileMode.CLAMP);
    }

    /** The face and its outline; high contrast lightens the face and
     * outlines it in white, as the beta's style does. */
    void paint(boolean down) {
        boolean contrasted = controls.settings.highContrast();
        fill.setShader(down ? pressed : contrasted ? contrast : normal);
        line.setColor(down ? controls.pressedTop : contrasted ? Color.WHITE : controls.edge);
        line.setStrokeWidth(dp(down ? 2f : 1.5f));
    }

    /** Labels and arrows: the accent, dark on a pressed face. */
    int ink(boolean down) { return down ? controls.ink : controls.accent; }

    /** The actions of a control with four directions, handled by the control. */
    static void addDirections(AccessibilityNodeInfo info) {
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_UP, "Haut"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_DOWN, "Bas"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_LEFT, "Gauche"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_RIGHT, "Droite"));
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
        if (!controls.editing) return;
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(MOVE_LEFT, "Déplacer à gauche"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(MOVE_RIGHT, "Déplacer à droite"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(MOVE_UP, "Déplacer vers le haut"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(MOVE_DOWN, "Déplacer vers le bas"));
    }
}
