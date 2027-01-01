package com.ravenemu.app.ui.player;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.ravenemu.app.settings.ConsoleSettings;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** The Nintendo DS's touch screen, found wherever each layout of the settings
 * puts it in the picture, and nowhere else. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "en-rUS-w512dp-h384dp-mdpi")
public final class TouchScreenLayoutsTest {
    private final List<String> stylus = new ArrayList<>();
    private GameControlsView controls;
    private View picture;

    /** The picture fills 512 by 192 for two screens side by side. */
    @Test public void sideBySideTheRightHalfIsTheTouchScreen() {
        show(ConsoleSettings.NDS_LEFT_RIGHT, 512, 192);
        tap(128, 20);
        assertEquals("The upper screen takes no stylus", List.of(), stylus);
        drag(384, 96, 100, 96);
        assertEquals("Kept on the left edge of its screen", List.of("0.750,0.500", "0.500,0.500", "up"), stylus);
    }

    @Test public void theLowerScreenOnTopKeepsTheStylusOutOfTheOther() {
        show(ConsoleSettings.NDS_BOTTOM_TOP, 256, 384);
        tap(128, 288);
        assertEquals(List.of(), stylus);
        drag(128, 20, 128, 380);
        assertEquals("up", stylus.get(2));
        float y = Float.parseFloat(stylus.get(1).split(",")[1]);
        assertTrue("Its last line, not the other screen's first: " + y, y < .5f && y * 384 > 191);
    }

    @Test public void aScreenAloneTakesTheStylusOnlyIfItIsTheLowerOne() {
        show(ConsoleSettings.NDS_BOTTOM_ONLY, 256, 192);
        tap(64, 48);
        assertEquals(List.of("0.250,0.250", "up"), stylus);
        stylus.clear();
        controls.setTouchPicture(picture, DsScreens.of(ConsoleSettings.NDS_TOP_ONLY), false);
        tap(64, 48);
        assertEquals(List.of(), stylus);
    }

    @Test public void aLayoutChangedUnderTheFingerLiftsTheStylus() {
        show(ConsoleSettings.NDS_BOTTOM_ONLY, 256, 192);
        touch(MotionEvent.ACTION_DOWN, 64, 48);
        controls.setTouchPicture(picture, DsScreens.of(ConsoleSettings.NDS_LEFT_RIGHT), false);
        touch(MotionEvent.ACTION_MOVE, 70, 48);
        assertEquals(List.of("0.250,0.250", "up"), stylus);
    }

    private void show(int layout, int width, int height) {
        Activity host = Robolectric.buildActivity(Activity.class).setup().visible().get();
        FrameLayout stage = new FrameLayout(host);
        picture = new View(host);
        stage.addView(picture, new FrameLayout.LayoutParams(width, height));
        controls = new GameControlsView(host, mask -> {}, null);
        stage.addView(controls, new FrameLayout.LayoutParams(-1, -1));
        controls.setConsole("nds");
        // Only the screen here: no button over it takes the finger.
        for (int i = 0; i < controls.getChildCount(); i++) {
            View child = controls.getChildAt(i);
            if (!(child instanceof TouchScreenView)) child.setVisibility(View.GONE);
        }
        controls.setTouchPicture(picture, DsScreens.of(layout), false);
        controls.setTouchListener((down, x, y) -> stylus.add(down
                ? String.format(java.util.Locale.ROOT, "%.3f,%.3f", x, y) : "up"));
        controls.setEnabled(true);
        host.setContentView(stage, new ViewGroup.LayoutParams(512, 384));
        stage.measure(View.MeasureSpec.makeMeasureSpec(512, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(384, View.MeasureSpec.EXACTLY));
        stage.layout(0, 0, 512, 384);
    }

    private void tap(float x, float y) {
        touch(MotionEvent.ACTION_DOWN, x, y);
        touch(MotionEvent.ACTION_UP, x, y);
    }

    private void drag(float x, float y, float toX, float toY) {
        touch(MotionEvent.ACTION_DOWN, x, y);
        touch(MotionEvent.ACTION_MOVE, toX, toY);
        touch(MotionEvent.ACTION_UP, toX, toY);
    }

    private void touch(int action, float x, float y) {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
        try { controls.dispatchTouchEvent(event); } finally { event.recycle(); }
    }
}
