package com.ravenemu.app.ui.player;
import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.settings.ControlLayout;
import com.ravenemu.app.settings.ControlSettings;
import com.ravenemu.app.ui.common.RavenTheme;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewGroup;

/**
 * Java counterpart of RavenEmu's touch controls: a sliding diagonal D-pad,
 * staggered A/B, and separate Select/Start. No emulation or JNI runs here.
 * Each child owns its pointers; the listener receives their combined mask.
 * Settings → Interface sizes the D-pad and A/B, spaces the rows (portrait),
 * picks the style and the haptics, as the beta's GbTouchControls does.
 * Each control can also be moved: an offset from its default place, kept
 * inside this view, and dragged while editing.
 *
 * Drawn in the app's palette (the owner's redesign, not the beta's look):
 * one dark face with an accent outline, labels and arrows in the accent, the
 * pressed part filled with it. In portrait the game menu's button sits at
 * the top centre of the controls, never between Select and Start (the
 * owner's place): between L and R on the GBA, and on the GB/GBC in the same
 * top row, alone, the D-pad and A/B below it as on the GBA. It never sends a
 * console button.
 *
 * Landscape follows RetroArch's touch overlays (libretro/common-overlays,
 * CC BY 4.0, values only: neo-retropad and the Game Boy overlays): the D-pad
 * and A/B large, a little below the middle of the columns beside the
 * picture, B lower and to the left of A; L and R in the top corners; Select and Start under the picture; the
 * menu in the bottom right corner, where neo-retropad puts its menu_toggle.
 *
 * The Nintendo DS adds X and Y: its four buttons in a diamond where A and B
 * are (X above, Y on the left, A on the right, B below), L and R as on the
 * GBA, and its touch screen under every control (TouchScreenView).
 *
 * The Nintendo 64 has its own places (N64ControlsLayout): an analog stick, four
 * C buttons and Z, without Select. Its A and B are the RetroPad buttons
 * RavenN64 gives them, B and Y, as on a controller held the same way.
 */
final class GameControlsView extends ViewGroup {
    interface Listener { void onButtonsChanged(int mask); }
    /** The analog stick: -1 to 1 from left to right and from top to bottom. */
    interface StickListener { void onStickMoved(float x, float y); }

    /** Settings → Interface → Thème: the accent draws the outlines, labels and
     * arrows, the face goes from faceTop down to the surface, a pressed part
     * from the light accent to the deep one with its label in ink. */
    final int accent, ink, edge, detail, faceTop, faceBottom, contrastTop, contrastBottom,
            pressedTop, pressedBottom;
    private static final long ACCESSIBLE_PRESS_MILLIS = 100L;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SparseArray<Runnable> accessibleReleases = new SparseArray<>();
    final TouchDpad dpad;
    final TouchButton a, b, start, leftShoulder, rightShoulder, zButton;
    final TouchStick stick;
    final TouchCButtons cButtons;
    final GameMenuButton menuButton;
    private final TouchButton select, xButton, yButton;
    private final TouchScreenView touchScreen;
    private final N64ControlsLayout n64Layout = new N64ControlsLayout(this);
    private StickListener stickListener;
    private final Runnable onMenu;
    /** See footprint(); null until asked for. */
    private View footprint;
    /** The menu's width in dp, between L and R and at the top centre. */
    static final float MENU_WIDTH = 52f;
    private boolean shoulders, nintendoDs, nintendo64;
    private int accessibleMask;
    private int reportedMask;
    ControlSettings settings = ControlSettings.DEFAULTS;
    boolean editing;

    GameControlsView(Context context, Listener listener) {
        this(context, listener, null);
    }

