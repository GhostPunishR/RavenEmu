package com.ravenemu.app.ui.player;

import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/** The Nintendo 64's analog stick: its tilt is the finger's distance from the
 * middle, up to the edge of its ring and never beyond it. One finger holds it,
 * even off the ring, and lets it spring back to the centre. */
final class TouchStick extends TouchControl {
    /** The knob, and how far its middle travels, as fractions of the ring's radius. */
    private static final float KNOB = .42f, TRAVEL = 1f - KNOB;
    private static final long ACCESSIBLE_TILT_MILLIS = 250L;
    private final Runnable centre = this::release;
    private int pointer = -1;
    /** -1 to 1 from left to right and from top to bottom. */
    float tiltX, tiltY;

    TouchStick(GameControlsView controls, int index) {
        super(controls, index, "Stick analogique");
        setClickable(false);
    }

    /** No button: only its tilt counts. */
    @Override int at(float x, float y) { return 0; }

    @Override boolean press(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            float x = event.getX(), y = event.getY(), reach = radius();
            if (Math.hypot(x - getWidth() / 2f, y - getHeight() / 2f) > reach) return false;
            removeCallbacks(centre);
            tracking = true;
            pointer = event.getPointerId(0);
            if (controls.settings.haptics) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        } else if (!tracking) return false;
        int held = event.findPointerIndex(pointer);
        boolean lifted = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
                || (action == MotionEvent.ACTION_POINTER_UP && event.getActionIndex() == held);
        if (held < 0 || lifted) {
            release();
            return true;
        }
        float travel = Math.max(1f, radius() * TRAVEL);
        tilt((event.getX(held) - getWidth() / 2f) / travel, (event.getY(held) - getHeight() / 2f) / travel);
        return true;
    }

    private void tilt(float x, float y) {
        float gain = GamepadMapper.stickGain(x, y);
        if (tiltX == x * gain && tiltY == y * gain) return;
        tiltX = x * gain;
        tiltY = y * gain;
        invalidate();
        controls.publishStick(tiltX, tiltY);
    }

    @Override void release() {
        removeCallbacks(centre);
        pointer = -1;
        super.release();
        tilt(0f, 0f);
    }

    private float radius() { return Math.min(getWidth(), getHeight()) / 2f; }

    @Override protected void onDraw(Canvas canvas) {
        paint(false);
        float cx = getWidth() / 2f, cy = getHeight() / 2f, edge = line.getStrokeWidth() / 2f + dp(.5f);
        float ring = radius() - edge;
        canvas.drawCircle(cx, cy, ring, fill);
        canvas.drawCircle(cx, cy, ring, line);
        // The eight ways of the console's own stick, marked around the ring.
        line.setColor(controls.settings.highContrast() ? 0x99ffffff : controls.detail);
        for (int way = 0; way < 8; way++) {
            double angle = Math.PI / 4 * way;
            float sx = (float) Math.cos(angle), sy = (float) Math.sin(angle);
            canvas.drawLine(cx + sx * ring * .86f, cy + sy * ring * .86f, cx + sx * ring * .94f, cy + sy * ring * .94f, line);
        }
        boolean held = tracking || tiltX != 0f || tiltY != 0f;
        float x = cx + tiltX * ring * TRAVEL, y = cy + tiltY * ring * TRAVEL;
        fill.setShader(held ? pressed : contrast);
        line.setColor(held ? controls.pressedTop : controls.settings.highContrast() ? Color.WHITE : controls.edge);
        canvas.drawCircle(x, y, ring * KNOB, fill);
        canvas.drawCircle(x, y, ring * KNOB, line);
        paintEditing(canvas);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!controls.editing) addDirections(info);
    }

    /** A full tilt that lasts a moment, never over a finger holding the stick. */
    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (controls.editing) return super.performAccessibilityAction(action, arguments);
        int across = action == ACTION_LEFT ? -1 : action == ACTION_RIGHT ? 1 : 0;
        int down = action == ACTION_UP ? -1 : action == ACTION_DOWN ? 1 : 0;
        if (across == 0 && down == 0) return super.performAccessibilityAction(action, arguments);
        if (!isEnabled() || tracking) return false;
        removeCallbacks(centre);
        tilt(across, down);
        postDelayed(centre, ACCESSIBLE_TILT_MILLIS);
        return true;
    }
}
