package com.ravenemu.app.ui.player;

import com.ravenemu.app.bridge.NativeBridge;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.CornerPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;

/** GameControlsView's D-pad: one cross whose arms light as they are pressed;
 * a press may start in the neutral hub and slide, diagonals included. */
final class TouchDpad extends TouchControl {
    // Custom accessibility actions, separate from the platform's actions.
    private static final int ACTION_UP = 0x02000001, ACTION_DOWN = 0x02000002;
    private static final int ACTION_LEFT = 0x02000003, ACTION_RIGHT = 0x02000004;
    private final int[] directions = {NativeBridge.UP, NativeBridge.DOWN, NativeBridge.LEFT, NativeBridge.RIGHT};
    final Path cross = new Path();
    final Path[] arrows = {new Path(), new Path(), new Path(), new Path()};
    final RectF[] lit = {new RectF(), new RectF(), new RectF(), new RectF()};
    final Paint detail = new Paint(Paint.ANTI_ALIAS_FLAG);
    float cx, cy, hub;

    TouchDpad(GameControlsView controls) {
        super(controls, 0, "Croix directionnelle");
        setClickable(false);
        detail.setPathEffect(new CornerPathEffect(dp(1.5f)));
    }

    @Override boolean acceptsDown(float x, float y) {
        // Starting in the neutral hub must still allow a slide into a direction.
        return x >= 0 && y >= 0 && x < getWidth() && y < getHeight();
    }

    @Override int at(float x, float y) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float reach = Math.min(getWidth(), getHeight()) * .49f;
        float dx = x - cx, dy = y - cy;
        if (reach <= 0 || Math.abs(dx) > reach || Math.abs(dy) > reach) return 0;
        float dead = reach * .18f;
        int result = 0;
        if (dx < -dead) result |= NativeBridge.LEFT;
        if (dx > dead) result |= NativeBridge.RIGHT;
        if (dy < -dead) result |= NativeBridge.UP;
        if (dy > dead) result |= NativeBridge.DOWN;
        return result;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // One cross, one outline; an arrow in the middle of each arm.
        float size = Math.min(w, h), arm = size / 3f, edge = dp(1.25f);
        cx = w / 2f;
        cy = h / 2f;
        float corner = arm * .22f, reach = size / 2f - edge;
        cross.reset();
        Path across = new Path();
        cross.addRoundRect(cx - arm / 2f, cy - reach, cx + arm / 2f, cy + reach, corner, corner, Path.Direction.CW);
        across.addRoundRect(cx - reach, cy - arm / 2f, cx + reach, cy + arm / 2f, corner, corner, Path.Direction.CW);
        cross.op(across, Path.Op.UNION);
        float half = arm * .2f, depth = arm * .14f;
        for (int i = 0; i < 4; i++) {
            // Up, down, left, right: the tip outward.
            float sx = i == 2 ? -1 : i == 3 ? 1 : 0, sy = i == 0 ? -1 : i == 1 ? 1 : 0;
            float x = cx + sx * arm, y = cy + sy * arm;
            arrows[i].reset();
            arrows[i].moveTo(x + sx * depth, y + sy * depth);
            arrows[i].lineTo(x - sx * depth + sy * half, y - sy * depth + sx * half);
            arrows[i].lineTo(x - sx * depth - sy * half, y - sy * depth - sx * half);
            arrows[i].close();
        }
        hub = arm * .2f;
        lit[0].set(cx - arm / 2f, 0, cx + arm / 2f, cy - arm / 2f);
        lit[1].set(cx - arm / 2f, cy + arm / 2f, cx + arm / 2f, h);
        lit[2].set(0, cy - arm / 2f, cx - arm / 2f, cy + arm / 2f);
        lit[3].set(cx + arm / 2f, cy - arm / 2f, w, cy + arm / 2f);
    }

    @Override protected void onDraw(Canvas canvas) {
        paint(false);
        canvas.drawPath(cross, fill);
        if (mask != 0) {
            // Only the pressed arms take the accent.
            canvas.save();
            canvas.clipPath(cross);
            fill.setShader(pressed);
            for (int i = 0; i < 4; i++) if ((mask & directions[i]) != 0) canvas.drawRect(lit[i], fill);
            canvas.restore();
        }
        line.setColor(mask != 0 ? controls.pressedTop : controls.settings.highContrast() ? Color.WHITE : controls.edge);
        canvas.drawPath(cross, line);
        detail.setStyle(Paint.Style.STROKE);
        detail.setStrokeWidth(dp(1.25f));
        detail.setColor(controls.settings.highContrast() ? 0x99ffffff : controls.detail);
        canvas.drawCircle(cx, cy, hub, detail);
        detail.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 4; i++) {
            detail.setColor(ink((mask & directions[i]) != 0));
            canvas.drawPath(arrows[i], detail);
        }
        paintEditing(canvas);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (controls.editing) return;
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_UP, "Haut"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_DOWN, "Bas"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_LEFT, "Gauche"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_RIGHT, "Droite"));
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (controls.editing) return super.performAccessibilityAction(action, arguments);
        if (!isEnabled()) return false;
        int button;
        switch (action) {
            case ACTION_UP: button = NativeBridge.UP; break;
            case ACTION_DOWN: button = NativeBridge.DOWN; break;
            case ACTION_LEFT: button = NativeBridge.LEFT; break;
            case ACTION_RIGHT: button = NativeBridge.RIGHT; break;
            default: return super.performAccessibilityAction(action, arguments);
        }
        controls.accessiblePress(button);
        return true;
    }
}
