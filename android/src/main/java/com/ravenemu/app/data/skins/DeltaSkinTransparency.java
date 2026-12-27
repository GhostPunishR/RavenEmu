package com.ravenemu.app.data.skins;

/** A page's transparency, recovered from two opaque renderings.
 *
 * On a transparent bitmap, the platform's PDF renderer gets blend modes wrong
 * (a shadow multiplied with nothing becomes a white square) and leaves the
 * colours of half-covered edges too bright. On an opaque background it does
 * neither: what the background shows through, seen once on white and once on
 * black, is exactly the page's transparency. */
final class DeltaSkinTransparency {
    private DeltaSkinTransparency() {}

    /** Replaces the first pixels of onBlack, both opaque ARGB, with the page's
     * own colour and alpha, not premultiplied. */
    static void recover(int[] onWhite, int[] onBlack, int count) {
        for (int i = 0; i < count; i++) onBlack[i] = recover(onWhite[i], onBlack[i]);
    }

    private static int recover(int onWhite, int onBlack) {
        if (onWhite == onBlack) return onBlack | 0xFF000000; // nothing shows through
        int red = onBlack >> 16 & 0xFF, green = onBlack >> 8 & 0xFF, blue = onBlack & 0xFF;
        // A coloured multiply lets each component through differently: the least
        // transparent one keeps every colour within reach.
        int through = Math.min((onWhite >> 16 & 0xFF) - red, Math.min((onWhite >> 8 & 0xFF) - green, (onWhite & 0xFF) - blue));
        int alpha = 0xFF - Math.max(0, through);
        if (alpha == 0) return 0;
        return alpha << 24 | component(red, alpha) << 16 | component(green, alpha) << 8 | component(blue, alpha);
    }

    /** On black, a component is what remains of it after its alpha. */
    private static int component(int onBlack, int alpha) {
        return Math.min(0xFF, (onBlack * 0xFF + alpha / 2) / alpha);
    }
}
