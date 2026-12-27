package com.ravenemu.app.ui.player;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.ravenemu.app.data.skins.DeltaSkin.Console;
import com.ravenemu.app.data.skins.DeltaSkin.Item;
import com.ravenemu.app.data.skins.DeltaSkin.Representation;
import com.ravenemu.app.ui.player.DeltaSkinLayout.Box;

/** A Nintendo 64 skin's analog stick, in its panel's place. One finger holds
 * it from where it lands until it lifts, even off the skin; the tilt is the
 * finger's distance from the middle, full at the edge of the skin's frame.
 * The skin's own image follows it. UI thread. */
final class DeltaSkinStick {
    interface Listener {
        /** -1 to 1 from left to right and from top to bottom. */
        void tilted(float x, float y);
    }

    /** Without an image, the mark over a held stick, a fraction of its frame. */
    private static final float MARK = .4f;

    private final Listener listener;
    private final Box frame, reach;
    /** The moving image's size in pixels; 0 without one. */
    final int imageWidth, imageHeight;
    private final RectF place = new RectF();
    /** Smooth between two pixels while it moves. */
    private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
    private int pointer = -1;
    private float tiltX, tiltY;

    private DeltaSkinStick(Item item, Representation representation, Box panel, Listener listener) {
        this.listener = listener;
        frame = DeltaSkinLayout.map(item.frame, panel, representation.mapping);
        reach = DeltaSkinInput.reach(item, representation, panel);
        boolean drawn = item.thumbstick != null;
        imageWidth = drawn ? pixels(item.thumbstick.size.width * panel.width() / representation.mapping.width) : 0;
        imageHeight = drawn ? pixels(item.thumbstick.size.height * panel.height() / representation.mapping.height) : 0;
    }

    /** Null for another console, or a skin without a stick. */
    static DeltaSkinStick of(Console console, Representation representation, Box panel, Listener listener) {
        Item item = console == Console.N64 ? representation.stick() : null;
        return item == null ? null : new DeltaSkinStick(item, representation, panel, listener);
    }

    private static int pixels(double length) { return Math.max(1, (int) Math.round(length)); }

    /** The finger that lands on the stick takes it, unless another one holds
     * it; around its frame, a button drawn there comes first. */
    boolean take(int finger, float x, float y, DeltaSkinInput buttons) {
        if (pointer != -1) return false;
        if (!frame.contains(x, y) && (reach == null || !reach.contains(x, y) || buttons.draws(x, y))) return false;
        pointer = finger;
        move(x, y);
        return true;
    }

    boolean heldBy(int finger) { return finger == pointer; }

    void move(float x, float y) {
        float travel = travel();
        tilt((x - (float) (frame.left + frame.right) / 2f) / travel, (y - (float) (frame.top + frame.bottom) / 2f) / travel);
    }

    void release() {
        pointer = -1;
        tilt(0f, 0f);
    }

    private float travel() { return Math.max(1f, (float) Math.min(frame.width(), frame.height()) / 2f); }

    private void tilt(float x, float y) {
        float gain = GamepadMapper.stickGain(x, y);
        if (tiltX == x * gain && tiltY == y * gain) return;
        tiltX = x * gain;
        tiltY = y * gain;
        listener.tilted(tiltX, tiltY);
    }

    /** The image under the finger, up to the frame's edge; without one, a mark while it is held. */
    void draw(Canvas canvas, Bitmap image, Paint fill, Paint line) {
        float x = (float) (frame.left + frame.right) / 2f + tiltX * travel();
        float y = (float) (frame.top + frame.bottom) / 2f + tiltY * travel();
        if (image != null) {
            place.set(x - imageWidth / 2f, y - imageHeight / 2f, x + imageWidth / 2f, y + imageHeight / 2f);
            canvas.drawBitmap(image, null, place, smooth);
        } else if (pointer != -1) {
            canvas.drawCircle(x, y, travel() * MARK, fill);
            canvas.drawCircle(x, y, travel() * MARK, line);
        }
    }
}
