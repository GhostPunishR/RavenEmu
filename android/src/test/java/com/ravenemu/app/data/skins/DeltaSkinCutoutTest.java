package com.ravenemu.app.data.skins;

import org.junit.Test;
import static org.junit.Assert.*;

/** A button's picture over a dark game: none of the page around it is left. */
public final class DeltaSkinCutoutTest {
    private static final int WHITE = 0xFFFFFFFF, LAVENDER = 0xFFC3AAF0, BLACK = 0xFF000000, PURPLE = 0xFF320C79;
    private static final int EDGE = 4;

    @Test public void aSoftEdgeKeepsItsOwnPartOnly() {
        // The page, three pixels of a black outline's edge, the outline, the button.
        int[] pixels = {WHITE, 0xFFF4F4F4, 0xFFCDCDCD, 0xFF7B7B7B, 0xFF303030, BLACK, PURPLE, PURPLE};
        DeltaSkinCutout.clearPage(pixels, 8, 1, EDGE, true, false);
        assertArrayEquals(new int[] {0, 0x0B000000, 0x32000000, 0x84000000, 0xCF000000, BLACK, PURPLE, PURPLE}, pixels);
    }

    /** What is left of the whole image on a black game, its outline black. */
    @Test public void nothingLightIsLeftAroundTheButton() {
        for (int last : new int[] {WHITE, BLACK}) {
            int width = 24, rows = 12;
            int[] pixels = button(width, rows, last);
            DeltaSkinCutout.clearPage(pixels, width, rows, EDGE, true, false);
            for (int i = 0; i < pixels.length; i++) {
                int x = i % width, y = i / width;
                if (x >= 9 && x < width - 3 && y >= 6) assertEquals("The button itself at " + x + ", " + y, PURPLE, pixels[i]);
                else assertTrue("Left at " + x + ", " + y + ": " + Integer.toHexString(pixels[i]), onBlack(pixels[i]) <= 3);
            }
        }
    }

    /** Lavender from the tenth row, as some pages turn to their panel's colour
     * before the picture's end; the skin's last column white, or not. */
    private static int[] button(int width, int rows, int last) {
        int[] pixels = new int[width * rows];
        for (int i = 0; i < pixels.length; i++) {
            int x = i % width, y = i / width, page = y < 9 ? WHITE : LAVENDER;
            // The button begins at 9, 6: a black outline of 2, its edge before it.
            int into = Math.min(x - 3, y);
            pixels[i] = x == width - 1 ? last : x >= 9 && y >= 6 && x < width - 3 ? PURPLE
                    : into >= 4 ? BLACK : into == 3 ? mix(page, 0x40) : into == 2 ? mix(page, 0x90)
                    : into == 1 ? mix(page, 0xE0) : page;
        }
        return pixels;
    }

    @Test public void aLightButtonWithoutAnOutlineIsNotEaten() {
        int grey = 0xFFC0C0C0;
        int[] pixels = {
                WHITE, WHITE, WHITE, WHITE,
                WHITE, grey, grey, grey,
                WHITE, grey, grey, grey,
        };
        DeltaSkinCutout.clearPage(pixels, 4, 3, EDGE, true, false);
        assertArrayEquals(new int[] {0, 0, 0, 0, 0, grey, grey, grey, 0, grey, grey, grey}, pixels);
    }

    @Test public void whiteInsideTheButtonAndThePageBelowStay() {
        int[] pixels = {
                WHITE, WHITE, WHITE, WHITE, WHITE,
                WHITE, BLACK, BLACK, BLACK, WHITE,
                WHITE, BLACK, WHITE, BLACK, WHITE,
                WHITE, BLACK, BLACK, BLACK, WHITE,
                WHITE, WHITE, WHITE, WHITE, WHITE,
        };
        DeltaSkinCutout.clearPage(pixels, 5, 4, EDGE, true, true);
        assertArrayEquals(new int[] {
                0, 0, 0, 0, 0,
                0, BLACK, BLACK, BLACK, 0,
                0, BLACK, WHITE, BLACK, 0,
                0, BLACK, BLACK, BLACK, 0,
                WHITE, WHITE, WHITE, WHITE, WHITE,
        }, pixels);
    }

    @Test public void onADarkOrTransparentPageTheButtonStaysAsItIs() {
        int[] pixels = {BLACK, PURPLE, BLACK, 0, 0x80FFFFFF, 0};
        int[] before = pixels.clone();
        DeltaSkinCutout.clearPage(pixels, 3, 2, EDGE, true, true);
        assertArrayEquals(before, pixels);
        // No side past the button: its page is unknown.
        int[] alone = {WHITE, PURPLE, WHITE};
        DeltaSkinCutout.clearPage(alone, 3, 1, EDGE, false, false);
        assertArrayEquals(new int[] {WHITE, PURPLE, WHITE}, alone);
        DeltaSkinCutout.clearPage(alone, 3, 0, EDGE, true, true);
        assertArrayEquals(new int[] {WHITE, PURPLE, WHITE}, alone);
    }

    private static int mix(int page, int share) {
        int pixel = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) pixel = pixel << 8 | (page >> shift & 0xFF) * share / 0xFF;
        return pixel;
    }

    /** The lightest component drawn over black. */
    private static int onBlack(int pixel) {
        int light = 0;
        for (int shift = 16; shift >= 0; shift -= 8) light = Math.max(light, (pixel >> shift & 0xFF) * (pixel >>> 24) / 0xFF);
        return light;
    }
}
