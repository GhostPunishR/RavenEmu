package com.ravenemu.app.ui.player;

import static com.ravenemu.app.ui.player.GameControlsView.BOTTOM_STRIP;
import static com.ravenemu.app.ui.player.GameControlsView.MENU_WIDTH;

/** Where GameControlsView puts the Nintendo 64's controls, in dp. The stick
 * and A/B are level with each other where the thumbs rest: the upper row in
 * portrait, the lower one in landscape. The D-pad and the C buttons take the
 * other row, Z and L then R the top one, B above and to the left of A as on
 * the console. */
final class N64ControlsLayout {
    /** The D-pad and the C buttons at 100 %, in portrait and in landscape. */
    private static final float SMALL = 104f, SMALL_LANDSCAPE = 96f;
    /** The A/B pair, in buttons. */
    private static final float PAIR_WIDTH = 1.9f, PAIR_HEIGHT = 1.75f;
    private static final float MARGIN = 16f, ROW = 40f, SHOULDER = 96f, LANDSCAPE_TOP = 48f, BETWEEN = 12f;
    private final GameControlsView controls;

    N64ControlsLayout(GameControlsView controls) { this.controls = controls; }

    float desiredHeight(float width, boolean landscape) {
        if (landscape) return LANDSCAPE_TOP + small(SMALL_LANDSCAPE) + BETWEEN + controls.landscapePad() + 8f + BOTTOM_STRIP;
        return ROW + rows() + controls.cluster(width) + rows() + small(SMALL) + BETWEEN;
    }

    /** Two rows of controls more than the Game Boy: half its spacing. */
    private float rows() { return controls.settings.gap / 2f; }

    private float small(float size) { return Math.round(size * controls.settings.scale / 100f); }

    void portrait(float width, float height, boolean layout) {
        float desired = desiredHeight(width, false), scale = Math.min(1f, height / desired);
        float top = Math.max(0f, height - desired), row = ROW * scale, rows = rows() * scale;
        float full = controls.cluster(width), right = Math.min(full, Math.max(60f, width - 48f - full));
        float ring = full * scale, small = Math.min(full, small(SMALL)) * scale;
        float rightEdge = width - MARGIN - right;

        float side = (width - MENU_WIDTH) / 2f - 8f - MARGIN;
        topRow(side, top, row, layout);
        controls.place(controls.rightShoulder, width - MARGIN - Math.min(SHOULDER, side), top,
                Math.min(SHOULDER, side), row, layout);
        controls.place(controls.menuButton, (width - MENU_WIDTH) / 2f, top, MENU_WIDTH, row, layout);

        float first = top + row + rows, second = first + ring + rows;
        controls.place(controls.stick, MARGIN, first, ring, ring, layout);
        placePair(rightEdge, first, right, ring, layout);
        float pad = MARGIN + (ring - small) / 2f, buttons = Math.min(small, right);
        float buttonsLeft = rightEdge + (right - buttons) / 2f;
        controls.place(controls.dpad, pad, second, small, small, layout);
        controls.place(controls.cButtons, buttonsLeft, second + (small - buttons) / 2f, buttons, buttons, layout);
        // Between the two, at the foot of the row, where neither has a button.
        float start = Math.max(52f, Math.min(84f, buttonsLeft - pad - small - 8f));
        controls.place(controls.start, (pad + small + buttonsLeft - start) / 2f, second + small - row, start, row, layout);
    }

    void landscape(float width, float height, boolean layout) {
        float side = controls.sideWidth(), bottom = height - BOTTOM_STRIP;
        float room = Math.max(0f, bottom - 8f - LANDSCAPE_TOP);
        float ring = controls.landscapePad(), small = small(SMALL_LANDSCAPE);
        float scale = Math.min(1f, room / (small + BETWEEN + ring));
        ring *= scale;
        small *= scale;
        // A little below the middle of the column, where thumbs rest.
        float between = BETWEEN * scale, first = LANDSCAPE_TOP + (room - small - between - ring) * .6f;
        float second = first + small + between;

        topRow(side - MARGIN - 8f, 4f, ROW, layout);
        controls.place(controls.rightShoulder, width - MARGIN - SHOULDER, 4f, SHOULDER, ROW, layout);
        controls.place(controls.dpad, (side - small) / 2f, first, small, small, layout);
        controls.place(controls.stick, (side - ring) / 2f, second, ring, ring, layout);
        controls.place(controls.cButtons, width - side + (side - small) / 2f, first, small, small, layout);
        placePair(width - side, second, side, ring, layout);
        controls.place(controls.start, width / 2f - 42f, bottom + 2f, 84f, ROW, layout);
        controls.place(controls.menuButton, width - MARGIN - MENU_WIDTH, bottom + 2f, MENU_WIDTH, ROW, layout);
    }

    /** Z, which the games ask for most, in the corner, and L beside it. */
    private void topRow(float side, float top, float height, boolean layout) {
        float z = Math.min(SHOULDER, (side - 6f) * .56f), l = Math.min(72f, (side - 6f) * .44f);
        controls.place(controls.zButton, MARGIN, top, z, height, layout);
        controls.place(controls.leftShoulder, MARGIN + z + 6f, top, l, height, layout);
    }

    private void placePair(float left, float top, float width, float height, boolean layout) {
        float button = Math.min(controls.diameter(), Math.min(width / PAIR_WIDTH, height / PAIR_HEIGHT));
        float x = left + (width - button * PAIR_WIDTH) / 2f, y = top + (height - button * PAIR_HEIGHT) / 2f;
        controls.place(controls.b, x, y, button, button, layout);
        controls.place(controls.a, x + button * (PAIR_WIDTH - 1f), y + button * (PAIR_HEIGHT - 1f), button, button, layout);
    }
}
