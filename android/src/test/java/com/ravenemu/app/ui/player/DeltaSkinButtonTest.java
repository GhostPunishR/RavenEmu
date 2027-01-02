package com.ravenemu.app.ui.player;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.data.skins.DeltaSkin;
import com.ravenemu.app.data.skins.DeltaSkinException;
import com.ravenemu.app.data.skins.DeltaSkinFixtures;
import com.ravenemu.app.data.skins.DeltaSkins;
import com.ravenemu.app.settings.PlaybackSettings;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

/** L and R of a DS skin across the lower screen's bottom edge, 463 to 492 of
 * the skin's 693 for a screen that ends at 480: whole, and pressed, over it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w320dp-h693dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class DeltaSkinButtonTest {
    private static final int WHITE = 0xFFFFFFFF, PURPLE = 0xFF320C79, GAME = 0xFF204060;

    @Test public void lIsDrawnOverTheLowerScreenAndTakesItsFinger() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication();
        File work = new File(app.getCacheDir(), "skin-work");
        assertTrue(work.isDirectory() || work.mkdirs());
        DeltaSkinFixtures.installDsEdge(DeltaSkins.root(app), work, "DS");
        app.getSharedPreferences(PlaybackSettings.PREFERENCES, 0).edit()
                .putString("skins.selected.nds", DeltaSkinFixtures.DS_IDENTIFIER).commit();
        DeltaSkinView.Renderer previous = DeltaSkinView.renderer;
        DeltaSkinView.renderer = (pdf, sha, kind, w, h) -> whitePageWithL(w, h);
        List<String> events = new ArrayList<>();
        try {
            Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
            DeltaSkinView skin = new DeltaSkinView(activity, recorder(events));
            activity.setContentView(skin, new FrameLayout.LayoutParams(320, 693));
            skin.setConfiguration(new DeltaSkins(app).configuration(DeltaSkin.Console.NDS), false);
            for (int i = 0; i < 3; i++) {
                shadowOf(Looper.getMainLooper()).idle();
                DeltaSkinView.RENDER.submit(() -> {}).get(5, TimeUnit.SECONDS);
            }
            shadowOf(Looper.getMainLooper()).idle();
            assertTrue(skin.ready());

            Bitmap shown = Bitmap.createBitmap(320, 693, Bitmap.Config.ARGB_8888);
            shown.eraseColor(GAME);
            skin.draw(new Canvas(shown));
            assertEquals("L over the lower screen", PURPLE, shown.getPixel(40, 470));
            assertEquals("Without the page's white around it", GAME, shown.getPixel(0, 470));
            assertNotEquals("but with its own soft edge", GAME, shown.getPixel(2, 470));
            assertEquals("The game beside it", GAME, shown.getPixel(160, 470));
            assertEquals("The game above it", GAME, shown.getPixel(40, 455));
            for (int x = 0; x < 97; x++) for (int y = 455; y < 480; y++)
                assertTrue("The page's light left at " + x + ", " + y, green(shown.getPixel(x, y)) <= green(GAME));
            assertEquals("L below the screen", PURPLE, shown.getPixel(40, 485));
            assertEquals("The page below the screen", WHITE, shown.getPixel(160, 485));

            events.clear();
            touch(skin, MotionEvent.ACTION_DOWN, 40, 470);
            assertEquals(List.of("buttons " + NativeBridge.L), events);
            touch(skin, MotionEvent.ACTION_UP, 40, 470);
            events.clear();
            touch(skin, MotionEvent.ACTION_DOWN, 160, 470);
            assertEquals("Between L and R, the stylus", 1, events.size());
            assertTrue(events.get(0), events.get(0).startsWith("stylus true"));
        } finally {
            DeltaSkinView.renderer = previous;
        }
    }

    private static int green(int pixel) { return pixel >> 8 & 0xFF; }

    /** White but for L, one pixel inside its frame (0, 463, 97 × 29) on the
     * sides, and whose soft edge goes one pixel out of that frame above. */
    private static Bitmap whitePageWithL(int width, int height) {
        Bitmap page = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        page.eraseColor(WHITE);
        int[] soft = {0xFFCDCDCD, 0xFF7B7B7B, 0xFF303030};
        for (int y = 462; y < 492; y++) for (int x = 1; x < 96; x++) {
            int into = Math.min(y - 462, Math.min(x - 1, 95 - x));
            page.setPixel(x, y, into < soft.length ? soft[into] : PURPLE);
        }
        return page;
    }

    private static DeltaSkinView.Listener recorder(List<String> events) {
        return new DeltaSkinView.Listener() {
            @Override public void onButtons(int mask) { events.add("buttons " + mask); }
            @Override public void onMenu() { events.add("menu"); }
            @Override public void onTouch(boolean down, float x, float y) { events.add("stylus " + down); }
            @Override public void onStick(float x, float y) { events.add("stick"); }
            @Override public void onReady(DeltaSkinLayout layout) {}
            @Override public void onError(DeltaSkinException.Code code) { events.add("error " + code); }
        };
    }

    private static void touch(DeltaSkinView skin, int action, float x, float y) {
        long now = android.os.SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
        try { skin.dispatchTouchEvent(event); } finally { event.recycle(); }
    }
}
