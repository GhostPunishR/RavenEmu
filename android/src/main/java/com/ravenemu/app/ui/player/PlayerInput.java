package com.ravenemu.app.ui.player;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import com.ravenemu.app.bridge.NativeBridge;

/** The buttons held on the touch screen and on a controller, merged for the
 * core, and the controller whose motor and sensors stand in for the cartridge's. */
final class PlayerInput {
    private final PlayerActivity activity;
    /** The touch stick, which wins over the controller's while it is tilted. */
    private float touchStickX, touchStickY;

    PlayerInput(PlayerActivity activity) {
        this.activity = activity;
    }

    void setTouchButtons(int mask) {
        if (activity.disposed.get() || activity.gamePaused) return;
        // Played on the screen: the phone rumbles and moves again.
        if (mask != 0) controllerUsed(null);
        activity.touchButtons = mask;
        publish();
    }

    /** The Nintendo 64's stick on the screen. */
    void setTouchStick(float x, float y) {
        if (activity.disposed.get() || activity.gamePaused) return;
        if (x != 0f || y != 0f) controllerUsed(null);
        touchStickX = x;
        touchStickY = y;
        publish();
    }

    /** Every button and stick held, to the core. */
    private void publish() {
        GamepadMapper gamepad = activity.gamepad;
        NativeBridge.setButtons(gamepad.mask() | activity.touchButtons);
        boolean touch = touchStickX != 0f || touchStickY != 0f;
        NativeBridge.setSticks(touch ? touchStickX : gamepad.leftX, touch ? touchStickY : gamepad.leftY,
                gamepad.rightX, gamepad.rightY);
    }

    /** The Nintendo DS's touch screen, as the touch buttons; a lift always
     * reaches the core, paused or not. */
    void setTouch(boolean down, float x, float y) {
        if (activity.disposed.get() || (down && activity.gamePaused)) return;
        if (down) controllerUsed(null);
        NativeBridge.setTouch(down, x, y);
    }

    void releaseInput() {
        activity.gamepad.reset();
        activity.touchButtons = 0;
        touchStickX = touchStickY = 0f;
        if (activity.gameControls != null) activity.gameControls.releaseAll();
        if (activity.skinView != null) activity.skinView.releaseAll();
        NativeBridge.clearButtons();
    }

    /** The last input played with, UI thread: a controller with a motor
     * rumbles, one with motion sensors moves the cartridge's (Android 12 and
     * later); the touch screen gives both back to the phone. */
    void controllerUsed(InputDevice device) {
        int id = device != null ? device.getId() : -1;
        if (id == activity.controllerId) return;
        activity.controllerId = id;
        activity.rumble.setController(CartridgeRumble.motor(device));
        activity.motion.use(device, activity.sensorsWanted);
    }

    /** A controller key, while the game runs: the buttons it holds reach the core. */
    boolean gamepadKey(int keyCode, KeyEvent event) {
        if (activity.gamePaused) return false;
        if (!activity.gamepad.handles(keyCode)) return fastForwardKey(keyCode, event);
        controllerUsed(event.getDevice());
        if (activity.gamepad.key(keyCode, event.getAction(), event.getRepeatCount())) publish();
        return true;
    }

    /** As in the beta, the right stick's click, where the console leaves it
     * free: the Nintendo 64 uses it. */
    private boolean fastForwardKey(int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_BUTTON_THUMBR) return false;
        return event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() > 0
                || activity.speedPart.toggle();
    }

    /** A controller's sticks and triggers, and its D-pad when it comes as hat
     * axes, as on many Bluetooth controllers, while the game runs. */
    boolean gamepadMotion(MotionEvent event) {
        if (activity.gamePaused || !event.isFromSource(InputDevice.SOURCE_JOYSTICK)
                || event.getAction() != MotionEvent.ACTION_MOVE) return false;
        controllerUsed(event.getDevice());
        activity.gamepad.axes(event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y),
                event.getAxisValue(MotionEvent.AXIS_X), event.getAxisValue(MotionEvent.AXIS_Y));
        // One trigger has two names, by the controller.
        activity.gamepad.secondAxes(event.getAxisValue(MotionEvent.AXIS_Z), event.getAxisValue(MotionEvent.AXIS_RZ),
                Math.max(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE)),
                Math.max(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS)));
        publish();
        return true;
    }

    /** A controller switched off sends no last motion: its stick or hat would
     * stay held. The touch keeps its own. */
    void controllerRemoved(int deviceId) {
        activity.gamepad.reset();
        publish();
        if (deviceId == activity.controllerId) controllerUsed(null);
    }
}
