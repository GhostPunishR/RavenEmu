package com.ravenemu.app.ui.player;

import android.opengl.GLSurfaceView;
import java.util.ArrayDeque;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowGLSurfaceView;

/** The GL thread of the player's tests: queued events run when a test drains them. */
@Implements(value = GLSurfaceView.class)
public class QueuedGl extends ShadowGLSurfaceView {
    private final ArrayDeque<Runnable> events = new ArrayDeque<>();
    static boolean executing;
    @Implementation protected void setRenderer(GLSurfaceView.Renderer renderer) {}
    @Implementation protected void setRenderMode(int mode) {}
    @Implementation protected void queueEvent(Runnable event) { synchronized(events) { events.add(event); } }
    @Implementation protected void onPause() {}
    @Implementation protected void onResume() {}
    int pending() { synchronized(events) { return events.size(); } }
    void drain() {
        while (true) {
            Runnable event;
            synchronized(events) { event = events.poll(); }
            if (event == null) return;
            executing = true;
            try { event.run(); } finally { executing = false; }
        }
    }
}
