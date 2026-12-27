package com.ravenemu.app.ui.player;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** One console button of GameControlsView, with its label: round (A, B), a
 * slim pill (Select, Start) or a shoulder (L, R, Z). */
final class TouchButton extends TouchControl {
    /** Round A/B, the slim Select/Start pills, the L/R/Z shoulders. */
    static final int ROUND = 0, PILL = 1, SHOULDER = 2;
    final String label;
    /** What it sends; A and B change with the console (GameControlsView.setConsole). */
    int button;
    final int kind;
    final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF bounds = new RectF();

    TouchButton(GameControlsView controls, int index, String label, int button, int kind) {
        super(controls, index, label);
        this.label = label;
        this.button = button;
        this.kind = kind;
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        text.setTextAlign(Paint.Align.CENTER);
        float scaled = getResources().getDisplayMetrics().scaledDensity;
        text.setTextSize((kind == ROUND ? 22 : kind == PILL ? 11 : 15) * scaled);
        if (kind == PILL) text.setLetterSpacing(.08f);
    }

    @Override int at(float x, float y) {
        if (x < 0 || y < 0 || x >= getWidth() || y >= getHeight()) return 0;
        if (kind == ROUND) {
            float dx = (x - getWidth() / 2f) / (getWidth() / 2f);
            float dy = (y - getHeight() / 2f) / (getHeight() / 2f);
            if (dx * dx + dy * dy > 1f) return 0;
        }
        return button;
    }

    @Override protected void onDraw(Canvas canvas) {
        boolean down = mask != 0;
        paint(down);
        float edge = line.getStrokeWidth() / 2f + dp(.5f);
        float width = getWidth(), height = getHeight();
        if (kind == PILL) {
            // A slim pill; the whole box still answers the finger.
            float face = Math.min(height - 2 * edge, height * .72f);
            bounds.set(edge + dp(3), (height - face) / 2f, width - edge - dp(3), (height + face) / 2f);
        } else bounds.set(edge, edge, width - edge, height - edge);
        float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        canvas.drawRoundRect(bounds, radius, radius, fill);
        canvas.drawRoundRect(bounds, radius, radius, line);
        text.setColor(ink(down));
        canvas.drawText(label, bounds.centerX(), bounds.centerY() - (text.ascent() + text.descent()) / 2f, text);
        paintEditing(canvas);
    }

    @Override public boolean performClick() {
        if (controls.editing || !isEnabled() || getVisibility() != VISIBLE) return false;
        controls.accessiblePress(button);
        super.performClick();
        return true;
    }
}
