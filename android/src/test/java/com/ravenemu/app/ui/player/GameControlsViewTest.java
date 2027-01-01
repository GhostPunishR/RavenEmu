package com.ravenemu.app.ui.player;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.settings.ConsoleSettings;
import com.ravenemu.app.settings.ControlLayout;
import com.ravenemu.app.settings.ControlSettings;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w320dp-h568dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class GameControlsViewTest {
    private final List<Integer> changes = new ArrayList<>();
    private GameControlsView controls;
    private ActivityController<Activity> host;
    private long downTime;

    @After public void release() {
        if (controls != null) controls.releaseAll();
        if (host != null) host.pause().stop().destroy();
        // A theme chosen by a test stays with it.
        org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences(
                com.ravenemu.app.settings.PlaybackSettings.PREFERENCES, 0).edit().clear().commit();
    }

    @Test public void portraitUsesTheOriginalStaggeredLayout() {
        open(320, false);
        View dpad = labelled("Croix directionnelle"), a = labelled("A"), b = labelled("B");
        assertEquals(234, controls.getMeasuredHeight());
        assertEquals(16, dpad.getLeft());
        assertEquals(132, dpad.getWidth());
        assertEquals(60, a.getWidth());
        assertTrue(a.getLeft() > b.getLeft());
        assertTrue(a.getTop() < b.getTop());
        assertTrue(labelled("SELECT").getTop() > dpad.getBottom());
        assertTrue(labelled("START").getTop() > b.getBottom());
        assertEquals(View.GONE, labelled("L").getVisibility());
        assertEquals(View.GONE, labelled("R").getVisibility());
    }

    @Test public void onlyThePressedPartTakesTheAccent() {
        open(320, false);
        View dpad = labelled("Croix directionnelle"), a = labelled("A");
        int arm = dpad.getWidth() / 3, x = dpad.getWidth() / 2 - arm * 3 / 8;
        int up = dpad.getHeight() / 6, down = dpad.getHeight() - up;
        Bitmap idle = render(dpad);
        assertTrue("A dark face", red(idle.getPixel(x, up)) < 0x60);
        assertEquals("Outside the cross, nothing", 0, android.graphics.Color.alpha(idle.getPixel(2, 2)));
        touch(MotionEvent.ACTION_DOWN, 6, centerX(dpad), centerY(dpad) - 40);
        assertEquals(NativeBridge.UP, current());
        Bitmap pressed = render(dpad);
        assertTrue("Up lit", red(pressed.getPixel(x, up)) > 0x80);
        assertTrue("Down not", red(pressed.getPixel(x, down)) < 0x60);
        touch(MotionEvent.ACTION_UP, 6, centerX(dpad), centerY(dpad) - 40);

        int side = a.getWidth() / 4, middle = a.getHeight() / 2;
        assertTrue(red(render(a).getPixel(side, middle)) < 0x60);
        touch(MotionEvent.ACTION_DOWN, 7, centerX(a), centerY(a));
        assertTrue("A pressed takes the accent", red(render(a).getPixel(side, middle)) > 0x80);
        touch(MotionEvent.ACTION_UP, 7, centerX(a), centerY(a));
        assertTrue(red(render(a).getPixel(side, middle)) < 0x60);
    }

    @Test public void theNvidiaThemeDrawsTheControlsInRetroArchsGreen() {
        com.ravenemu.app.ui.common.RavenTheme.store(org.robolectric.RuntimeEnvironment.getApplication(),
                com.ravenemu.app.ui.common.RavenTheme.NVIDIA);
        open(320, false);
        View a = labelled("A");
        int side = a.getWidth() / 4, middle = a.getHeight() / 2;
        int idle = render(a).getPixel(side, middle);
        assertTrue("A dark face", green(idle) < 0x60);
        touch(MotionEvent.ACTION_DOWN, 7, centerX(a), centerY(a));
        int pressed = render(a).getPixel(side, middle);
        assertTrue("Pressed in the green, not the violet: " + Integer.toHexString(pressed),
                green(pressed) > 0x80 && green(pressed) > red(pressed) + 0x20
                        && green(pressed) > android.graphics.Color.blue(pressed) + 0x40);
        touch(MotionEvent.ACTION_UP, 7, centerX(a), centerY(a));
    }

    @Test public void sizeAndSpacingFollowTheInterfaceSettingsLikeTheBeta() {
        open(320, false);
        apply(new ControlSettings(false, 115, 80, ControlSettings.STYLE_CLASSIC));
        View dpad = labelled("Croix directionnelle"), a = labelled("A"), b = labelled("B");
        assertEquals("132 dp at 115 %", 152, dpad.getWidth());
        assertEquals(69, a.getWidth());
        assertEquals(69, b.getWidth());
        assertEquals("D-pad, 80 dp, the pills and 16 dp", 288, controls.getMeasuredHeight());
        assertEquals(dpad.getBottom() + 80, labelled("SELECT").getTop(), 1);
        assertEquals(320 - 28, a.getRight(), 1);
        assertEquals(dpad.getBottom(), b.getBottom(), 1);

        apply(new ControlSettings(false, 80, 20, ControlSettings.STYLE_CLASSIC));
        assertEquals(106, dpad.getWidth());
        assertEquals("A and B never go under 48 dp", 48, a.getWidth());
        assertEquals(182, controls.getMeasuredHeight());
        assertEquals(dpad.getBottom() + 20, labelled("SELECT").getTop(), 1);

        apply(ControlSettings.DEFAULTS);
        assertEquals(234, controls.getMeasuredHeight());
        assertEquals(132, dpad.getWidth());
        assertEquals(60, a.getWidth());
    }

    @Test public void theShoulderRowKeepsTheChosenSpacing() {
        open(320, true);
        apply(new ControlSettings(false, 100, 20, ControlSettings.STYLE_CLASSIC));
        View l = labelled("L"), dpad = labelled("Croix directionnelle");
        assertEquals(0, l.getTop());
        assertEquals(l.getBottom() + 20, dpad.getTop(), 1);
        assertEquals(40 + 20 + 132 + 20 + 40 + 16, controls.getMeasuredHeight());
    }

    @Test public void gbaPortraitHasACenteredMenuWithoutExtraGameInput() {
        int[] menus = {0};
        open(320, true, () -> menus[0]++);
        View l = labelled("L"), r = labelled("R"), menu = labelled("Menu du jeu");
        assertEquals(View.VISIBLE, menu.getVisibility());
        assertEquals("The menu is centered", 160f, centerX(menu), 0.5f);
        assertEquals("Aligned with shoulder buttons", centerY(l), centerY(menu), 0.5f);
        assertTrue("No overlap with L", l.getRight() < menu.getLeft());
        assertTrue("No overlap with R", menu.getRight() < r.getLeft());
        int shown = 0;
        for (int i = 0; i < controls.getChildCount(); i++)
            if (controls.getChildAt(i).getVisibility() == View.VISIBLE) shown++;
        assertEquals("Only the seven game controls and the menu", 8, shown);

        assertTrue(touch(MotionEvent.ACTION_DOWN, 12, centerX(menu), centerY(menu)));
        assertTrue(touch(MotionEvent.ACTION_UP, 12, centerX(menu), centerY(menu)));
        // View posts its click to the UI loop; controls publish their input synchronously.
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, menus[0]);
        assertTrue("Opening the menu must never press a core button", changes.isEmpty());

        controls.setEditing(true);
        assertFalse("The menu must not open during control editing", menu.isEnabled());
        controls.setEditing(false);
        assertTrue(menu.isEnabled());
    }

    /** The owner's layout: the GB/GBC as the GBA, the Menu alone at the
     * centre of a top row, the D-pad and A/B below it, never between Select
     * and Start; only L and R are missing. */
    @Test public void gbAndGbcLayOutLikeTheGbaWithTheMenuAloneInTheTopRow() {
        int[] menus = {0};
        open(360, false, () -> menus[0]++);
        View menu = labelled("Menu du jeu"), dpad = labelled("Croix directionnelle");
        View select = labelled("SELECT"), start = labelled("START"), a = labelled("A"), b = labelled("B");
        assertEquals(View.VISIBLE, menu.getVisibility());
        assertEquals(View.GONE, labelled("L").getVisibility());
        assertEquals("At the top centre", 180f, centerX(menu), 0.5f);
        assertEquals(0, menu.getTop());
        assertTrue("Above the D-pad", menu.getBottom() < dpad.getTop());
        assertTrue("Above A", menu.getBottom() < a.getTop());
        assertTrue("Above B", menu.getBottom() < b.getTop());
        assertTrue(select.getRight() < start.getLeft());

        // The same places as on the GBA, L and R aside.
        int[] gb = {dpad.getTop(), a.getTop(), b.getTop(), select.getTop(), controls.getMeasuredHeight()};
        controls.setShoulders(true);
        apply(ControlSettings.DEFAULTS);
        assertEquals(gb[0], labelled("Croix directionnelle").getTop());
        assertEquals(gb[1], labelled("A").getTop());
        assertEquals(gb[2], labelled("B").getTop());
        assertEquals(gb[3], labelled("SELECT").getTop());
        assertEquals(gb[4], controls.getMeasuredHeight());
        assertEquals(centerY(labelled("L")), centerY(labelled("Menu du jeu")), 0.5f);
        controls.setShoulders(false);
        apply(ControlSettings.DEFAULTS);

        assertTrue(touch(MotionEvent.ACTION_DOWN, 13, centerX(menu), centerY(menu)));
        assertTrue(touch(MotionEvent.ACTION_UP, 13, centerX(menu), centerY(menu)));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, menus[0]);
        assertTrue("Menu never sends emulator buttons", changes.isEmpty());
    }

    @Test public void aNarrowGbScreenKeepsTheMenuAboveTheDpadAndA() {
        for (int width : new int[]{320, 240}) {
            open(width, false, () -> {});
            View menu = labelled("Menu du jeu");
            assertEquals(width / 2f, centerX(menu), 0.5f);
            assertEquals(0, menu.getTop());
            assertTrue(menu.getBottom() < labelled("Croix directionnelle").getTop());
            assertTrue(menu.getBottom() < labelled("A").getTop());
        }
    }

    @Test public void menuMovesWithTheConsoleAndStaysHiddenWithoutAnAction() {
        open(320, false, () -> {});
        View menu = labelled("Menu du jeu");
        assertEquals(View.VISIBLE, menu.getVisibility());
        assertEquals(0, menu.getTop());
        controls.setShoulders(true);
        apply(ControlSettings.DEFAULTS);
        assertEquals(View.VISIBLE, menu.getVisibility());
        assertEquals(centerY(labelled("L")), centerY(menu), 0.5f);
        controls.setShoulders(false);
        apply(ControlSettings.DEFAULTS);
        assertEquals(View.VISIBLE, menu.getVisibility());
        assertEquals(0, menu.getTop());
        assertTrue(menu.getBottom() < labelled("SELECT").getTop());
    }

    @Test public void anUnwiredMenuIsNotShown() {
        open(320, false);
        assertEquals(View.GONE, labelled("Menu du jeu").getVisibility());
        controls.setShoulders(true);
        assertEquals(View.GONE, labelled("Menu du jeu").getVisibility());
    }

    @Test public void changingTheSizeReleasesAHeldButton() {
        open(320, false);
        View a = labelled("A");
        touch(MotionEvent.ACTION_DOWN, 3, centerX(a), centerY(a));
        assertEquals(NativeBridge.A, current());
        controls.setSettings(ControlSettings.DEFAULTS.withScale(90));
        assertEquals(0, current());
        controls.setSettings(ControlSettings.DEFAULTS.withScale(90).withStyle(ControlSettings.STYLE_CONTRAST));
        assertEquals("A new style alone moves nothing", 1, changes.stream().filter(m -> m == 0).count());
    }

    @Test public void hapticsOnlyWhenChosenAndOnlyAsAPressStarts() {
        open(320, false);
        View a = labelled("A"), dpad = labelled("Croix directionnelle");
        touch(MotionEvent.ACTION_DOWN, 4, centerX(a), centerY(a));
        touch(MotionEvent.ACTION_UP, 4, centerX(a), centerY(a));
        assertEquals("Off by default, as in the beta", -1, shadowOf(a).lastHapticFeedbackPerformed());
        controls.setSettings(ControlSettings.DEFAULTS.withHaptics(true));
        touch(MotionEvent.ACTION_DOWN, 4, centerX(a), centerY(a));
        assertEquals(HapticFeedbackConstants.LONG_PRESS, shadowOf(a).lastHapticFeedbackPerformed());
        touch(MotionEvent.ACTION_UP, 4, centerX(a), centerY(a));
        float x = centerX(dpad), y = centerY(dpad);
        touch(MotionEvent.ACTION_DOWN, 5, x, y);
        assertEquals("The neutral hub presses nothing", -1, shadowOf(dpad).lastHapticFeedbackPerformed());
        touch(MotionEvent.ACTION_MOVE, 5, x, y - 40);
        assertEquals(HapticFeedbackConstants.LONG_PRESS, shadowOf(dpad).lastHapticFeedbackPerformed());
        touch(MotionEvent.ACTION_UP, 5, x, y - 40);
    }

    @Test public void overTheWholeStageTheControlsKeepTheirPlaceBelowAndMayMoveOverThePicture() {
        open(320, false);
        View footprint = controls.footprint();
        footprint.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals("The room below the picture", controls.getMeasuredHeight(), footprint.getMeasuredHeight());
        View a = labelled("A");
        int bottomGap = controls.getHeight() - a.getTop();
        // Over a 500-pixel stage, as in the player: at their default places, at its bottom.
        controls.getLayoutParams().height = 500;
        controls.requestLayout();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(500, controls.getHeight());
        assertEquals(500 - bottomGap, a.getTop());
        assertEquals("Transparent over the picture", 0,
                ((android.graphics.drawable.ColorDrawable) controls.getBackground()).getAlpha());
        controls.setEditing(true);
        touch(MotionEvent.ACTION_DOWN, 8, centerX(a), centerY(a));
        touch(MotionEvent.ACTION_MOVE, 8, centerX(a), centerY(a) - 1000);
        relayout();
        assertEquals("Up to the top of the stage, over the picture", 0, a.getTop());
        touch(MotionEvent.ACTION_UP, 8, centerX(a), centerY(a));
        controls.setEditing(false);
        assertTrue("Kept above its zone", controls.controlLayout().dy(1) < -(500 - bottomGap) / 2f);
        // A larger size makes the room below the picture taller.
        controls.setSettings(ControlSettings.DEFAULTS.withScale(ControlSettings.SCALE_MAX));
        footprint.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertTrue(footprint.getMeasuredHeight() > 234);
    }

    @Test public void editingDragsAControlWithoutPressingItAndKeepsItInside() {
        open(320, false);
        View a = labelled("A");
        int left = a.getLeft(), top = a.getTop();
        controls.setEditing(true);
        touch(MotionEvent.ACTION_DOWN, 8, centerX(a), centerY(a));
        touch(MotionEvent.ACTION_MOVE, 8, centerX(a) - 100, centerY(a) + 30);
        relayout();
        assertEquals(left - 100, a.getLeft());
        assertEquals(top + 30, a.getTop());
        touch(MotionEvent.ACTION_MOVE, 8, centerX(a) + 1000, centerY(a) + 1000);
        relayout();
        assertEquals("Never past the right edge", 320, a.getRight());
        assertEquals("Never under the controls", controls.getHeight(), a.getBottom());
        touch(MotionEvent.ACTION_UP, 8, centerX(a), centerY(a));
        assertTrue("A drag presses nothing", changes.isEmpty());
        ControlLayout layout = controls.controlLayout();
        assertEquals(a.getLeft() - left, layout.dx(1), 1f);
        assertEquals(a.getTop() - top, layout.dy(1), 1f);

        controls.setEditing(false);
        touch(MotionEvent.ACTION_DOWN, 9, centerX(a), centerY(a));
        assertEquals("At its new place, A presses A", NativeBridge.A, current());
        touch(MotionEvent.ACTION_UP, 9, centerX(a), centerY(a));
    }

    @Test public void aSavedLayoutPlacesTheControlsAndTheDefaultBringsThemBack() {
        open(320, false);
        View dpad = labelled("Croix directionnelle"), start = labelled("START");
        int startLeft = start.getLeft();
        controls.setControlLayout(ControlLayout.DEFAULT.with(0, 20, -10).with(4, -30, 0));
        relayout();
        assertEquals(36, dpad.getLeft());
        assertEquals("Kept inside the view", 0, dpad.getTop());
        assertEquals(startLeft - 30, start.getLeft());
        controls.setControlLayout(ControlLayout.DEFAULT);
        relayout();
        assertEquals(16, dpad.getLeft());
        assertEquals(startLeft, start.getLeft());
    }

    @Test public void accessibilityMovesAControlOnlyWhileEditing() {
        open(320, false);
        View dpad = labelled("Croix directionnelle");
        final int moveRight = 0x02000012, up = 0x02000001;
        assertTrue(hasAction(dpad, up));
        assertFalse(hasAction(dpad, moveRight));
        dpad.performAccessibilityAction(moveRight, null);
        relayout();
        assertEquals(16, dpad.getLeft());
        controls.setEditing(true);
        assertTrue(hasAction(dpad, moveRight));
        assertFalse("No D-pad press while editing", hasAction(dpad, up));
        assertTrue(dpad.performAccessibilityAction(moveRight, null));
        relayout();
        assertEquals(24, dpad.getLeft());
        assertTrue(changes.isEmpty());
    }

    @Test public void aDpadGestureMayStartInTheHubSlideDiagonallyAndLeave() {
        open(320, false);
        View dpad = labelled("Croix directionnelle");
        float x = centerX(dpad), y = centerY(dpad);
        touch(MotionEvent.ACTION_DOWN, 7, x, y);
        assertEquals(0, current());
        touch(MotionEvent.ACTION_MOVE, 7, x + 40, y - 40);
        assertEquals(NativeBridge.UP | NativeBridge.RIGHT, current());
        touch(MotionEvent.ACTION_MOVE, 7, dpad.getLeft() - 4, y);
        assertEquals(0, current());
        touch(MotionEvent.ACTION_MOVE, 7, x - 40, y);
        assertEquals(NativeBridge.LEFT, current());
        touch(MotionEvent.ACTION_UP, 7, x - 40, y);
        assertEquals(0, current());
    }

    @Test public void independentFingersCombineActionAndDiagonalThenReleaseSeparately() {
        open(320, false);
        View dpad = labelled("Croix directionnelle"), a = labelled("A");
        float dx = centerX(dpad) - 40, dy = centerY(dpad) - 40;
        touch(MotionEvent.ACTION_DOWN, 7, dx, dy);
        assertEquals(NativeBridge.UP | NativeBridge.LEFT, current());
        touch(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{7, 21}, new float[]{dx, centerX(a)}, new float[]{dy, centerY(a)});
        assertEquals(NativeBridge.UP | NativeBridge.LEFT | NativeBridge.A, current());
        touch(MotionEvent.ACTION_POINTER_UP,
                new int[]{7, 21}, new float[]{dx, centerX(a)}, new float[]{dy, centerY(a)});
        assertEquals(NativeBridge.A, current());
        touch(MotionEvent.ACTION_UP, 21, centerX(a), centerY(a));
        assertEquals(0, current());
    }

    @Test public void releasingOneOfTwoFingersOnTheSameButtonDoesNotReleaseTheOther() {
        open(320, false);
        View a = labelled("A");
        touch(MotionEvent.ACTION_DOWN, 3, centerX(a), centerY(a));
        touch(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{3, 19}, new float[]{centerX(a), centerX(a) + 5},
                new float[]{centerY(a), centerY(a)});
        assertEquals(NativeBridge.A, current());
        touch(MotionEvent.ACTION_POINTER_UP,
                new int[]{3, 19}, new float[]{centerX(a), centerX(a) + 5},
                new float[]{centerY(a), centerY(a)});
        assertEquals(NativeBridge.A, current());
        touch(MotionEvent.ACTION_UP, 19, centerX(a) + 5, centerY(a));
        assertEquals(0, current());
        assertEquals(List.of(NativeBridge.A, 0), changes);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertEquals("A touch release must not create an extra accessibility press", 0, current());
    }

    @Test public void slidingOffAnActionButtonAndCancellingNeverLeavesItHeld() {
        open(320, false);
        View a = labelled("A");
        touch(MotionEvent.ACTION_DOWN, 2, centerX(a), centerY(a));
        assertEquals(NativeBridge.A, current());
        touch(MotionEvent.ACTION_MOVE, 2, a.getLeft() - 10, centerY(a));
        assertEquals(0, current());
        touch(MotionEvent.ACTION_MOVE, 2, centerX(a), centerY(a));
        assertEquals(NativeBridge.A, current());
        touch(MotionEvent.ACTION_CANCEL, 2, centerX(a), centerY(a));
        assertEquals(0, current());
    }

    @Test public void anExternalReleaseIgnoresTheOldGestureUntilANewDown() {
        open(320, false);
        View a = labelled("A"), b = labelled("B");
        touch(MotionEvent.ACTION_DOWN, 1, centerX(a), centerY(a));
        controls.releaseAll();
        assertEquals(0, current());
        touch(MotionEvent.ACTION_MOVE, 1, centerX(a), centerY(a));
        assertEquals(0, current());
        touch(MotionEvent.ACTION_UP, 1, centerX(a), centerY(a));
        touch(MotionEvent.ACTION_DOWN, 1, centerX(b), centerY(b));
        assertEquals(NativeBridge.B, current());
        controls.onDetachedFromWindow();
        assertEquals(0, current());
    }

    @Test public void gbaShouldersHaveDistinctBitsAndDisappearWithoutHeldInputs() {
        open(320, true);
        assertEquals(320, controls.getMeasuredHeight());
        View l = labelled("L"), r = labelled("R");
        assertEquals(View.VISIBLE, l.getVisibility());
        assertTrue(l.getBottom() < labelled("Croix directionnelle").getTop());
        touch(MotionEvent.ACTION_DOWN, 5, centerX(l), centerY(l));
        touch(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{5, 8}, new float[]{centerX(l), centerX(r)}, new float[]{centerY(l), centerY(r)});
        assertEquals((1 << 10) | (1 << 11), current());
        controls.setShoulders(false);
        assertEquals(0, current());
        assertEquals(View.GONE, l.getVisibility());
        assertEquals(View.GONE, r.getVisibility());
    }

    @Test public void semanticClicksAreFiniteAndPreservePhysicalFingers() {
        open(320, false);
        View a = labelled("A"), b = labelled("B");
        AccessibilityNodeInfo node = b.createAccessibilityNodeInfo();
        assertEquals("android.widget.Button", node.getClassName());
        assertEquals("B", node.getContentDescription());
        assertTrue(node.isClickable());
        touch(MotionEvent.ACTION_DOWN, 4, centerX(a), centerY(a));
        assertTrue(b.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null));
        assertEquals(NativeBridge.A | NativeBridge.B, current());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(150));
        assertEquals(NativeBridge.A, current());
        controls.releaseAll();
        assertTrue(labelled("START").performClick());
        assertEquals(NativeBridge.START, current());
        controls.onDetachedFromWindow();
        assertEquals(0, current());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertEquals(0, current());
    }

    @Test public void theDpadExposesFourAccessibleDirectionActions() {
        open(320, false);
        View dpad = labelled("Croix directionnelle");
        AccessibilityNodeInfo node = dpad.createAccessibilityNodeInfo();
        int count = 0;
        for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
            if (action.getLabel() != null &&
                    List.of("Haut", "Bas", "Gauche", "Droite").contains(action.getLabel().toString())) {
                count++;
                if ("Haut".contentEquals(action.getLabel())) {
                    assertTrue(dpad.performAccessibilityAction(action.getId(), null));
                    assertEquals(NativeBridge.UP, current());
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(150));
                    assertEquals(0, current());
                }
            }
        }
        assertEquals(4, count);
    }

    /** Landscape, after RetroArch's touch overlays (common-overlays): the
     * D-pad and A/B large in the columns beside the picture, B lower and to
     * the left of A, L/R in the top corners, Select/Start under the
     * picture, the menu in the bottom right corner (neo-retropad's place). */
    @Test @Config(qualifiers = "en-rUS-w640dp-h360dp-land-mdpi")
    public void landscapeControlsStayInTheColumnsWithTheMenuBottomRight() {
        int[] menus = {0};
        open(640, true, () -> menus[0]++);
        View dpad = labelled("Croix directionnelle"), a = labelled("A"), b = labelled("B");
        View menu = labelled("Menu du jeu"), l = labelled("L"), r = labelled("R");
        assertEquals("Columns of 16 + 120 + 16 dp", 152f, controls.sideWidth(), 0.01f);
        assertEquals(48 + 120 + 8 + 44, controls.getMeasuredHeight());
        assertEquals(120, dpad.getWidth());
        assertEquals(60, a.getWidth());
        assertTrue("The D-pad stays in its column", dpad.getLeft() >= 16 && dpad.getRight() <= 152);
        assertTrue("A/B stay in theirs", b.getLeft() >= 640 - 152 && a.getRight() <= 640 - 16);
        assertTrue("B lower and to the left of A", b.getLeft() < a.getLeft() && b.getTop() > a.getTop());
        assertTrue("L/R in the top corners", l.getTop() < dpad.getTop() && r.getTop() < a.getTop());
        assertEquals(View.VISIBLE, menu.getVisibility());
        assertTrue("The menu in the bottom right corner", menu.getRight() == 640 - 16
                && menu.getTop() >= controls.getHeight() - GameControlsView.BOTTOM_STRIP);
        View select = labelled("SELECT"), start = labelled("START");
        assertTrue(select.getTop() >= controls.getHeight() - 44);
        assertTrue("Never between Select and Start", menu.getLeft() > start.getRight());
        assertTrue("Clear of A/B", menu.getTop() > b.getBottom() && menu.getTop() > a.getBottom());
        assertFalse("The picture's centre takes no touch", touch(MotionEvent.ACTION_DOWN, 10, 320, 50));
        assertEquals(0, current());
        touch(MotionEvent.ACTION_DOWN, 10, centerX(a), centerY(a));
        assertEquals(NativeBridge.A, current());
        touch(MotionEvent.ACTION_UP, 10, centerX(a), centerY(a));
        assertTrue(touch(MotionEvent.ACTION_DOWN, 11, centerX(menu), centerY(menu)));
        assertTrue(touch(MotionEvent.ACTION_UP, 11, centerX(menu), centerY(menu)));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, menus[0]);
    }

    /** On the player's stage the controls cover it all: L/R in its top
     * corners, the D-pad and A/B a little below the middle of the columns,
     * where neo-retropad puts them (0.556 of the height), Menu in the strip. */
    @Test @Config(qualifiers = "en-rUS-w914dp-h411dp-land-mdpi")
    public void onTheWholeStageTheClustersSitALittleBelowTheMiddle() {
        open(914, true, () -> {});
        int stage = 355;
        controls.measure(View.MeasureSpec.makeMeasureSpec(914, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(stage, View.MeasureSpec.EXACTLY));
        controls.layout(0, 0, 914, stage);
        View dpad = labelled("Croix directionnelle"), a = labelled("A"), b = labelled("B");
        View l = labelled("L"), r = labelled("R"), menu = labelled("Menu du jeu");
        assertEquals(4, l.getTop());
        assertEquals(4, r.getTop());
        float middle = (dpad.getTop() + dpad.getBottom()) / 2f / stage;
        assertTrue("D-pad centred at " + middle, middle > 0.5f && middle < 0.6f);
        float faces = (a.getTop() + b.getBottom()) / 2f / stage;
        assertEquals("A/B level with the D-pad", middle, faces, 0.02f);
        assertTrue(menu.getTop() >= stage - GameControlsView.BOTTOM_STRIP && menu.getRight() == 914 - 16);
        assertTrue("Clear of the strip", dpad.getBottom() < stage - GameControlsView.BOTTOM_STRIP);
    }

    /** A smaller size narrows the columns, so the picture can grow. */
    @Test @Config(qualifiers = "en-rUS-w640dp-h360dp-land-mdpi")
    public void landscapeColumnsFollowTheControlSize() {
        open(640, false, () -> {});
        float normal = controls.sideWidth();
        apply(ControlSettings.DEFAULTS.withScale(80));
        assertTrue(controls.sideWidth() < normal);
        assertEquals(Math.round(120 * 0.8f), labelled("Croix directionnelle").getWidth());
    }

    /** The Nintendo DS: X above, Y on the left, A on the right and B below,
     * beside the D-pad; L and R above, as on the GBA. */
    @Test public void theNintendoDsHasItsFourButtonsInADiamond() {
        open(320, false, () -> {});
        assertEquals(View.GONE, labelled("X").getVisibility());
        assertEquals(View.GONE, labelled("Écran tactile").getVisibility());
        controls.setConsole("nds");
        relayout();
        View x = labelled("X"), y = labelled("Y"), a = labelled("A"), b = labelled("B");
        View dpad = labelled("Croix directionnelle");
        assertEquals(View.VISIBLE, x.getVisibility());
        assertEquals(View.VISIBLE, labelled("L").getVisibility());
        assertEquals(View.VISIBLE, labelled("R").getVisibility());
        assertTrue(x.getBottom() <= b.getTop());
        assertTrue(y.getRight() <= a.getLeft());
        assertEquals(centerX(x), centerX(b), 1f);
        assertEquals(centerY(y), centerY(a), 1f);
        assertTrue("Clear of the D-pad", y.getLeft() > dpad.getRight());
        double apart = Math.hypot(centerX(x) - centerX(y), centerY(x) - centerY(y));
        assertTrue("Round buttons that do not touch", apart >= x.getWidth());
        touch(MotionEvent.ACTION_DOWN, 4, centerX(x), centerY(x));
        assertEquals(NativeBridge.X, current());
        touch(MotionEvent.ACTION_UP, 4, centerX(x), centerY(x));
        touch(MotionEvent.ACTION_DOWN, 5, centerX(y), centerY(y));
        assertEquals(NativeBridge.Y, current());
        touch(MotionEvent.ACTION_UP, 5, centerX(y), centerY(y));
        assertEquals(0, current());

        controls.setConsole("gba");
        relayout();
        assertEquals(View.GONE, x.getVisibility());
        assertEquals(View.VISIBLE, labelled("L").getVisibility());
        assertTrue("A and B at their places", a.getTop() < b.getTop() && a.getLeft() > b.getLeft());
    }

    @Test @Config(qualifiers = "en-rUS-w914dp-h411dp-land-mdpi")
    public void inLandscapeTheDiamondTakesTheRightColumn() {
        open(914, false, () -> {});
        controls.setConsole("nds");
        int stage = 355;
        controls.measure(View.MeasureSpec.makeMeasureSpec(914, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(stage, View.MeasureSpec.EXACTLY));
        controls.layout(0, 0, 914, stage);
        View x = labelled("X"), y = labelled("Y"), a = labelled("A"), b = labelled("B");
        View dpad = labelled("Croix directionnelle");
        int column = 914 - Math.round(controls.sideWidth());
        assertTrue(y.getLeft() >= column && a.getRight() <= 914);
        float diamond = (x.getTop() + b.getBottom()) / 2f / stage;
        float middle = (dpad.getTop() + dpad.getBottom()) / 2f / stage;
        assertEquals("Level with the D-pad", middle, diamond, 0.02f);
        assertTrue("Clear of the strip", b.getBottom() < stage - GameControlsView.BOTTOM_STRIP);
        assertTrue(x.getBottom() <= b.getTop() && y.getRight() <= a.getLeft());
    }

    /** The lower half of the picture is the DS's touch screen: a finger on it
     * is the stylus, at fractions of the whole picture, even while another
     * holds the D-pad. */
    @Test public void theLowerScreenOfThePictureTakesTheStylus() {
        List<String> stylus = new ArrayList<>();
        openDsStage(320, 568, 300, stylus);
        // The picture, 320 by 300, holds the 2:3 frame 200 wide from x = 60.
        assertFalse("The upper screen is not touched", touch(MotionEvent.ACTION_DOWN, 1, 160, 75));
        assertFalse("Nor beside the picture", touch(MotionEvent.ACTION_DOWN, 1, 30, 225));
        assertTrue(stylus.isEmpty());
        assertTrue(touch(MotionEvent.ACTION_DOWN, 1, 160, 225));
        touch(MotionEvent.ACTION_MOVE, 1, 110, 180);
        touch(MotionEvent.ACTION_MOVE, 1, 110, 40);
        touch(MotionEvent.ACTION_UP, 1, 110, 40);
        assertEquals(List.of("0.500,0.750", "0.250,0.600", "0.250,0.500", "up"), stylus);
        assertEquals("No button", 0, current());

        stylus.clear();
        // Above the L, Menu and R row, which starts 248 px down this stage.
        View dpad = labelled("Croix directionnelle");
        touch(MotionEvent.ACTION_DOWN, 2, centerX(dpad), centerY(dpad) - 40);
        assertEquals(NativeBridge.UP, current());
        touch(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{2, 3}, new float[]{centerX(dpad), 210}, new float[]{centerY(dpad) - 40, 240});
        assertEquals(List.of("0.750,0.800"), stylus);
        assertEquals(NativeBridge.UP, current());
        touch(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                new int[]{2, 3}, new float[]{centerX(dpad), 210}, new float[]{centerY(dpad) - 40, 240});
        assertEquals(List.of("0.750,0.800", "up"), stylus);
        assertEquals(NativeBridge.UP, current());
        touch(MotionEvent.ACTION_UP, 2, centerX(dpad), centerY(dpad) - 40);
        assertEquals(0, current());
    }

    @Test public void aPausedOrEditedGameLiftsTheStylus() {
        List<String> stylus = new ArrayList<>();
        openDsStage(320, 568, 300, stylus);
        touch(MotionEvent.ACTION_DOWN, 1, 160, 225);
        controls.setEnabled(false);
        assertEquals(List.of("0.500,0.750", "up"), stylus);
        assertFalse(touch(MotionEvent.ACTION_DOWN, 1, 160, 225));
        controls.setEnabled(true);
        controls.setEditing(true);
        assertFalse(touch(MotionEvent.ACTION_DOWN, 1, 160, 225));
        controls.setEditing(false);
        controls.setConsole("gba");
        assertFalse("Not a DS game", touch(MotionEvent.ACTION_DOWN, 1, 160, 225));
        assertEquals(2, stylus.size());
    }

    /** The player's stage: the picture at its top, the controls over it all. */
    private void openDsStage(int width, int height, int pictureHeight, List<String> stylus) {
        host = Robolectric.buildActivity(Activity.class).setup().visible();
        android.widget.FrameLayout stage = new android.widget.FrameLayout(host.get());
        View picture = new View(host.get());
        stage.addView(picture, new android.widget.FrameLayout.LayoutParams(width, pictureHeight));
        controls = new GameControlsView(host.get(), changes::add, () -> {});
        stage.addView(controls, new android.widget.FrameLayout.LayoutParams(-1, -1));
        controls.setConsole("nds");
        controls.setTouchPicture(picture, DsScreens.of(ConsoleSettings.NDS_TOP_BOTTOM), false);
        controls.setTouchListener((down, x, y) -> stylus.add(down
                ? String.format(java.util.Locale.ROOT, "%.3f,%.3f", x, y) : "up"));
        controls.setEnabled(true);
        host.get().setContentView(stage, new ViewGroup.LayoutParams(width, height));
        shadowOf(Looper.getMainLooper()).idle();
        stage.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        stage.layout(0, 0, width, height);
    }

    private void open(int width, boolean shoulders) {
        open(width, shoulders, null);
    }

    private void open(int width, boolean shoulders, Runnable menuAction) {
        host = Robolectric.buildActivity(Activity.class).setup().visible();
        controls = new GameControlsView(host.get(), changes::add, menuAction);
        controls.setShoulders(shoulders);
        controls.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST));
        host.get().setContentView(controls, new ViewGroup.LayoutParams(width, controls.getMeasuredHeight()));
        controls.layout(0, 0, controls.getMeasuredWidth(), controls.getMeasuredHeight());
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void relayout() {
        controls.measure(View.MeasureSpec.makeMeasureSpec(controls.getWidth(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(controls.getHeight(), View.MeasureSpec.EXACTLY));
        controls.layout(0, 0, controls.getMeasuredWidth(), controls.getMeasuredHeight());
    }

    private static boolean hasAction(View view, int id) {
        AccessibilityNodeInfo info = view.createAccessibilityNodeInfo();
        for (AccessibilityNodeInfo.AccessibilityAction action : info.getActionList())
            if (action.getId() == id) return true;
        return false;
    }

    private void apply(ControlSettings settings) {
        controls.setSettings(settings);
        int width = controls.getWidth();
        controls.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST));
        controls.layout(0, 0, controls.getMeasuredWidth(), controls.getMeasuredHeight());
    }

    private View labelled(String name) {
        for (int i = 0; i < controls.getChildCount(); i++) {
            View child = controls.getChildAt(i);
            if (name.contentEquals(child.getContentDescription())) return child;
        }
        throw new AssertionError("Missing control: " + name);
    }

    private static Bitmap render(View view) {
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        return bitmap;
    }

    private static int red(int color) { return android.graphics.Color.red(color); }
    private static int green(int color) { return android.graphics.Color.green(color); }

    private int current() { return changes.isEmpty() ? 0 : changes.get(changes.size() - 1); }
    private float centerX(View view) { return view.getLeft() + view.getWidth() / 2f; }
    private float centerY(View view) { return view.getTop() + view.getHeight() / 2f; }

    private boolean touch(int action, int id, float x, float y) {
        return touch(action, new int[]{id}, new float[]{x}, new float[]{y});
    }

    private boolean touch(int action, int[] ids, float[] x, float[] y) {
        long now = SystemClock.uptimeMillis();
        if ((action & MotionEvent.ACTION_MASK) == MotionEvent.ACTION_DOWN) downTime = now;
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[ids.length];
        MotionEvent.PointerCoords[] positions = new MotionEvent.PointerCoords[ids.length];
        for (int i = 0; i < ids.length; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = ids[i];
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            positions[i] = new MotionEvent.PointerCoords();
            positions[i].x = x[i];
            positions[i].y = y[i];
            positions[i].pressure = positions[i].size = 1;
        }
        MotionEvent event = MotionEvent.obtain(downTime, now, action, ids.length, properties, positions,
                0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try { return controls.dispatchTouchEvent(event); }
        finally { event.recycle(); }
    }
}
