package com.ravenemu.app.ui.player;
import com.ravenemu.app.bridge.NativeBridge;

import android.view.KeyEvent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** The beta's GamepadMapper cases, on the native module's button masks. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class GamepadMapperTest {
    private static final int DOWN = KeyEvent.ACTION_DOWN, UP = KeyEvent.ACTION_UP;

    @Test public void faceButtonsPressAndRelease() {
        GamepadMapper mapper = new GamepadMapper();
        assertTrue(mapper.key(KeyEvent.KEYCODE_BUTTON_A, DOWN, 0));
        assertEquals(NativeBridge.A, mapper.mask());
        assertTrue(mapper.key(KeyEvent.KEYCODE_BUTTON_A, UP, 0));
        assertEquals(0, mapper.mask());
        mapper.key(KeyEvent.KEYCODE_BUTTON_START, DOWN, 0);
        mapper.key(KeyEvent.KEYCODE_BUTTON_R2, DOWN, 0);
        assertEquals(NativeBridge.START | NativeBridge.R, mapper.mask());
    }

    /** The Nintendo DS's X and Y, from the controller's own. */
    @Test public void xAndYReachTheCore() {
        GamepadMapper mapper = new GamepadMapper();
        assertTrue(mapper.key(KeyEvent.KEYCODE_BUTTON_X, DOWN, 0));
        assertTrue(mapper.key(KeyEvent.KEYCODE_BUTTON_Y, DOWN, 0));
        assertEquals(NativeBridge.X | NativeBridge.Y, mapper.mask());
        assertTrue(mapper.key(KeyEvent.KEYCODE_BUTTON_X, UP, 0));
        assertEquals(NativeBridge.Y, mapper.mask());
    }

    @Test public void keyRepeatDoesNotPressAgainAndOtherKeysStayWithTheSystem() {
        GamepadMapper mapper = new GamepadMapper();
        assertFalse(mapper.key(KeyEvent.KEYCODE_BUTTON_B, DOWN, 3));
        assertFalse(mapper.handles(KeyEvent.KEYCODE_BACK));
        assertFalse(mapper.handles(KeyEvent.KEYCODE_VOLUME_UP));
        assertFalse(mapper.key(KeyEvent.KEYCODE_VOLUME_UP, DOWN, 0));
        assertTrue(mapper.handles(KeyEvent.KEYCODE_DPAD_LEFT));
        assertEquals(0, mapper.mask());
    }

    @Test public void theStickMovesTheDpadPastHalfItsTravelAndReleasesOnReturn() {
        GamepadMapper mapper = new GamepadMapper();
        mapper.axes(0f, 0f, -0.9f, 0.1f);
        assertEquals(NativeBridge.LEFT, mapper.mask());
        mapper.axes(0f, 0f, 0.9f, 0f);
        assertEquals(NativeBridge.RIGHT, mapper.mask());
        mapper.axes(0f, 0f, 0.4f, -0.45f);
        assertEquals("Inside the dead zone", 0, mapper.mask());
    }

    @Test public void theHatWinsOverTheStickAndGivesDiagonals() {
        GamepadMapper mapper = new GamepadMapper();
        mapper.axes(1f, -1f, -0.9f, 0.9f);
        assertEquals(NativeBridge.RIGHT | NativeBridge.UP, mapper.mask());
        mapper.axes(0f, 1f, 0f, 0f);
        assertEquals(NativeBridge.DOWN, mapper.mask());
    }

    /** As on the console's controller held the same way: RavenN64 reads its A
     * on the RetroPad's lower button, B; its B on the left one, Y. */
    @Test public void theNintendo64sButtonsGoByTheirPlace() {
        GamepadMapper mapper = new GamepadMapper();
        assertFalse(mapper.handles(KeyEvent.KEYCODE_BUTTON_THUMBL));
        mapper.setConsole("n64");
        int[][] pairs = {{KeyEvent.KEYCODE_BUTTON_A, NativeBridge.B}, {KeyEvent.KEYCODE_BUTTON_X, NativeBridge.Y},
                {KeyEvent.KEYCODE_BUTTON_B, NativeBridge.A}, {KeyEvent.KEYCODE_BUTTON_Y, NativeBridge.X},
                {KeyEvent.KEYCODE_BUTTON_L1, NativeBridge.L}, {KeyEvent.KEYCODE_BUTTON_R1, NativeBridge.R},
                {KeyEvent.KEYCODE_BUTTON_L2, NativeBridge.L2}, {KeyEvent.KEYCODE_BUTTON_R2, NativeBridge.R2},
                {KeyEvent.KEYCODE_BUTTON_THUMBL, NativeBridge.L3}, {KeyEvent.KEYCODE_BUTTON_THUMBR, NativeBridge.R3},
                {KeyEvent.KEYCODE_BUTTON_SELECT, NativeBridge.SELECT}, {KeyEvent.KEYCODE_BUTTON_START, NativeBridge.START},
                {KeyEvent.KEYCODE_DPAD_UP, NativeBridge.UP}};
        for (int[] pair : pairs) {
            assertTrue(mapper.key(pair[0], DOWN, 0));
            assertEquals(pair[1], mapper.mask());
            mapper.key(pair[0], UP, 0);
        }
        mapper.key(KeyEvent.KEYCODE_BUTTON_A, DOWN, 0);
        mapper.setConsole("gba");
        assertEquals("Nothing held across the change", 0, mapper.mask());
        mapper.key(KeyEvent.KEYCODE_BUTTON_A, DOWN, 0);
        assertEquals(NativeBridge.A, mapper.mask());
    }

    @Test public void theNintendo64sSticksStayAnalogAndTheTriggersMayBeAxes() {
        GamepadMapper mapper = new GamepadMapper();
        mapper.axes(0f, 0f, 1f, 0f);
        mapper.secondAxes(1f, 0f, 1f, 1f);
        assertEquals("The other consoles have neither", NativeBridge.RIGHT, mapper.mask());
        assertEquals(0f, mapper.leftX, 0f);
        assertEquals(0f, mapper.rightX, 0f);
        mapper.setConsole("n64");
        assertEquals(0, mapper.mask());
        mapper.axes(0f, 1f, .55f, 0f);
        assertEquals("The hat is the D-pad, the stick is not", NativeBridge.DOWN, mapper.mask());
        assertEquals(.5f, mapper.leftX, .001f);
        mapper.axes(0f, 0f, .05f, -.05f);
        assertEquals("A stick at rest never drifts", 0f, mapper.leftX, 0f);
        assertEquals(0f, mapper.leftY, 0f);
        mapper.axes(0f, 0f, 1f, 1f);
        assertEquals("Never beyond the circle", 1f, Math.hypot(mapper.leftX, mapper.leftY), .001f);
        mapper.secondAxes(0f, -1f, .8f, .2f);
        assertEquals(-1f, mapper.rightY, .001f);
        assertEquals(NativeBridge.L2, mapper.mask());
        mapper.secondAxes(0f, 0f, 0f, 0f);
        assertEquals(0f, mapper.rightY, 0f);
        assertEquals(0, mapper.mask());
        mapper.reset();
        assertEquals(0f, mapper.leftX, 0f);
    }

    @Test public void aButtonHeldByTwoSourcesStaysUntilBothRelease() {
        GamepadMapper mapper = new GamepadMapper();
        mapper.key(KeyEvent.KEYCODE_BUTTON_L1, DOWN, 0);
        mapper.key(KeyEvent.KEYCODE_BUTTON_L2, DOWN, 0);
        mapper.key(KeyEvent.KEYCODE_BUTTON_L1, UP, 0);
        assertEquals(NativeBridge.L, mapper.mask());
        mapper.key(KeyEvent.KEYCODE_BUTTON_L2, UP, 0);
        assertEquals(0, mapper.mask());
        mapper.key(KeyEvent.KEYCODE_DPAD_LEFT, DOWN, 0);
        mapper.axes(-1f, 0f, 0f, 0f);
        mapper.key(KeyEvent.KEYCODE_DPAD_LEFT, UP, 0);
        assertEquals("The hat still holds left", NativeBridge.LEFT, mapper.mask());
        mapper.reset();
        assertEquals(0, mapper.mask());
    }
}
