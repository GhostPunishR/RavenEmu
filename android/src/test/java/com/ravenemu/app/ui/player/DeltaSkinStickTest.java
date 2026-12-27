package com.ravenemu.app.ui.player;

import com.ravenemu.app.data.skins.DeltaSkin;
import com.ravenemu.app.data.skins.DeltaSkinFixtures;
import com.ravenemu.app.ui.player.DeltaSkinLayout.Box;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** The fixtures' Nintendo 64 skin drawn twice as large: its stick's frame is
 * (80, 120, 160 × 160), the D-pad's (40, 360, 240 × 240). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class DeltaSkinStickTest {
    private static final Box PANEL = new Box(0, 0, 640, 640);
    private final float[] tilt = new float[2];
    private int changes;
    private DeltaSkin.Representation skin;
    private DeltaSkinInput buttons;
    private DeltaSkinStick stick;

    @Before public void place() throws Exception {
        skin = DeltaSkin.parse(DeltaSkinFixtures.n64Manifest("N64")).portrait(DeltaSkin.Kind.STANDARD);
        buttons = new DeltaSkinInput(DeltaSkin.Console.N64, skin, PANEL);
        stick = stick(skin);
    }

    @Test public void theTiltIsTheFingersDistanceUpToTheFramesEdge() {
        assertTrue(stick.take(3, 160, 200, buttons));
        assertEquals("On the middle, nothing", 0, changes);
        stick.move(240, 200);
        assertArrayEquals(new float[]{1f, 0f}, tilt, .001f);
        stick.move(160, 900);
        assertArrayEquals("Never beyond, even off the skin", new float[]{0f, 1f}, tilt, .001f);
        stick.move(160 - 400, 200 - 400);
        assertArrayEquals("Full along a diagonal too", new float[]{-.7071f, -.7071f}, tilt, .001f);
        stick.move(200, 200);
        assertTrue("Half way, about half", tilt[0] > .4f && tilt[0] < .5f && tilt[1] == 0f);
        stick.release();
        assertArrayEquals(new float[2], tilt, 0f);
        int before = changes;
        stick.release();
        assertEquals("Told once", before, changes);
    }

    @Test public void oneFingerHoldsItAndADrawnButtonComesBeforeItsEdges() {
        assertFalse("Too far", stick.take(1, 400, 200, buttons));
        assertFalse("The D-pad, though within the stick's lower edge", stick.take(1, 160, 380, buttons));
        assertTrue("The gap above the D-pad", stick.take(1, 160, 340, buttons));
        assertArrayEquals(new float[]{0f, 1f}, tilt, .001f);
        assertTrue(stick.heldBy(1));
        assertFalse("A second finger", stick.take(2, 160, 200, buttons));
        assertFalse(stick.heldBy(2));
        stick.release();
        assertFalse(stick.heldBy(1));
        assertTrue(stick.take(2, 160, 200, buttons));
    }

    @Test public void onlyAnN64SkinsStickIsOneAndItsImageKeepsItsSize() throws Exception {
        assertEquals(180, stick.imageWidth);
        assertEquals(200, stick.imageHeight);
        DeltaSkinStick bare = stick(DeltaSkin.parse(DeltaSkinFixtures.n64Manifest("N64").replace(
                "\"thumbstick\":{\"name\":\"knob.pdf\",\"width\":90,\"height\":100},", ""))
                .portrait(DeltaSkin.Kind.STANDARD));
        assertEquals(0, bare.imageWidth);
        assertTrue(bare.take(1, 160, 200, buttons));
        assertNull(DeltaSkinStick.of(DeltaSkin.Console.GBA, skin, PANEL, (x, y) -> {}));
        assertNull(DeltaSkinStick.of(DeltaSkin.Console.N64, DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS"))
                .portrait(DeltaSkin.Kind.STANDARD), PANEL, (x, y) -> {}));
    }

    private DeltaSkinStick stick(DeltaSkin.Representation representation) {
        return DeltaSkinStick.of(DeltaSkin.Console.N64, representation, PANEL, (x, y) -> {
            tilt[0] = x;
            tilt[1] = y;
            changes++;
        });
    }
}
