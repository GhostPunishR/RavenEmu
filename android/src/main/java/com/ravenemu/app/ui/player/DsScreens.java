package com.ravenemu.app.ui.player;

import android.graphics.RectF;
import com.ravenemu.app.settings.ConsoleSettings;

/** RavenCore's Nintendo DS picture for a layout of Settings → Console →
 * Nintendo DS: its size, and where its touch screen is. */
final class DsScreens {
    private static final int WIDTH = 256, HEIGHT = 192;

    final int width, height;
    /** The lower screen, in fractions of the picture; empty when it is not shown. */
    final RectF touch;

    private DsScreens(int width, int height, RectF touch) {
        this.width = width;
        this.height = height;
        this.touch = touch;
    }

    /** `layout`: an index in ConsoleSettings.NDS_LAYOUTS. */
    static DsScreens of(int layout) {
        switch (layout) {
            case ConsoleSettings.NDS_LEFT_RIGHT:
                return new DsScreens(2 * WIDTH, HEIGHT, new RectF(.5f, 0f, 1f, 1f));
            case ConsoleSettings.NDS_BOTTOM_TOP:
                // Up to its last line: the middle is already the upper screen's first.
                return new DsScreens(WIDTH, 2 * HEIGHT, new RectF(0f, 0f, 1f, .5f - .5f / (2 * HEIGHT)));
            case ConsoleSettings.NDS_TOP_ONLY:
                return new DsScreens(WIDTH, HEIGHT, new RectF());
            case ConsoleSettings.NDS_BOTTOM_ONLY:
                return new DsScreens(WIDTH, HEIGHT, new RectF(0f, 0f, 1f, 1f));
            default:
                return new DsScreens(WIDTH, 2 * HEIGHT, new RectF(0f, .5f, 1f, 1f));
        }
    }
}
