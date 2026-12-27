package com.ravenemu.app.ui.player;

import com.ravenemu.app.bridge.NativeBridge;

import android.graphics.Canvas;
import android.graphics.CornerPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;

/** The Nintendo 64's four C buttons, one control: round buttons in a diamond,
 * each with its arrow. A finger slides from one to the next through both.
 * They reach the core as the RetroPad buttons RavenN64 gives them. */
final class TouchCButtons extends TouchControl {
    /** Up, down, left, right. */
    private static final int[] BUTTONS = {NativeBridge.SELECT, NativeBridge.A, NativeBridge.X, NativeBridge.R2};
    private static final int[] ACROSS = {0, 0, -1, 1}, DOWN = {-1, 1, 0, 0};
    /** Of the control's side: a button's radius, and its middle from the centre. */
    private static final float RADIUS = .195f, DISTANCE = .3f;
    /** A finger is wider than its point: a little beyond the button still presses it. */
    private static final float REACH = RADIUS * 1.2f;
    private final Path[] arrows = {new Path(), new Path(), new Path(), new Path()};
    private final Paint arrow = new Paint(Paint.ANTI_ALIAS_FLAG);

    TouchCButtons(GameControlsView controls, int index) {
        super(controls, index, "Boutons C");
        setClickable(false);
        arrow.setPathEffect(new CornerPathEffect(dp(1.5f)));
    }

    @Override int at(float x, float y) {
        float side = Math.min(getWidth(), getHeight()), reach = side * REACH;
        int result = 0;
        for (int i = 0; i < 4; i++)
            if (Math.hypot(x - middleX(i, side), y - middleY(i, side)) <= reach) result |= BUTTONS[i];
        return result;
    }

    private float middleX(int button, float side) { return getWidth() / 2f + ACROSS[button] * side * DISTANCE; }
    private float middleY(int button, float side) { return getHeight() / 2f + DOWN[button] * side * DISTANCE; }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float side = Math.min(w, h), half = side * RADIUS * .42f, depth = side * RADIUS * .34f;
        for (int i = 0; i < 4; i++) {
            float x = middleX(i, side), y = middleY(i, side), sx = ACROSS[i], sy = DOWN[i];
            arrows[i].reset();
            arrows[i].moveTo(x + sx * depth, y + sy * depth);
            arrows[i].lineTo(x - sx * depth + sy * half, y - sy * depth + sx * half);
            arrows[i].lineTo(x - sx * depth - sy * half, y - sy * depth - sx * half);
            arrows[i].close();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float side = Math.min(getWidth(), getHeight());
        for (int i = 0; i < 4; i++) {
            boolean down = (mask & BUTTONS[i]) != 0;
            paint(down);
            float radius = side * RADIUS - line.getStrokeWidth() / 2f - dp(.5f);
            canvas.drawCircle(middleX(i, side), middleY(i, side), radius, fill);
            canvas.drawCircle(middleX(i, side), middleY(i, side), radius, line);
            arrow.setColor(ink(down));
            canvas.drawPath(arrows[i], arrow);
        }
        paintEditing(canvas);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!controls.editing) addDirections(info);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (controls.editing) return super.performAccessibilityAction(action, arguments);
        int button = action == ACTION_UP ? 0 : action == ACTION_DOWN ? 1 : action == ACTION_LEFT ? 2
                : action == ACTION_RIGHT ? 3 : -1;
        if (button < 0) return super.performAccessibilityAction(action, arguments);
        if (!isEnabled()) return false;
        controls.accessiblePress(BUTTONS[button]);
        return true;
    }
}
