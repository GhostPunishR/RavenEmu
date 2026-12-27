package com.ravenemu.app.data.skins;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeltaSkinTransparencyTest {
    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;

    @Test public void opaqueAndEmptyPixelsKeepTheirMeaning() {
        assertEquals(0xFF336699, recover(0xFF336699, 0xFF336699));
        assertEquals(WHITE, recover(WHITE, WHITE));
        assertEquals(BLACK, recover(BLACK, BLACK));
        assertEquals("nothing drawn", 0, recover(WHITE, BLACK));
    }

    @Test public void aMultipliedShadowIsTranslucentBlackNotAWhiteSquare() {
        // Multiply at 40 % of white: 0.6 of the white background, nothing of the black one.
        assertEquals(0x66000000, recover(0xFF999999, BLACK));
    }

    @Test public void everyColourAndAlphaComesBackWithinItsRounding() {
        int[] components = {0, 1, 60, 128, 200, 254, 255};
        for (int alpha = 1; alpha <= 255; alpha++) {
            for (int component : components) {
                int colour = component << 16 | (255 - component) << 8 | component / 2;
                int found = recover(over(colour, alpha, 255), over(colour, alpha, 0));
                assertTrue("alpha " + alpha, Math.abs((found >>> 24) - alpha) <= 1);
                for (int shift = 0; shift <= 16; shift += 8) {
                    // Low alphas keep few levels of a colour: what is drawn must match, not the colour itself.
                    assertEquals(drawn(colour >> shift & 0xFF, alpha), drawn(found >> shift & 0xFF, found >>> 24), 1.01);
                }
            }
        }
    }

    @Test public void aColouredMultiplyNeverGetsBrighter() {
        // Through a red filter: red passes, green and blue are halved.
        assertEquals(0x80000000, recover(0xFFFF7F7F, BLACK));
    }

    @Test public void onlyTheGivenPixelsChange() {
        int[] onBlack = {BLACK, BLACK, BLACK};
        DeltaSkinTransparency.recover(new int[] {WHITE, WHITE, WHITE}, onBlack, 2);
        assertArrayEquals(new int[] {0, 0, BLACK}, onBlack);
    }

    private static int recover(int onWhite, int onBlack) {
        int[] pixel = {onBlack};
        DeltaSkinTransparency.recover(new int[] {onWhite}, pixel, 1);
        return pixel[0];
    }

    private static int over(int colour, int alpha, int background) {
        int result = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8)
            result = result << 8 | (int) Math.round(drawn(colour >> shift & 0xFF, alpha) + background * (255 - alpha) / 255.0);
        return result;
    }

    private static double drawn(int component, int alpha) { return component * alpha / 255.0; }
}
