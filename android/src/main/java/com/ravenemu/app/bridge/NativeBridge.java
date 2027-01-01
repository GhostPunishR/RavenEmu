package com.ravenemu.app.bridge;


/** JNI API of the experimental C frontend. setButtons, clearButtons and setTouch are
 * atomic UI inputs; core calls are serialized with the GL/emulation thread,
 * including lifecycle cleanup after the GL thread has paused. */
public final class NativeBridge {
    static {
        System.loadLibrary("raven_android");
    }

    // These bit indices match Libretro RETRO_DEVICE_ID_JOYPAD_*.
    public static final int B = 1 << 0;
    public static final int Y = 1 << 1;
    public static final int SELECT = 1 << 2;
    public static final int START = 1 << 3;
    public static final int UP = 1 << 4;
    public static final int DOWN = 1 << 5;
    public static final int LEFT = 1 << 6;
    public static final int RIGHT = 1 << 7;
    public static final int A = 1 << 8;
    public static final int X = 1 << 9;
    public static final int L = 1 << 10;
    public static final int R = 1 << 11;
    /** The Nintendo DS core: closes or opens the lid at each press; the Nintendo 64's Z. */
    public static final int L2 = 1 << 12;
    public static final int R2 = 1 << 13;
    public static final int L3 = 1 << 14;
    public static final int R3 = 1 << 15;

    private NativeBridge() {}

    public static native void initGl();

    /** Return null on success, otherwise an error suitable for display.
     * coreOptions: alternating Libretro option keys and values, applied before
     * the game loads; those the core does not offer are skipped. */
    public static native String openRom(String nativeLibraryDirectory, String filesDirectory,
                                 String system, byte[] data, String filename, String[] coreOptions);
    /** As openRom, the game read by the native side from `romFile` without a
     * copy in Java: a Nintendo DS game, up to 512 MiB, or a Nintendo 64 one.
     * The caller has checked the file's digest. */
    public static native String openRomFile(String nativeLibraryDirectory, String filesDirectory,
                                            String system, String romFile, String filename,
                                            String[] coreOptions);
    /** Two games joined by the core's link cable (RavenCore's two players), as
     * openRom: null on success. Player 1 shows first; see setLinkFocus. */
    public static native String openLinked(String nativeLibraryDirectory, String filesDirectory,
                                           String system, byte[] first, String firstName,
                                           byte[] second, String secondName, String[] coreOptions);
    /** 1 for a game alone, 2 for linked games, 0 without a game. */
    public static native int players();
    /** GL thread: linked games, the player shown, played and given the motor
     * and the sensors (0 or 1); the other keeps running. */
    public static native void setLinkFocus(int player);
    /** GL thread: change core options during the game (alternating keys and
     * values); the core takes them at its next frame. */
    public static native void setCoreOptions(String[] coreOptions);

    /** GL thread: one core frame every n display refreshes when the display
     * divides the core rate (the sound follows), otherwise native monotonic
     * pacing at the core's FPS; bounded catch-up. Also reopens a lost audio
     * device. Returns the number of core frames actually executed: 0 to 3, up to
     * four times as many in fast forward. */
    public static native int drawFrame(int surfaceWidth, int surfaceHeight, boolean allowAdvance);
    /** GL thread: the display's refresh rate, on start and whenever it changes. */
    public static native void setDisplayRate(float hertz);
    /** GL thread: the game alone runs up to four times faster, as far as the
     * phone can, its sound played in pieces at their own pitch and without
     * preemptive frames. Off for each game that opens; ignored without one and
     * for linked games. */
    public static native void setFastForward(boolean enabled);
    /** GL thread: preemptive frames, 0 (off) to 3; the player lowers them for a
     * game the phone cannot replay in time, and says so through takeMessage. */
    public static native void setPreemptiveFrames(int frames);
    /** GL thread: the console's reset, RetroAchievements restarting with it;
     * false without a game. */
    public static native boolean resetGame();
    /** GL thread: the game's cheats replaced by `codes`, each on, in order
     * (none, an empty array). The index of the first code the core refused,
     * cheatRefusal() telling why; -1 when all were taken; -2 without a game or
     * a core that takes cheats. */
    public static native int setCheats(String[] codes);
    /** GL thread, after setCheats: the core's reason for the refused code, or null. */
    public static native String cheatRefusal();
    /** GL thread: Display.getRotation(), so the tilt follows the screen as shown. */
    public static native void setDisplayRotation(int rotation);
    /** GL thread, before a frame: the accelerometer (kinds bit 1) and the
     * gyroscope (bit 2) of the controller played with, in place of the
     * phone's; 0 gives them back to the phone. */
    public static native void feedControllerMotion(int kinds, float ax, float ay, float az,
                                                   float gx, float gy, float gz);
    /** GL thread, after drawFrame: the cartridge's motor runs; never while paused. */
    public static native boolean rumbling();
    /** GL thread: the open game's frame rate, 0 without one. */
    public static native double frameRate();
    /** GL thread: the core's latest message to show (a missing BIOS, a refused
     * cheat...), once; null without a new one. */
    public static native String takeMessage();
    /** Current combined joypad mask. Brief presses survive until one core frame. */
    public static native void setButtons(int buttons);
    /** Pause/menu/focus loss: release held buttons and discard pending presses,
     * the touch screen's too. */
    public static native void clearButtons();
    /** The analog sticks, -1 to 1 from left to right and from top to bottom:
     * the Nintendo 64's is the left one, its C buttons follow the right one.
     * Held until the next call; clearButtons centres them. */
    public static native void setSticks(float leftX, float leftY, float rightX, float rightY);
    /** The touch screen (a Nintendo DS game's): a finger down or moving at a
     * fraction of the picture from its left and top edges, or lifted. A tap
     * shorter than a frame still reaches the game. */
    public static native void setTouch(boolean down, float x, float y);
    /** GL thread: pause emulation and audio together, without drawing a menu. */
    public static native void setPaused(boolean paused);
    /** GL owner: output preferences, independent of the lifecycle pause gate.
     * screenEffect: 0 none, 1 sharp pixels, 2 LCD grid. resampler: 0 linear,
     * 1 windowed sinc. */
    public static native void setPlaybackOptions(boolean audioEnabled, int audioVolume,
                                          boolean integerScale, int brightness, int contrast,
                                          int screenEffect, int resampler);
    /** Pinned core revision + Libretro core identity, for private state slots. */
    public static native String stateCompatibility();
    public static native byte[] saveBattery();
    public static native boolean restoreBattery(byte[] battery);
    /** Linked games: each player's battery SRAM (player 0 or 1). */
    public static native byte[] savePlayerBattery(int player);
    public static native boolean restorePlayerBattery(int player, byte[] battery);
    public static native byte[] saveState();
    /** GL thread: bounded width/height/ARGB copy, or null without a fresh frame. */
    public static native int[] capturePreview();
    /** GL thread: the whole picture shown, as the game drew it: width, height,
     * then its opaque ARGB pixels; null before the first one. */
    public static native int[] capturePicture();
    public static native boolean restoreState(byte[] state);
    public static native void setAudioEnabled(boolean enabled);
    public static native void closeRom();
}