    GameControlsView(Context context, Listener listener, Runnable onMenu) {
        super(context);
        RavenTheme theme = RavenTheme.of(context);
        accent = theme.accent;
        ink = theme.background;
        edge = RavenTheme.alpha(theme.accent, 0x99);
        detail = RavenTheme.alpha(theme.accent, 0x66);
        faceTop = theme.faceTop;
        faceBottom = theme.surface;
        contrastTop = theme.contrastTop;
        contrastBottom = theme.contrastBottom;
        pressedTop = theme.accentLight;
        pressedBottom = theme.accentDeep;
        this.listener = listener;
        this.onMenu = onMenu;
        setMotionEventSplittingEnabled(true);
        setClipChildren(false);
        setClipToPadding(false);
        setBackgroundColor(Color.TRANSPARENT);
        // The lowest child: every control drawn over it wins.
        touchScreen = new TouchScreenView(this);
        addView(touchScreen);
        // In ControlLayout.CONTROLS order.
        dpad = new TouchDpad(this);
        a = new TouchButton(this, 1, "A", NativeBridge.A, TouchButton.ROUND);
        b = new TouchButton(this, 2, "B", NativeBridge.B, TouchButton.ROUND);
        select = new TouchButton(this, 3, "SELECT", NativeBridge.SELECT, TouchButton.PILL);
        start = new TouchButton(this, 4, "START", NativeBridge.START, TouchButton.PILL);
        leftShoulder = new TouchButton(this, 5, "L", NativeBridge.L, TouchButton.SHOULDER);
        rightShoulder = new TouchButton(this, 6, "R", NativeBridge.R, TouchButton.SHOULDER);
        xButton = new TouchButton(this, 7, "X", NativeBridge.X, TouchButton.ROUND);
        yButton = new TouchButton(this, 8, "Y", NativeBridge.Y, TouchButton.ROUND);
        stick = new TouchStick(this, 9);
        zButton = new TouchButton(this, 10, "Z", NativeBridge.L2, TouchButton.SHOULDER);
        cButtons = new TouchCButtons(this, 11);
        menuButton = new GameMenuButton(this, onMenu);
        for (View control : new View[]{dpad, a, b, select, start, leftShoulder, rightShoulder, xButton, yButton,
                stick, zButton, cButtons, menuButton}) addView(control);
        for (View later : new View[]{leftShoulder, rightShoulder, xButton, yButton, stick, zButton, cButtons,
                menuButton}) later.setVisibility(GONE);
    }

    void setShoulders(boolean value) {
        if (shoulders == value) {
            menuButton.setVisibility(onMenu != null ? VISIBLE : GONE);
            return;
        }
        releaseAll();
        shoulders = value;
        footprintChanged();
        leftShoulder.setVisibility(value ? VISIBLE : GONE);
        rightShoulder.setVisibility(value ? VISIBLE : GONE);
        menuButton.setVisibility(onMenu != null ? VISIBLE : GONE);
        requestLayout();
    }

    /** The open game's console: L and R on the GBA, the Nintendo DS and the
     * Nintendo 64; X, Y and the touch screen on the DS; the stick, Z and the C
     * buttons on the N64, which has no Select. */
    void setConsole(String system) {
        boolean ds = "nds".equals(system), n64 = "n64".equals(system);
        if (ds != nintendoDs || n64 != nintendo64) {
            releaseAll();
            nintendoDs = ds;
            nintendo64 = n64;
            for (View own : new View[]{xButton, yButton, touchScreen}) own.setVisibility(ds ? VISIBLE : GONE);
            for (View own : new View[]{stick, zButton, cButtons}) own.setVisibility(n64 ? VISIBLE : GONE);
            select.setVisibility(n64 ? GONE : VISIBLE);
            a.button = n64 ? NativeBridge.B : NativeBridge.A;
            b.button = n64 ? NativeBridge.Y : NativeBridge.B;
            requestLayout();
            footprintChanged();
        }
        setShoulders(ds || n64 || "gba".equals(system));
    }

    void setStickListener(StickListener listener) { stickListener = listener; }

    void publishStick(float x, float y) { if (stickListener != null) stickListener.onStickMoved(x, y); }

    /** Where the touch screen sends the stylus: NativeBridge.setTouch. */
    void setTouchListener(TouchScreenView.Listener listener) { touchScreen.setListener(listener); }

    /** The DS's picture: `view` is where the renderer draws, `screens` where its two screens are. */
    void setTouchPicture(View view, DsScreens screens, boolean integer) { touchScreen.setPicture(view, screens, integer); }

    void setIntegerScale(boolean integer) { touchScreen.setIntegerScale(integer); }

