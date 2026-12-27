package com.ravenemu.app.ui.player;
import com.ravenemu.app.bridge.NativeBridge;

import android.util.SparseIntArray;
import android.view.KeyEvent;
import java.util.HashSet;
import java.util.Set;

/** Physical controllers (Bluetooth or USB) and keyboards, as the beta's
 * GamepadMapper: Android key codes and axes to console buttons. The D-pad
 * also arrives as hat axes on many controllers, and the left stick drives it
 * too, past half its travel. The Nintendo 64 has a stick of its own: there both
 * sticks stay analog, and the buttons go by their place, as RavenN64 reads the
 * RetroPad (its A below, its B on the left, the C buttons on the others and on
 * the right stick, Z on the left trigger). Plain values in, a button mask and
 * tilts out: no Android event, so it runs in unit tests. UI thread only. */
final class GamepadMapper {
    /** Past half the travel, as RetroArch's analog-to-digital default. */
    static final float AXIS_THRESHOLD = 0.5f;
    /** A stick's play around its centre, of its travel. */
    private static final float DEAD_ZONE = 0.1f;
    private static final SparseIntArray KEYS = new SparseIntArray(), N64_KEYS = new SparseIntArray();
    static {
        KEYS.put(KeyEvent.KEYCODE_DPAD_UP, NativeBridge.UP);
        KEYS.put(KeyEvent.KEYCODE_DPAD_DOWN, NativeBridge.DOWN);
        KEYS.put(KeyEvent.KEYCODE_DPAD_LEFT, NativeBridge.LEFT);
        KEYS.put(KeyEvent.KEYCODE_DPAD_RIGHT, NativeBridge.RIGHT);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_A, NativeBridge.A);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_B, NativeBridge.B);
        // The Nintendo DS's; the Game Boy family ignores them.
        KEYS.put(KeyEvent.KEYCODE_BUTTON_X, NativeBridge.X);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_Y, NativeBridge.Y);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_START, NativeBridge.START);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_SELECT, NativeBridge.SELECT);
        // Shoulders and triggers both reach L/R (GBA, DS); a GB game ignores them.
        KEYS.put(KeyEvent.KEYCODE_BUTTON_L1, NativeBridge.L);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_R1, NativeBridge.R);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_L2, NativeBridge.L);
        KEYS.put(KeyEvent.KEYCODE_BUTTON_R2, NativeBridge.R);
        for (int i = 0; i < KEYS.size(); i++) N64_KEYS.put(KEYS.keyAt(i), KEYS.valueAt(i));
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_A, NativeBridge.B);
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_B, NativeBridge.A);
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_X, NativeBridge.Y);
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_Y, NativeBridge.X);
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_L2, NativeBridge.L2);
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_R2, NativeBridge.R2);
        // The GameShark's own button, and the words said to a VRU without a microphone.
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_THUMBL, NativeBridge.L3);
        N64_KEYS.put(KeyEvent.KEYCODE_BUTTON_THUMBR, NativeBridge.R3);
    }

    private final Set<Integer> held = new HashSet<>();
    private SparseIntArray keys = KEYS;
    private int axisX, axisY, triggers;
    /** -1 to 1 from left to right and from top to bottom; centred but on the N64. */
    float leftX, leftY, rightX, rightY;

    /** The open game's console; nothing stays held across the change. */
    void setConsole(String system) {
        reset();
        keys = "n64".equals(system) ? N64_KEYS : KEYS;
    }

    /** True when keyCode is a console button, whatever the event does. */
    boolean handles(int keyCode) { return keys.indexOfKey(keyCode) >= 0; }

    /** Records a key event; false for an unmapped key or a key repeat. */
    boolean key(int keyCode, int action, int repeatCount) {
        if (!handles(keyCode)) return false;
        if (action == KeyEvent.ACTION_DOWN && repeatCount == 0) return held.add(keyCode);
        if (action == KeyEvent.ACTION_UP) return held.remove(keyCode);
        return false;
    }

    /** One joystick motion: the hat (a D-pad reported as axes) wins over the stick. */
    void axes(float hatX, float hatY, float stickX, float stickY) {
        boolean analog = keys == N64_KEYS;
        axisX = direction(hatX, analog ? 0f : stickX);
        axisY = direction(hatY, analog ? 0f : stickY);
        float gain = analog ? stickGain(stickX, stickY) : 0f;
        leftX = stickX * gain;
        leftY = stickY * gain;
    }

    /** The same motion's right stick and triggers, from 0 to 1, which many
     * controllers report as axes alone; the Nintendo 64 uses them. */
    void secondAxes(float stickX, float stickY, float leftTrigger, float rightTrigger) {
        if (keys != N64_KEYS) return;
        float gain = stickGain(stickX, stickY);
        rightX = stickX * gain;
        rightY = stickY * gain;
        triggers = (leftTrigger > AXIS_THRESHOLD ? NativeBridge.L2 : 0)
                | (rightTrigger > AXIS_THRESHOLD ? NativeBridge.R2 : 0);
    }

    /** What multiplies a stick's two axes: nothing within its play, then a tilt
     * that grows from none to full at the edge of the circle, never beyond. */
    static float stickGain(float x, float y) {
        float length = (float) Math.hypot(x, y);
        if (!(length > DEAD_ZONE)) return 0f;
        return Math.min(1f, (length - DEAD_ZONE) / (1f - DEAD_ZONE)) / length;
    }

    /** The buttons held through keys and axes together. */
    int mask() {
        int mask = triggers;
        for (int key : held) mask |= keys.get(key);
        if (axisX < 0) mask |= NativeBridge.LEFT;
        if (axisX > 0) mask |= NativeBridge.RIGHT;
        if (axisY < 0) mask |= NativeBridge.UP;
        if (axisY > 0) mask |= NativeBridge.DOWN;
        return mask;
    }

    /** Forget everything, once the session released every button. */
    void reset() {
        held.clear();
        axisX = axisY = triggers = 0;
        leftX = leftY = rightX = rightY = 0f;
    }

    private static int direction(float hat, float stick) {
        float value = hat != 0f ? hat : stick;
        return value < -AXIS_THRESHOLD ? -1 : value > AXIS_THRESHOLD ? 1 : 0;
    }
}
