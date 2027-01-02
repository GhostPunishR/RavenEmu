package com.ravenemu.app.ui.player;

import com.ravenemu.app.data.skins.DeltaSkinCutout;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import java.util.ArrayList;
import java.util.List;

/** A button of a skin's page that goes over the game's picture, cut out of
 * the page without the colour some pages are painted under the screens. */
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
            buttons.add(new DeltaSkinButton(cut(page, left, top, width, height,
                    (int) Math.floor(layout.gameArea.bottom - layout.panel.top) - top, layout.scale), left, top));
        }
        return buttons;
    }

    /** The button's first `over` rows go over the picture, without the page
     * around it; below the picture, the page is drawn as it is. */
    private static Bitmap cut(Bitmap page, int left, int top, int width, int height, int over, double scale) {
        // How far a button's edge, drawn from a smaller image, may blend into
        // the page: a skin's point and a half, and at least two pixels.
        int edge = Math.max(2, (int) Math.ceil(1.5 * scale));
        int pastLeft = Math.min(edge, left), pastTop = Math.min(edge, top);
        int pastRight = Math.min(edge, page.getWidth() - left - width);
        int wide = pastLeft + width + pastRight, high = pastTop + height;
        int[] pixels = new int[wide * high];
        page.getPixels(pixels, 0, wide, left - pastLeft, top - pastTop, wide, high);
        DeltaSkinCutout.clearPage(pixels, wide, pastTop + Math.max(0, Math.min(height, over)), edge,
                pastLeft > 0, pastRight > 0);
        return Bitmap.createBitmap(pixels, pastTop * wide + pastLeft, wide, width, height, Bitmap.Config.ARGB_8888);
    }

    void draw(Canvas canvas, float panelLeft, float panelTop) {
        canvas.drawBitmap(image, panelLeft + left, panelTop + top, null);
    }
}
