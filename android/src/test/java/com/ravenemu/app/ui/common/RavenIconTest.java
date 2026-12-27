package com.ravenemu.app.ui.common;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class RavenIconTest {
    private static final int ACCENT = 0xffa78bfa;

    /** Draws `glyph` in a 48 px box at (8, 8) of a 64 px bitmap. */
    private static Bitmap draw(RavenIcon.Glyph glyph, int tint) {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        RavenIcon icon = new RavenIcon(glyph, tint, 48);
        icon.setBounds(8, 8, 56, 56);
        icon.draw(new Canvas(bitmap));
        return bitmap;
    }

    @Test public void everyGlyphDrawsItsShapeInItsColourAndStaysInItsBox() {
        for (RavenIcon.Glyph glyph : RavenIcon.Glyph.values()) {
            Bitmap bitmap = draw(glyph, ACCENT);
            int painted = 0, solid = 0;
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int pixel = bitmap.getPixel(x, y);
                    if (Color.alpha(pixel) == 0) continue;
                    assertTrue(glyph + " outside its box at " + x + "," + y, x >= 8 && x < 56 && y >= 8 && y < 56);
                    painted++;
                    if (pixel == ACCENT) solid++;
                }
            }
            assertTrue(glyph + " draws a shape", painted > 60);
            assertTrue(glyph + " in its colour", solid > 20);
            bitmap.recycle();
        }
    }

    @Test public void theGbcScreenIsInColourAndDimsOnAnInactivePage() {
        Bitmap bitmap = draw(RavenIcon.Glyph.GBC, 0xffaaa2bc);
        // The screen's left side: the red end of the beta's colour screen.
        int left = bitmap.getPixel(8 + 21, 8 + 15);
        assertTrue(Integer.toHexString(left), Color.red(left) > Color.blue(left) + 40);
        RavenIcon dim = new RavenIcon(RavenIcon.Glyph.GBC, 0xffaaa2bc, 48);
        dim.setScreenAlpha(128);
        Bitmap dimmed = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        dim.setBounds(8, 8, 56, 56);
        dim.draw(new Canvas(dimmed));
        assertTrue(Color.alpha(dimmed.getPixel(8 + 21, 8 + 15)) < 200);
        bitmap.recycle();
        dimmed.recycle();
    }

    @Test public void theNintendoDsOpensOnTwoScreensAndEachConsoleHasItsPictogram() {
        Bitmap bitmap = draw(RavenIcon.Glyph.NDS, ACCENT);
        // The grid's (12, 6) and (12, 17.5): the middle of each screen.
        assertEquals(ACCENT, bitmap.getPixel(32, 20));
        assertEquals(ACCENT, bitmap.getPixel(32, 43));
        // The hinge, at the grid's (12, 12), parts the two halves.
        assertEquals(0, Color.alpha(bitmap.getPixel(32, 32)));
        bitmap.recycle();
        assertEquals(RavenIcon.Glyph.GB, RavenIcon.console("gb"));
        assertEquals(RavenIcon.Glyph.GBC, RavenIcon.console("gbc"));
        assertEquals(RavenIcon.Glyph.GBA, RavenIcon.console("gba"));
        assertEquals(RavenIcon.Glyph.NDS, RavenIcon.console("nds"));
        assertEquals(RavenIcon.Glyph.N64, RavenIcon.console("n64"));
    }

    @Test public void theNintendo64PadHasThreeGripsAndItsStickInTheMiddle() {
        Bitmap bitmap = draw(RavenIcon.Glyph.N64, ACCENT);
        // The grid's (12, 11.4): the stick. Below the body, at y 17: the three
        // grips' lines, and nothing between them.
        assertEquals(ACCENT, bitmap.getPixel(32, 31));
        assertEquals(ACCENT, bitmap.getPixel(8 + 5, 8 + 33));
        assertEquals(ACCENT, bitmap.getPixel(8 + 19, 8 + 34));
        assertEquals(ACCENT, bitmap.getPixel(8 + 43, 8 + 33));
        assertEquals(0, Color.alpha(bitmap.getPixel(8 + 16, 8 + 40)));
        assertEquals(0, Color.alpha(bitmap.getPixel(8 + 32, 8 + 40)));
        bitmap.recycle();
    }

    @Test public void aRadioMarkIsFilledOnlyWhenChosenAndTheTintFollows() {
        Bitmap on = draw(RavenIcon.Glyph.RADIO_ON, ACCENT), off = draw(RavenIcon.Glyph.RADIO_OFF, ACCENT);
        assertEquals(ACCENT, on.getPixel(32, 32));
        assertEquals(0, Color.alpha(off.getPixel(32, 32)));
        RavenIcon star = new RavenIcon(RavenIcon.Glyph.STAR, ACCENT, 24);
        star.setTint(0xffffd76a);
        assertEquals(0xffffd76a, star.tint());
        assertEquals(24, star.getIntrinsicWidth());
        assertEquals(RavenIcon.Glyph.STAR, star.glyph());
        on.recycle();
        off.recycle();
    }
}
