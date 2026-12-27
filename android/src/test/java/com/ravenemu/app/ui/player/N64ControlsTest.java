package com.ravenemu.app.ui.player;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.settings.ControlLayout;
import com.ravenemu.app.settings.ControlSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** The Nintendo 64's touch controls: their places, the stick, Z and the C buttons. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w411dp-h786dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class N64ControlsTest {
    private static final String[] SHOWN = {"Stick analogique", "Croix directionnelle", "Boutons C", "A", "B", "Z",
            "L", "R", "START"};
    private final List<Integer> changes = new ArrayList<>();
    private final List<String> tilts = new ArrayList<>();
    private ActivityController<Activity> host;
    private GameControlsView controls;
    private long downTime;

    @After public void release() {
        if (controls != null) controls.releaseAll();
        if (host != null) host.pause().stop().destroy();
        controls = null;
        host = null;
    }

    @Test public void portraitKeepsEveryControlApartOnTheScreen() {
        for (int width : new int[]{320, 360, 411, 480}) {
            open(width, 568);
            assertApart(width, 568);
            View stick = labelled("Stick analogique"), a = labelled("A"), b = labelled("B");
            View dpad = labelled("Croix directionnelle"), c = labelled("Boutons C"), start = labelled("START");
            assertEquals("Level with the stick", middleY(stick), (b.getTop() + a.getBottom()) / 2f, 1f);
            assertTrue("B above and to the left of A", b.getTop() < a.getTop() && b.getLeft() < a.getLeft());
            assertTrue(dpad.getTop() > stick.getBottom() && c.getTop() > a.getBottom());
            assertTrue(start.getLeft() >= dpad.getRight() && start.getRight() <= c.getLeft());
            assertTrue(labelled("Z").getRight() < labelled("L").getLeft());
            assertTrue(labelled("Z").getBottom() < stick.getTop());
            release();
        }
    }

    @Test @Config(qualifiers = "en-rUS-w640dp-h360dp-land-mdpi")
    public void landscapePutsThemInTheColumnsBesideThePicture() {
        for (int[] stage : new int[][]{{568, 264}, {640, 304}, {914, 355}}) {
            open(stage[0], stage[1]);
            assertApart(stage[0], stage[1]);
            int side = Math.round(controls.sideWidth()), strip = stage[1] - Math.round(GameControlsView.BOTTOM_STRIP);
            for (String name : SHOWN) {
                View control = labelled(name);
                assertTrue(name, "START".equals(name) ? control.getTop() >= strip
                        : control.getRight() <= side || control.getLeft() >= stage[0] - side);
            }
            assertTrue("The stick where the thumb rests",
                    labelled("Stick analogique").getTop() > labelled("Croix directionnelle").getBottom());
            assertTrue(labelled("B").getTop() > labelled("Boutons C").getBottom());
            release();
        }
    }

    @Test public void theLargestControlsStillFitTheScreen() {
        open(360, 568);
        controls.setSettings(new ControlSettings(false, ControlSettings.SCALE_MAX, ControlSettings.GAP_MAX,
                ControlSettings.STYLE_CONTRAST));
        lay(360, 568);
        assertApart(360, 568);
    }

    @Test public void eachButtonIsTheRetroPadsThatRavenN64Reads() {
        open(411, 568);
        assertEquals(NativeBridge.B, pressed("A", 0, 0));
        assertEquals(NativeBridge.Y, pressed("B", 0, 0));
        assertEquals(NativeBridge.L2, pressed("Z", 0, 0));
        assertEquals(NativeBridge.L, pressed("L", 0, 0));
        assertEquals(NativeBridge.R, pressed("R", 0, 0));
        assertEquals(NativeBridge.START, pressed("START", 0, 0));
        int away = Math.round(labelled("Boutons C").getWidth() * .3f);
        assertEquals("C up", NativeBridge.SELECT, pressed("Boutons C", 0, -away));
        assertEquals("C down", NativeBridge.A, pressed("Boutons C", 0, away));
        assertEquals("C left", NativeBridge.X, pressed("Boutons C", -away, 0));
        assertEquals("C right", NativeBridge.R2, pressed("Boutons C", away, 0));
        assertEquals("Between the four, nothing", 0, pressed("Boutons C", 0, 0));
        assertEquals("Between two, both", NativeBridge.SELECT | NativeBridge.R2, pressed("Boutons C", away / 2, -away / 2));

        controls.setConsole("gba");
        lay(411, 568);
        assertEquals("The other consoles keep theirs", NativeBridge.A, pressed("A", 0, 0));
        assertEquals(NativeBridge.B, pressed("B", 0, 0));
        assertEquals(View.VISIBLE, labelled("SELECT").getVisibility());
        for (String name : new String[]{"Stick analogique", "Boutons C", "Z"})
            assertEquals(name, View.GONE, labelled(name).getVisibility());
    }

    @Test public void theStickTiltsUpToItsRingAndSpringsBack() {
        open(411, 568);
        View stick = labelled("Stick analogique");
        float x = middleX(stick), y = middleY(stick), radius = stick.getWidth() / 2f;
        touch(MotionEvent.ACTION_DOWN, x, y);
        assertTrue("At rest under the finger", tilts.isEmpty());
        touch(MotionEvent.ACTION_MOVE, x + 2, y);
        assertTrue("Within its play", tilts.isEmpty());
        touch(MotionEvent.ACTION_MOVE, x + radius * .58f * .55f, y);
        assertEquals("0.50,0.00", last());
        touch(MotionEvent.ACTION_MOVE, x, y - radius);
        assertEquals("0.00,-1.00", last());
        touch(MotionEvent.ACTION_MOVE, x + 3 * radius, y + 3 * radius);
        assertEquals("Off the ring, on the circle", "0.71,0.71", last());
        touch(MotionEvent.ACTION_UP, x + 3 * radius, y + 3 * radius);
        assertEquals("0.00,0.00", last());
        assertTrue("No button", changes.isEmpty());
        int moves = tilts.size();
        assertFalse("Outside the ring", touch(MotionEvent.ACTION_DOWN, stick.getLeft() + 2, stick.getTop() + 2));
        assertEquals(moves, tilts.size());
    }

    @Test public void oneThumbHoldsTheStickWhileTheOtherPlays() {
        open(411, 568);
        View stick = labelled("Stick analogique"), a = labelled("A");
        float x = middleX(stick) - stick.getWidth() / 2f + 4, y = middleY(stick);
        touch(MotionEvent.ACTION_DOWN, x, y);
        assertEquals("-1.00,0.00", last());
        int second = 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT;
        touch(MotionEvent.ACTION_POINTER_DOWN | second, x, y, middleX(a), middleY(a));
        assertEquals(NativeBridge.B, current());
        touch(MotionEvent.ACTION_POINTER_UP | second, x, y, middleX(a), middleY(a));
        assertEquals(0, current());
        assertEquals("Still held", "-1.00,0.00", last());
        controls.releaseAll();
        assertEquals("0.00,0.00", last());
        int moves = tilts.size();
        touch(MotionEvent.ACTION_MOVE, x + 10, y);
        assertEquals("Until a new press", moves, tilts.size());
        touch(MotionEvent.ACTION_UP, x + 10, y);
    }

    @Test public void editingMovesTheStickWithoutTiltingIt() {
        open(411, 568);
        View stick = labelled("Stick analogique");
        int left = stick.getLeft();
        controls.setEditing(true);
        touch(MotionEvent.ACTION_DOWN, middleX(stick), middleY(stick));
        touch(MotionEvent.ACTION_MOVE, middleX(stick) + 30, middleY(stick) - 20);
        touch(MotionEvent.ACTION_UP, middleX(stick) + 30, middleY(stick) - 20);
        lay(411, 568);
        assertEquals(left + 30, stick.getLeft());
        ControlLayout layout = controls.controlLayout();
        controls.setEditing(false);
        assertEquals("The tenth control", "stick", ControlLayout.CONTROLS[9]);
        assertEquals(30f, layout.dx(9), .1f);
        assertEquals(-20f, layout.dy(9), .1f);
        assertTrue(tilts.isEmpty());
    }

    @Test public void theDirectionsAreAccessibleActionsToo() {
        open(411, 568);
        View stick = labelled("Stick analogique"), c = labelled("Boutons C");
        assertTrue(stick.performAccessibilityAction(TouchControl.ACTION_LEFT, null));
        assertEquals("-1.00,0.00", last());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertEquals("0.00,0.00", last());
        assertTrue(c.performAccessibilityAction(TouchControl.ACTION_UP, null));
        assertEquals(NativeBridge.SELECT, current());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertEquals(0, current());
        controls.setEnabled(false);
        assertFalse(stick.performAccessibilityAction(TouchControl.ACTION_LEFT, null));
        assertFalse(c.performAccessibilityAction(TouchControl.ACTION_UP, null));
    }

    private void open(int width, int height) {
        changes.clear();
        tilts.clear();
        host = Robolectric.buildActivity(Activity.class).setup().visible();
        controls = new GameControlsView(host.get(), changes::add, () -> {});
        controls.setStickListener((x, y) -> tilts.add(String.format(Locale.ROOT, "%.2f,%.2f", x + 0f, y + 0f)));
        controls.setConsole("n64");
        host.get().setContentView(controls, new ViewGroup.LayoutParams(width, height));
        shadowOf(Looper.getMainLooper()).idle();
        lay(width, height);
    }

    private void lay(int width, int height) {
        controls.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        controls.layout(0, 0, width, height);
    }

    /** Within the view and none over another; A and B, round, may share a corner. */
    private void assertApart(int width, int height) {
        List<View> shown = new ArrayList<>();
        for (int i = 0; i < controls.getChildCount(); i++)
            if (controls.getChildAt(i).getVisibility() == View.VISIBLE) shown.add(controls.getChildAt(i));
        assertEquals("The nine controls and the menu", SHOWN.length + 1, shown.size());
        for (View one : shown) {
            assertTrue(name(one), one.getLeft() >= 0 && one.getTop() >= 0 && one.getRight() <= width
                    && one.getBottom() <= height && one.getWidth() > 0);
            for (View other : shown) {
                if (one == other) continue;
                if (one instanceof TouchButton && other instanceof TouchButton
                        && ((TouchButton) one).kind == TouchButton.ROUND && ((TouchButton) other).kind == TouchButton.ROUND) {
                    double apart = Math.hypot(middleX(one) - middleX(other), middleY(one) - middleY(other));
                    assertTrue("A and B do not touch", apart >= one.getWidth());
                    continue;
                }
                Rect common = new Rect(one.getLeft(), one.getTop(), one.getRight(), one.getBottom());
                boolean over = common.intersect(other.getLeft(), other.getTop(), other.getRight(), other.getBottom());
                // A dp rounded to the other side is no overlap.
                assertFalse(width + " dp: " + name(one) + " over " + name(other),
                        over && common.width() > 1 && common.height() > 1);
            }
        }
    }

    /** What a finger on the control, off its middle by dx and dy, sends. */
    private int pressed(String name, float dx, float dy) {
        View control = labelled(name);
        float x = middleX(control) + dx, y = middleY(control) + dy;
        touch(MotionEvent.ACTION_DOWN, x, y);
        int sent = current();
        touch(MotionEvent.ACTION_UP, x, y);
        assertEquals(name + " released", 0, current());
        return sent;
    }

    private View labelled(String name) {
        for (int i = 0; i < controls.getChildCount(); i++)
            if (name.equals(name(controls.getChildAt(i)))) return controls.getChildAt(i);
        throw new AssertionError("Missing control: " + name);
    }

    private static String name(View view) { return String.valueOf(view.getContentDescription()); }
    private static float middleX(View view) { return (view.getLeft() + view.getRight()) / 2f; }
    private static float middleY(View view) { return (view.getTop() + view.getBottom()) / 2f; }
    private int current() { return changes.isEmpty() ? 0 : changes.get(changes.size() - 1); }
    private String last() { return tilts.isEmpty() ? "none" : tilts.get(tilts.size() - 1); }

    /** One finger, or two: x and y of each. */
    private boolean touch(int action, float... places) {
        int count = places.length / 2;
        if ((action & MotionEvent.ACTION_MASK) == MotionEvent.ACTION_DOWN) downTime = SystemClock.uptimeMillis();
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[count];
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[count];
        for (int i = 0; i < count; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = i;
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = places[2 * i];
            coords[i].y = places[2 * i + 1];
            coords[i].pressure = 1f;
            coords[i].size = 1f;
        }
        MotionEvent event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, count, properties, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try { return controls.dispatchTouchEvent(event); } finally { event.recycle(); }
    }
}
