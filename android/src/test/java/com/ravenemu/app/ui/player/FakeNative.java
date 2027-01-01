package com.ravenemu.app.ui.player;

import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.settings.PlaybackSettings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import static org.junit.Assert.*;

/** The native side of the player's tests: the core's calls, recorded and answered. */
@Implements(value = NativeBridge.class, isInAndroidSdk = false)
public final class FakeNative {
    static final String COMPATIBILITY = "RavenCore-test-pinned|gb|1";

    private FakeNative() {}

    static byte[] state, battery;
    static int[] preview, picture;
    static final List<byte[]> restoreAttempts = new ArrayList<>(), restoredBatteries = new ArrayList<>();
    static int opens, failRestores;
    static boolean closed, paused, lastAdvance;
    static int framesToAdvance, draws, batteryReads;
    /** Each list of codes given to the core; a code starting with BAD is refused. */
    static final List<String[]> cheatCalls = new ArrayList<>();
    static String cheatRefusal;
    /** The core's SRAM size, as the bridge checks it; -1 takes any size. */
    static int sramSize = -1;
    static int settingsApplies;
    static PlaybackSettings appliedSettings;
    static int appliedEffect = -1, appliedResampler = -1;
    static String[] openOptions, liveOptions;
    static String openCore;
    /** A Nintendo DS or Nintendo 64 game: the file the core read; the stylus as last set. */
    static String openFile;
    static final List<String> touches = new ArrayList<>();
    static float displayRate;
    static double fps;
    static String message;
    static int buttons, rotation, preemptive;
    /** The sticks as last held: left x, y, right x, y. */
    static float[] sticks = new float[4];
    static boolean rumbling;
    static int resets;
    static boolean fastForward;
    /** Linked games: the titles given, each player's SRAM, the player shown. */
    static boolean linked;
    static String[] linkedTitles;
    static byte[][] playerBatteries = new byte[2][];
    static final List<String> restoredPlayers = new ArrayList<>();
    static int linkFocus;
    static void reset() {
        resets = 0;
        fastForward = false;
        linked = false;
        linkedTitles = null;
        playerBatteries = new byte[2][];
        restoredPlayers.clear();
        linkFocus = -1;
        state = new byte[]{1, 2}; battery = new byte[]{3, 4};
        preview = new int[]{2, 1, 0xffff0000, 0xff00ff00};
        picture = null;
        restoreAttempts.clear(); restoredBatteries.clear();
        opens = failRestores = 0; closed = lastAdvance = false; paused = true;
        framesToAdvance = 1; draws = batteryReads = 0;
        sramSize = -1;
        cheatCalls.clear(); cheatRefusal = null;
        settingsApplies = 0; appliedSettings = null; appliedEffect = -1; appliedResampler = -1;
        openOptions = liveOptions = null;
        openCore = null;
        openFile = null;
        touches.clear();
        displayRate = 0f;
        fps = 59.727500569606;
        message = null;
        buttons = 0;
        sticks = new float[4];
        rotation = -1;
        preemptive = -1;
        rumbling = false;
        motionKinds = motionFeeds = 0;
        motion = new float[6];
    }
    private static void requireGl() { assertTrue("Core operation must use the queued GL boundary", QueuedGl.executing); }
    @Implementation protected static void __staticInitializer__() {}
    @Implementation protected static void initGl() {}
    @Implementation protected static String openRom(String nativeDir, String filesDir, String system, byte[] rom,
                                                    String title, String[] coreOptions) {
        requireGl(); opens++; closed = false; linked = false; fastForward = false; state = new byte[]{1, 2};
        if (sramSize < 0) battery = new byte[]{0};
        else if (sramSize == 0) battery = null;
        else { battery = new byte[sramSize]; Arrays.fill(battery, (byte)0x7f); }
        openCore = system; openOptions = coreOptions.clone(); return null;
    }
    /** A DS game read from its file; its SRAM, 1 MiB in RavenCore, as openRom's. */
    @Implementation protected static String openRomFile(String nativeDir, String filesDir, String system,
                                                        String romFile, String title, String[] coreOptions) {
        String failure = openRom(nativeDir, filesDir, system, new byte[0], title, coreOptions);
        openFile = romFile;
        return failure;
    }
    @Implementation protected static void setTouch(boolean down, float x, float y) {
        touches.add(down ? String.format(java.util.Locale.ROOT, "%.3f,%.3f", x, y) : "up");
    }
    /** RavenCore's link subsystem: two players, each with a 2-byte SRAM. */
    @Implementation protected static String openLinked(String nativeDir, String filesDir, String system,
            byte[] first, String firstName, byte[] second, String secondName, String[] coreOptions) {
        requireGl(); opens++; closed = false; linked = true;
        openCore = system; openOptions = coreOptions.clone();
        linkedTitles = new String[]{firstName, secondName};
        playerBatteries = new byte[][]{{0x11, 0x11}, {0x22, 0x22}};
        return null;
    }
    @Implementation protected static int players() { return closed ? 0 : linked ? 2 : 1; }
    @Implementation protected static void setLinkFocus(int player) { requireGl(); linkFocus = player; }
    @Implementation protected static byte[] savePlayerBattery(int player) {
        return closed || !linked || playerBatteries[player] == null ? null : playerBatteries[player].clone();
    }
    @Implementation protected static boolean restorePlayerBattery(int player, byte[] value) {
        requireGl();
        if (!linked || value.length != 2) return false;
        restoredPlayers.add(player + ":" + Arrays.toString(value));
        playerBatteries[player] = value.clone();
        return true;
    }
    @Implementation protected static void setDisplayRate(float hertz) { requireGl(); displayRate = hertz; }
    @Implementation protected static void setDisplayRotation(int value) { requireGl(); rotation = value; }
    /** The controller's motion sensors, as last fed before a frame. */
    static int motionKinds, motionFeeds;
    static float[] motion = new float[6];
    @Implementation protected static void feedControllerMotion(int kinds, float ax, float ay, float az,
                                                              float gx, float gy, float gz) {
        motionKinds = kinds;
        motionFeeds++;
        motion = new float[]{ax, ay, az, gx, gy, gz};
    }
    @Implementation protected static void setFastForward(boolean enabled) {
        requireGl(); fastForward = enabled && !closed && !linked;
    }
    @Implementation protected static void setPreemptiveFrames(int frames) { requireGl(); preemptive = frames; }
    /** As the bridge: a paused or closed game never vibrates. */
    @Implementation protected static boolean rumbling() { return rumbling && !paused && !closed; }
    @Implementation protected static String takeMessage() {
        String taken = message; message = null; return taken;
    }
    @Implementation protected static double frameRate() { requireGl(); return closed ? 0.0 : fps; }
    @Implementation protected static void setCoreOptions(String[] coreOptions) {
        requireGl(); liveOptions = coreOptions.clone();
    }
    @Implementation protected static String stateCompatibility() { requireGl(); return COMPATIBILITY; }
    @Implementation protected static byte[] saveState() { requireGl(); return state.clone(); }
    @Implementation protected static int[] capturePreview() {
        requireGl(); return preview == null ? null : preview.clone();
    }
    @Implementation protected static int[] capturePicture() {
        requireGl(); return picture == null ? null : picture.clone();
    }
    @Implementation protected static byte[] saveBattery() {
        batteryReads++; return closed || battery == null ? null : battery.clone();
    }
    @Implementation protected static boolean restoreBattery(byte[] value) {
        requireGl();
        if (sramSize >= 0 && value.length != sramSize) return false;
        restoredBatteries.add(value.clone()); battery = value.clone(); return true;
    }
    /** As RavenCore through the frontend: the first refused code and its reason. */
    @Implementation protected static int setCheats(String[] codes) {
        requireGl();
        cheatCalls.add(codes.clone());
        cheatRefusal = null;
        if (closed) return -2;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].startsWith("BAD")) {
                cheatRefusal = "RavenGBC : code de triche " + (i + 1) + " refusé (code illisible)";
                return i;
            }
        }
        return -1;
    }
    @Implementation protected static String cheatRefusal() { requireGl(); return cheatRefusal; }
    @Implementation protected static boolean restoreState(byte[] value) {
        requireGl(); restoreAttempts.add(value.clone());
        if (failRestores > 0) { failRestores--; state = new byte[]{127}; return false; }
        state = value.clone(); return true;
    }
    @Implementation protected static void setPaused(boolean value) { requireGl(); paused = value; }
    @Implementation protected static void setPlaybackOptions(boolean audioEnabled, int volume,
            boolean integerScale, int brightness, int contrast, int screenEffect, int resampler) {
        appliedResampler = resampler;
        requireGl(); settingsApplies++;
        appliedSettings = new PlaybackSettings(audioEnabled, volume, integerScale, brightness, contrast);
        appliedEffect = screenEffect;
    }
    @Implementation protected static void setButtons(int mask) { buttons = mask; }
    @Implementation protected static void setSticks(float leftX, float leftY, float rightX, float rightY) {
        sticks = new float[]{leftX, leftY, rightX, rightY};
    }
    @Implementation protected static void clearButtons() { sticks = new float[4]; }
    @Implementation protected static void setAudioEnabled(boolean enabled) {}
    @Implementation protected static int drawFrame(int width, int height, boolean advance) {
        draws++; lastAdvance = advance; return advance ? framesToAdvance : 0;
    }
    @Implementation protected static void closeRom() { closed = true; }
    @Implementation protected static boolean resetGame() { requireGl(); resets++; return !closed; }
}
