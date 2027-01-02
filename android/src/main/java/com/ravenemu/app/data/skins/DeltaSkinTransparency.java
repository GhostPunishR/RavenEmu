package com.ravenemu.app.data.skins;

/** A page's transparency, recovered from two opaque renderings, and a
 * button's on a page painted white.
 *
 * On a transparent bitmap, the platform's PDF renderer gets blend modes wrong
 * (a shadow multiplied with nothing becomes a white square) and leaves the
 * colours of half-covered edges too bright. On an opaque background it does
 * neither: what the background shows through, seen once on white and once on
 * black, is exactly the page's transparency. */
public final class DeltaSkinTransparency {
    private DeltaSkinTransparency() {}

    /** Replaces the first pixels of onBlack, both opaque ARGB, with the page's
     * own colour and alpha, not premultiplied. */
    static void recover(int[] onWhite, int[] onBlack, int count) {
        for (int i = 0; i < count; i++) onBlack[i] = recover(onWhite[i], onBlack[i]);
    }

    /** From this up, every component: the page's white rather than a button.
     * A compressed page is not quite white next to what it draws. */
    private static final int WHITE = 216;

    /** Around a button drawn on white, in its opaque ARGB image: the white goes,
     * from the first rows' top and sides inward, and the edge it meets keeps
     * its own part only. A button without white around it stays as it is. */
    public static void clearWhiteAround(int[] pixels, int width, int rows) {
        boolean[] seen = new boolean[width * rows];
        int[] next = new int[width * rows];
        int count = 0;
        for (int i = 0; i < seen.length; i++) {
            int x = i % width;
            if ((i < width || x == 0 || x == width - 1) && lightest(pixels[i]) >= WHITE) {
                seen[i] = true;
                next[count++] = i;
            }
        }
        while (count > 0) {
            int i = next[--count], light = lightest(pixels[i]), x = i % width;
            pixels[i] = withoutWhite(pixels[i], light);
            if (light < WHITE) continue; // the button's edge
            int[] around = {x > 0 ? i - 1 : -1, x < width - 1 ? i + 1 : -1, i - width, i + width};
            for (int neighbour : around) {
                if (neighbour < 0 || neighbour >= seen.length || seen[neighbour]) continue;
                seen[neighbour] = true;
                next[count++] = neighbour;
            }
        }
    }

    /** How much white a pixel may hold: its least component; 0 if not opaque. */
    private static int lightest(int pixel) {
        if (pixel >>> 24 != 0xFF) return 0;
        return Math.min(pixel >> 16 & 0xFF, Math.min(pixel >> 8 & 0xFF, pixel & 0xFF));
    }

    private static int withoutWhite(int pixel, int white) {
        int alpha = 0xFF - white;
        if (alpha == 0) return 0;
        return alpha << 24 | component((pixel >> 16 & 0xFF) - white, alpha) << 16
                | component((pixel >> 8 & 0xFF) - white, alpha) << 8 | component((pixel & 0xFF) - white, alpha);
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
