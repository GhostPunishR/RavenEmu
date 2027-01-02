package com.ravenemu.app.ui.player;

import com.ravenemu.app.data.skins.DeltaSkinTransparency;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.util.ArrayList;
import java.util.List;

/** A button of a skin's page that goes over the game's picture, cut out of
 * the page without the white some pages are painted under the screens. */
final class DeltaSkinButton {
    private final Bitmap image;
    private final int left, top;

    private DeltaSkinButton(Bitmap image, int left, int top) {
        this.image = image;
        this.left = left;
        this.top = top;
    }

    /** The layout's buttons over the picture, from its page drawn at the
     * panel's size. Off the UI thread. */
    static List<DeltaSkinButton> cut(Bitmap page, DeltaSkinLayout layout) {
        List<DeltaSkinButton> buttons = new ArrayList<>();
        for (DeltaSkinLayout.Box box : layout.overPicture) {
            int left = Math.max(0, (int) Math.round(box.left - layout.panel.left));
            int top = Math.max(0, (int) Math.round(box.top - layout.panel.top));
            int width = Math.min(page.getWidth(), (int) Math.round(box.right - layout.panel.left)) - left;
            int height = Math.min(page.getHeight(), (int) Math.round(box.bottom - layout.panel.top)) - top;
            if (width <= 0 || height <= 0) continue;
            int[] pixels = new int[width * height];
            page.getPixels(pixels, 0, width, left, top, width, height);
            // Below the picture, the page is drawn as it is.
            int over = (int) Math.floor(layout.gameArea.bottom - layout.panel.top) - top;
            DeltaSkinTransparency.clearWhiteAround(pixels, width, Math.max(0, Math.min(height, over)));
            buttons.add(new DeltaSkinButton(Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888), left, top));
        }
        return buttons;
    }

    void draw(Canvas canvas, float panelLeft, float panelTop) {
        canvas.drawBitmap(image, panelLeft + left, panelTop + top, null);
    }
}
