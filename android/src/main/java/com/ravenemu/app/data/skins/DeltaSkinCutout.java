package com.ravenemu.app.data.skins;

/** A button cut out of a skin's page, painted in a light colour around it.
 *
 * The page goes from the image's border inward; then the button's soft edge
 * keeps its own part only, so that nothing of the page is left around the
 * button over a dark game. The page's colour is read row by row, on a side
 * where the image goes past the button: a page may change colour next to it. */
public final class DeltaSkinCutout {
    /** From this share of the page's colour up, out of 255, a pixel is the
     * page: a compressed page is not quite even next to what it draws. */
    private static final int PAGE = 216;
    /** From this share up, the image's border is a line of the page rather than a button's colour. */
    private static final int LINE = 64;
    /** A darker page cannot be told from a button's outline. */
    private static final int LIGHT = 128;

    private final int[] pixels;
    private final int width, edge;
    private final boolean pastLeft, pastRight;
    /** Each pixel's page colour, 0 when unknown, and how much of it, out of 255, it may hold. */
    private final int[] page, share;
    /** 1 on the page, one more for each step into a button's edge, 0 elsewhere. */
    private final int[] steps;
    private final int[] reached;
    private int count;

    private DeltaSkinCutout(int[] pixels, int width, int rows, int edge, boolean pastLeft, boolean pastRight) {
        this.pixels = pixels;
        this.width = width;
        this.edge = edge;
        this.pastLeft = pastLeft;
        this.pastRight = pastRight;
        page = new int[width * rows];
        share = new int[width * rows];
        steps = new int[width * rows];
        reached = new int[width * rows];
        for (int i = 0; i < share.length; i++) {
            page[i] = pageAt(i / width, i % width);
            share[i] = share(pixels[i], page[i]);
        }
    }

    /** Clears the page in the first rows of an opaque ARGB image of the button
     * and of the page around it, above and on the sides the image goes past
     * the button. An edge is `edge` pixels wide at most. On a dark page, the
     * image stays as it is. */
    public static void clearPage(int[] pixels, int width, int rows, int edge, boolean pastLeft, boolean pastRight) {
        DeltaSkinCutout cutout = new DeltaSkinCutout(pixels, width, rows, edge, pastLeft, pastRight);
        cutout.reachPage();
        cutout.reachEdges();
        cutout.clear();
    }

    private void reachPage() {
        for (int i = 0; i < steps.length; i++) {
            int x = i % width;
            if (i < width || (x == 0 && pastLeft) || (x == width - 1 && pastRight)) reach(i, 1);
        }
        for (int done = 0; done < count; done++) around(reached[done], 1);
    }

    /** From the page, and from a light border of the image: a skin may end
     * there on a line of its page. */
    private void reachEdges() {
        int onPage = count;
        for (int i = 0; i < steps.length; i++)
            if (share[i] >= LINE && (i < width || i % width == 0 || i % width == width - 1)) reach(i, 2);
        // The nearest pixels first: every edge is entered from its own side.
        for (int done = 0; done < onPage; done++) around(reached[done], 2);
        for (int done = onPage; done < count; done++) {
            int next = steps[reached[done]] + 1;
            if (next <= edge + 1) around(reached[done], next);
        }
    }

    private void around(int pixel, int step) {
        int x = pixel % width;
        // Into an edge, the page only fades.
        int most = step == 1 ? 0xFF : share[pixel];
        if (x > 0 && share[pixel - 1] <= most) reach(pixel - 1, step);
        if (x < width - 1 && share[pixel + 1] <= most) reach(pixel + 1, step);
        if (pixel >= width && share[pixel - width] <= most) reach(pixel - width, step);
        if (pixel + width < steps.length && share[pixel + width] <= most) reach(pixel + width, step);
    }

    private void reach(int pixel, int step) {
        if (steps[pixel] != 0 || (step == 1 && share[pixel] < PAGE)) return;
        steps[pixel] = step;
        reached[count++] = pixel;
    }

    private void clear() {
        for (int done = 0; done < count; done++) {
            int i = reached[done];
            // An edge holds the page for what it has more of than the button next to it.
            int button = steps[i] == 1 ? 0 : lowestShare(i);
            if (button < 0xFF) pixels[i] = without(pixels[i], page[i], (share[i] - button) * 0xFF / (0xFF - button));
        }
    }

    private int lowestShare(int pixel) {
        int row = pixel / width, column = pixel % width, lowest = share[pixel];
        for (int y = Math.max(0, row - edge); y <= Math.min(share.length / width - 1, row + edge); y++)
            for (int x = Math.max(0, column - edge); x <= Math.min(width - 1, column + edge); x++)
                lowest = Math.min(lowest, share[y * width + x]);
        return lowest;
    }

    /** The page's colour in a row, from the nearest side that is light enough. */
    private int pageAt(int row, int x) {
        int left = pastLeft ? pixels[row * width] : 0, right = pastRight ? pixels[row * width + width - 1] : 0;
        int near = x < width / 2 ? left : right, far = x < width / 2 ? right : left;
        return light(near) ? near : light(far) ? far : 0;
    }

    private static boolean light(int pixel) {
        return pixel >>> 24 == 0xFF
                && Math.min(pixel >> 16 & 0xFF, Math.min(pixel >> 8 & 0xFF, pixel & 0xFF)) >= LIGHT;
    }

    private static int share(int pixel, int page) {
        if (page == 0 || pixel >>> 24 != 0xFF) return 0;
        int share = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8)
            share = Math.min(share, (pixel >> shift & 0xFF) * 0xFF / (page >> shift & 0xFF));
        return share;
    }

    /** What remains of an opaque pixel, not premultiplied, without its share of the page. */
    private static int without(int pixel, int page, int share) {
        if (share == 0) return pixel;
        int alpha = 0xFF - share, result = alpha;
        if (alpha == 0) return 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int own = (pixel >> shift & 0xFF) - (page >> shift & 0xFF) * share / 0xFF;
            result = result << 8 | DeltaSkinTransparency.component(Math.max(0, own), alpha);
        }
        return result;
    }
}