    /** A new size or spacing lays the controls out again, releasing them. */
    void setSettings(ControlSettings next) {
        if (next == null) next = ControlSettings.DEFAULTS;
        boolean moved = next.scale != settings.scale || next.gap != settings.gap;
        settings = next;
        if (moved) {
            releaseAll();
            requestLayout();
            footprintChanged();
        }
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).invalidate();
    }

    /** The places the player chose for this orientation. */
    void setControlLayout(ControlLayout layout) {
        if (layout == null) layout = ControlLayout.DEFAULT;
        if (layout.equals(controlLayout())) return;
        releaseAll();
        for (int i = 0; i < getChildCount(); i++) {
            if (!(getChildAt(i) instanceof TouchControl)) continue;
            TouchControl child = (TouchControl) getChildAt(i);
            child.dx = layout.dx(child.index);
            child.dy = layout.dy(child.index);
        }
        requestLayout();
    }

    /** Where each control is now, as the layout pass kept it inside the view. */
    ControlLayout controlLayout() {
        ControlLayout layout = ControlLayout.DEFAULT;
        for (int i = 0; i < getChildCount(); i++) {
            if (!(getChildAt(i) instanceof TouchControl)) continue;
            TouchControl child = (TouchControl) getChildAt(i);
            layout = layout.with(child.index, child.dx, child.dy);
        }
        return layout;
    }

    /** While editing, a drag moves a control instead of pressing it. */
    void setEditing(boolean value) {
        if (editing == value) return;
        releaseAll();
        editing = value;
        menuButton.setEnabled(isEnabled() && !editing);
        for (int i = 0; i < getChildCount(); i++) {
            if (!(getChildAt(i) instanceof TouchControl)) continue;
            TouchControl child = (TouchControl) getChildAt(i);
            child.dragging = false;
            child.invalidate();
        }
    }

    boolean isEditing() { return editing; }

    /** Landscape lays the controls over the picture, with its own layout. */
    boolean isLandscape() { return compact(); }

    /** Portrait: the room the controls take below the picture at their
     * default places, black as the beta's, for the column under this view.
     * The controls themselves cover the whole stage, the picture included, so
     * that one can be moved over it; at their default places they stay below. */
    View footprint() {
        if (footprint == null) {
            footprint = new View(getContext()) {
                @Override protected void onMeasure(int widthSpec, int heightSpec) {
                    int width = MeasureSpec.getSize(widthSpec);
                    float widthDp = width / getResources().getDisplayMetrics().density;
                    setMeasuredDimension(width, compact() ? 0 : dp(desiredHeight(widthDp)));
                }
            };
            footprint.setBackgroundColor(Color.BLACK);
            footprint.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        return footprint;
    }

    private void footprintChanged() { if (footprint != null) footprint.requestLayout(); }

    /** Menu, focus loss and detachment must never leave a touch button held. */
    void releaseAll() {
        for (int i = 0; i < accessibleReleases.size(); i++)
            main.removeCallbacks(accessibleReleases.valueAt(i));
        accessibleReleases.clear();
        accessibleMask = 0;
        touchScreen.release();
        for (int i = 0; i < getChildCount(); i++)
            if (getChildAt(i) instanceof TouchControl) ((TouchControl) getChildAt(i)).release();
        publish();
    }

    void publish() {
        int combined = accessibleMask;
        for (int i = 0; i < getChildCount(); i++)
            if (getChildAt(i) instanceof TouchControl)
                combined |= ((TouchControl) getChildAt(i)).mask;
        if (combined == reportedMask) return;
        reportedMask = combined;
        listener.onButtonsChanged(combined);
    }

    // A semantic click has a finite duration; its release never clears a
    // physical finger still holding the same button or another control.
    void accessiblePress(int mask) {
        Runnable previous = accessibleReleases.get(mask);
        if (previous != null) main.removeCallbacks(previous);
        accessibleMask |= mask;
        publish();
        Runnable release = () -> {
            accessibleReleases.remove(mask);
            accessibleMask &= ~mask;
            publish();
        };
        accessibleReleases.put(mask, release);
        main.postDelayed(release, ACCESSIBLE_PRESS_MILLIS);
    }

    private boolean compact() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    int dp(float size) { return Math.round(size * getResources().getDisplayMetrics().density); }

    private float size() { return settings.scale / 100f; }

    /** The D-pad: half the width, at most 132 dp, then the chosen size. */
    float cluster(float width) {
        float base = Math.max(0f, Math.min(132f, (width - 32f) / 2f));
        return Math.max(60f, Math.min(base * size(), Math.max(60f, width - 104f)));
    }

    /** A and B: 60 dp at 100 %, between 48 and 69 dp. */
    float diameter() {
        return Math.max(48, Math.min(69, Math.round(60f * size())));
    }

    /** The Menu button is on screen (wired to the game menu). */
    boolean showsMenu() { return menuButton.getVisibility() == VISIBLE; }

    /** Landscape: the D-pad, 120 dp at 100 %, as RetroArch's overlays size it
     * against a phone's height (neo-retropad: 131 dp). */
    float landscapePad() { return Math.round(120f * size()); }

    /** Landscape: A and B as in portrait; their pair is 1.9 by 1.75 buttons. */
    private float faceWidth() { return diameter() * 1.9f; }
    private float faceHeight() { return diameter() * 1.75f; }

    /** Landscape: each column beside the picture, in dp, the picture's
     * margin: the D-pad or the A/B pair, with 16 dp on each side. */
    float sideWidth() { return 16f + Math.max(landscapePad(), faceWidth()) + 16f; }

    /** Landscape: the strip under the picture, for Select, Start and Menu. */
    static final float BOTTOM_STRIP = 44f;

    /** Portrait: L, Menu and R in one row above the D-pad and A/B; on the
     * GB/GBC the row holds the Menu alone, so both consoles look alike. */
    private boolean topRow() { return shoulders || onMenu != null; }

    private float desiredHeight(float width) {
        if (nintendo64) return n64Layout.desiredHeight(width, compact());
        if (compact()) return (shoulders ? 48f : 8f) + Math.max(landscapePad(), faceHeight()) + 8f + BOTTOM_STRIP;
        return (topRow() ? 40f + settings.gap : 0f) + cluster(width) + settings.gap + 40f + 16f;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = resolveSize(dp(320), widthSpec);
        float widthDp = width / getResources().getDisplayMetrics().density;
        setMeasuredDimension(width, resolveSize(dp(desiredHeight(widthDp)), heightSpec));
        measureControls(width, getMeasuredHeight(), false);
        touchScreen.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        measureControls(right - left, bottom - top, true);
        touchScreen.layout(0, 0, right - left, bottom - top);
    }

    private void measureControls(int widthPx, int heightPx, boolean layout) {
        float density = getResources().getDisplayMetrics().density;
        float width = widthPx / density;
        float height = heightPx / density;
        if (nintendo64) {
            if (compact()) n64Layout.landscape(width, height, layout);
            else n64Layout.portrait(width, height, layout);
            return;
        }
        float desired = desiredHeight(width);
        float scale = Math.min(1f, height / desired);
        float offset = Math.max(0f, height - desired);
        if (compact()) {
            // The columns beside the picture, as RetroArch's landscape overlays:
            // the D-pad and A/B a little below their middle, L/R in the top corners.
            float side = sideWidth(), bottom = height - BOTTOM_STRIP;
            float top = shoulders ? 48f : 8f, room = Math.max(0f, bottom - 8f - top);
            float pad = Math.min(landscapePad(), room);
            float button = Math.min(diameter(), room / 1.75f), faceW = button * 1.9f, faceH = button * 1.75f;
            // Centred a little below the middle of the column, where thumbs rest.
            float centre = top + room * 0.55f;
            float padLeft = (side - pad) / 2f, faceLeft = width - side + (side - faceW) / 2f;
            float padTop = Math.max(top, Math.min(bottom - 8f - pad, centre - pad / 2f));
            float faceTop = Math.max(top, Math.min(bottom - 8f - faceH, centre - faceH / 2f));
            place(dpad, padLeft, padTop, pad, pad, layout);
            if (nintendoDs) {
                float diamond = Math.min(landscapePad(), room);
                float diamondTop = Math.max(top, Math.min(bottom - 8f - diamond, centre - diamond / 2f));
                placeDiamond(width - side + (side - diamond) / 2f, diamondTop, diamond, 1f, layout);
            } else {
                // A higher and on the right, B lower and to its left, as on the console.
                place(a, faceLeft + faceW - button, faceTop, button, button, layout);
                place(b, faceLeft, faceTop + faceH - button, button, button, layout);
            }
            place(select, width / 2 - 101, bottom + 2, 84, 40, layout);
            place(start, width / 2 + 17, bottom + 2, 84, 40, layout);
            place(leftShoulder, 16, 4, 96, 40, layout);
            place(rightShoulder, width - 112, 4, 96, 40, layout);
            // neo-retropad's menu_toggle place: the bottom right corner.
            place(menuButton, width - 16 - MENU_WIDTH, bottom + 2, MENU_WIDTH, 40, layout);
        } else {
            float size = cluster(width), button = diameter(), rows = settings.gap;
            float row = topRow() ? 40f + rows : 0f;
            float actionWidth = Math.min(144f, Math.max(60f, width - 44f - size));
            float gap = Math.min(50f, Math.max(8f, width - 168f));
            place(dpad, 16, offset + row * scale, size, size * scale, layout);
            if (nintendoDs) {
                float diamond = Math.min(size, Math.max(60f, width - 48f - size));
                placeDiamond(width - 16 - diamond, offset + row * scale, diamond, scale, layout);
            } else {
                place(a, width - 28 - button, offset + row * scale, button, button * scale, layout);
                place(b, width - 28 - actionWidth, offset + (row + size - button) * scale, button,
                        button * scale, layout);
            }
            place(select, (width - 168 - gap) / 2, offset + (row + size + rows) * scale, 84, 40 * scale, layout);
            place(start, (width + gap) / 2, offset + (row + size + rows) * scale, 84, 40 * scale, layout);
            place(leftShoulder, 16, offset, 96, 40 * scale, layout);
            place(rightShoulder, width - 112, offset, 96, 40 * scale, layout);
            // The owner's place, top centre of the top row: between L and R on
            // the GBA, alone on the GB/GBC, above the D-pad and A/B on both.
            place(menuButton, (width - MENU_WIDTH) / 2, offset, MENU_WIDTH, 40 * scale, layout);
        }
    }

    /** The DS's four buttons in a `side` square: X above, Y on the left, A on
     * the right, B below, as small as they must be not to touch. */
    private void placeDiamond(float left, float top, float side, float scale, boolean layout) {
        float button = Math.min(diameter(), side / 2.5f), middle = (side - button) / 2f;
        place(xButton, left + middle, top, button, button * scale, layout);
        place(yButton, left, top + middle * scale, button, button * scale, layout);
        place(a, left + side - button, top + middle * scale, button, button * scale, layout);
        place(b, left + middle, top + (side - button) * scale, button, button * scale, layout);
    }

    /** At its default place moved by the player's offset, never outside this view. */
    void place(View child, float x, float y, float width, float height, boolean layout) {
        int w = dp(width), h = dp(height);
        if (!layout) {
            child.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float maxX = Math.max(0f, getWidth() / density - width), maxY = Math.max(0f, getHeight() / density - height);
        TouchControl movable = child instanceof TouchControl ? (TouchControl) child : null;
        float left = Math.max(0f, Math.min(maxX, x + (movable == null ? 0f : movable.dx)));
        float top = Math.max(0f, Math.min(maxY, y + (movable == null ? 0f : movable.dy)));
        // The menu is fixed; stored offsets continue to cover only game buttons.
        if (editing && movable != null) { movable.dx = left - x; movable.dy = top - y; }
        child.layout(dp(left), dp(top), dp(left) + w, dp(top) + h);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (oldw != 0 || oldh != 0) releaseAll();
    }

    @Override protected void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        releaseAll();
        setBackgroundColor(Color.TRANSPARENT);
        menuButton.setVisibility(onMenu != null ? VISIBLE : GONE);
        requestLayout();
        footprintChanged();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) releaseAll();
    }

    @Override protected void onDetachedFromWindow() {
        releaseAll();
        super.onDetachedFromWindow();
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) releaseAll();
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setEnabled(enabled);
        menuButton.setEnabled(enabled && !editing);
    }
}
