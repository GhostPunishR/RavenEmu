package com.ravenemu.app.ui.player;

import com.ravenemu.app.ui.common.RavenIcon;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.HapticFeedbackConstants;
import android.view.View;

/** The game menu's button among GameControlsView's: three lines on a slim
 * pill, top centre. It stays in place while the buttons move and never
 * sends a console bit. */
final class GameMenuButton extends View {
    private final GameControlsView controls;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final RavenIcon glyph;
    private LinearGradient normal, contrast, pressed;

    GameMenuButton(GameControlsView controls, Runnable onMenu) {
        super(controls.getContext());
        this.controls = controls;
        setContentDescription("Menu du jeu");
        setFocusable(true);
        line.setStyle(Paint.Style.STROKE);
        glyph = new RavenIcon(RavenIcon.Glyph.MENU, controls.accent, controls.dp(20));
        setOnClickListener(view -> {
            if (controls.editing || onMenu == null) return;
            if (controls.settings.haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            onMenu.run();
        });
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        normal = new LinearGradient(0, 0, 0, Math.max(1, h), controls.faceTop, controls.faceBottom,
                Shader.TileMode.CLAMP);
        contrast = new LinearGradient(0, 0, 0, Math.max(1, h), controls.contrastTop, controls.contrastBottom,
                Shader.TileMode.CLAMP);
        pressed = new LinearGradient(0, 0, 0, Math.max(1, h), controls.pressedTop, controls.pressedBottom,
                Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas canvas) {
        boolean down = isPressed(), contrasted = controls.settings.highContrast();
        fill.setShader(down ? pressed : contrasted ? contrast : normal);
        line.setColor(down ? controls.pressedTop : contrasted ? Color.WHITE : controls.edge);
        line.setStrokeWidth(controls.dp(down ? 2f : 1.5f));
        float edge = line.getStrokeWidth() / 2f + controls.dp(.5f), width = getWidth(), height = getHeight();
        float face = Math.min(height - 2 * edge, height * .72f);
        float inset = Math.min(controls.dp(4), Math.max(0f, (width - face) / 2f - edge));
        bounds.set(edge + inset, (height - face) / 2f, width - edge - inset, (height + face) / 2f);
        float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        canvas.drawRoundRect(bounds, radius, radius, fill);
        canvas.drawRoundRect(bounds, radius, radius, line);
        int size = Math.round(Math.min(Math.min(controls.dp(20), face * .75f), bounds.width() * .8f));
        glyph.setTint(down ? controls.ink : controls.accent);
        glyph.setBounds(Math.round(bounds.centerX() - size / 2f), Math.round(bounds.centerY() - size / 2f),
                Math.round(bounds.centerX() + size / 2f), Math.round(bounds.centerY() + size / 2f));
        glyph.draw(canvas);
    }
}
