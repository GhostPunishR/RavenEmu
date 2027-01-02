package com.ravenemu.app.ui.player;

import com.ravenemu.app.data.skins.DeltaSkin.Console;
import com.ravenemu.app.data.skins.DeltaSkin.Item;
import com.ravenemu.app.data.skins.DeltaSkin.Kind;
import com.ravenemu.app.data.skins.DeltaSkin.Representation;
import com.ravenemu.app.data.skins.DeltaSkinException;
import com.ravenemu.app.data.skins.DeltaSkinPdf;
import com.ravenemu.app.data.skins.DeltaSkins;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A Delta skin in the player, after the beta's DeltaSkinControllerView: the
 * skin's PDF as it is, at the bottom of the area in portrait, fitted whole in
 * landscape (the beta had none), and only a faint mark over what is pressed;
 * never a RavenEmu button. On a DS skin, the finger that lands on its touch
 * screen is the stylus until it lifts; on a Nintendo 64 one, the finger on
 * its stick tilts it (DeltaSkinStick). The page is drawn off the UI thread; until then, or when it fails, the view shows nothing and takes no
 * touch. The listener places the picture in the game's area. UI thread. */
final class DeltaSkinView extends View {
    interface Listener {
        void onButtons(int mask);
        void onMenu();
        /** The DS's stylus, at fractions of the whole picture (its lower half), or lifted. */
        void onTouch(boolean down, float x, float y);
        /** The Nintendo 64's stick, -1 to 1 from left to right and from top to bottom. */
        void onStick(float x, float y);
        /** The skin is drawn: the picture goes in the layout's game area. */
        void onReady(DeltaSkinLayout layout);
        void onError(DeltaSkinException.Code code);
    }

    /** Draws a page; the platform's PdfRenderer, replaced in tests. */
    interface Renderer {
        Bitmap render(java.io.File pdf, String sha256, Kind kind, int width, int height) throws DeltaSkinException;
    }

    static Renderer renderer = DeltaSkinPdf::render;
    static final ExecutorService RENDER = Executors.newSingleThreadExecutor();
    private static final long FADE_MILLIS = 90;

    private final Listener listener;
    /** The Activity's orientation: the skin's landscape representations, or its portrait ones. */
    private final boolean landscape;
    private final DeltaSkinInput.Fingers fingers;
    private final Paint feedbackFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint feedbackLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF destination = new RectF(), mark = new RectF();
    private DeltaSkins.Configuration configuration;
    private boolean haptics;
    private Kind kind;
    private DeltaSkins.Asset asset;
    private DeltaSkinLayout layout;
    private DeltaSkinInput input;
    /** The DS skin's touch screen on the view, and the finger on it; -1 for none. */
    private DeltaSkinLayout.Box touchScreen;
    private int stylus = -1;
    /** The Nintendo 64 skin's analog stick and its image, null without one. */
    private DeltaSkinStick stick;
    private Bitmap stickImage;
    /** The representation shown has a "menu" item: the bar needs no ⋮. */
    private boolean menuInput;
    private Bitmap page;
    /** The page's buttons that go over the picture: see DeltaSkinLayout.overPicture. */
    private List<DeltaSkinButton> overPicture = Collections.emptyList();
    private long generation;
    private boolean ready;
    private Set<DeltaSkinInput.Target> active = Collections.emptySet(), fading = Collections.emptySet();
    private long fadeStarted;
    private final java.util.Map<Integer, DeltaSkinInput.Mapped> pointers = new java.util.HashMap<>();

    DeltaSkinView(Context context, Listener listener) {
        this(context, listener, false);
    }

    DeltaSkinView(Context context, Listener listener, boolean landscape) {
        super(context);
        this.listener = listener;
        this.landscape = landscape;
        fingers = new DeltaSkinInput.Fingers(new DeltaSkinInput.Fingers.Listener() {
            @Override public void buttons(int mask) { listener.onButtons(mask); }
            @Override public void menu() { listener.onMenu(); }
            @Override public void visuals(Set<DeltaSkinInput.Target> visuals) { visualsChanged(visuals); }
        });
        feedbackFill.setColor(Color.BLACK);
        feedbackLine.setColor(Color.WHITE);
        feedbackLine.setStyle(Paint.Style.STROKE);
        feedbackLine.setStrokeWidth(getResources().getDisplayMetrics().density);
        setContentDescription("Skin Delta");
        setVisibility(GONE);
    }

    /** The skin to show, or null for none; haptics as the touch controls'. */
    void setConfiguration(DeltaSkins.Configuration value, boolean haptics) {
        this.haptics = haptics;
        if (value == configuration) return;
        releaseAll();
        generation++;
        configuration = value;
        page = null;
        kind = null;
        asset = null;
        layout = null;
        input = null;
        touchScreen = null;
        stick = null;
        stickImage = null;
        ready = false;
        setVisibility(value == null ? GONE : INVISIBLE);
        if (value != null) update();
    }

    DeltaSkins.Configuration configuration() { return configuration; }

    boolean ready() { return ready; }

    DeltaSkinLayout layout() { return layout; }
    boolean hasMenu() { return menuInput; }

    /** Pause, focus loss and detachment never leave a button held, nor the stylus or the stick. */
    void releaseAll() {
        lift();
        if (stick != null) stick.release();
        pointers.clear();
        fingers.releaseAll();
        active = Collections.emptySet();
        fading = Collections.emptySet();
        invalidate();
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) releaseAll();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (configuration != null) update();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) releaseAll();
    }

    @Override protected void onDetachedFromWindow() {
        releaseAll();
        generation++;
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (layout == null || page == null) return;
        destination.set((float) layout.panel.left, (float) layout.panel.top, (float) layout.panel.right,
                (float) layout.panel.bottom);
        // The game shows through the skin where its screen goes, unless the
        // skin is drawn to be translucent over it.
        boolean clip = asset != null && !asset.representation.translucent;
        if (clip) {
            canvas.save();
            canvas.clipOutRect((float) layout.gameArea.left, (float) layout.gameArea.top,
                    (float) layout.gameArea.right, (float) layout.gameArea.bottom);
        }
        canvas.drawBitmap(page, null, destination, null);
        if (clip) canvas.restore();
        for (DeltaSkinButton button : overPicture) button.draw(canvas, destination.left, destination.top);
        feedback(1f);
        if (stick != null) stick.draw(canvas, stickImage, feedbackFill, feedbackLine);
        for (DeltaSkinInput.Target target : active) mark(canvas, target, 1f);
        if (!fading.isEmpty()) {
            float alpha = 1f - (SystemClock.uptimeMillis() - fadeStarted) / (float) FADE_MILLIS;
            if (alpha > 0) {
                for (DeltaSkinInput.Target target : fading) mark(canvas, target, alpha);
                postInvalidateOnAnimation();
            } else fading = Collections.emptySet();
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!ready || input == null || !isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                // A new gesture: no stylus or stick of an earlier one is still held.
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    lift();
                    if (stick != null) stick.release();
                }
                int index = event.getActionIndex();
                float x = event.getX(index), y = event.getY(index);
                if (stylus == -1 && touchScreen != null && touchScreen.contains(x, y)
                        && !layout.buttonOverPicture(x, y)) {
                    stylus = event.getPointerId(index);
                    touch(x, y);
                } else if (stick != null && stick.take(event.getPointerId(index), x, y, input)) {
                    if (haptics) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                } else press(event.getPointerId(index), x, y);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < event.getPointerCount(); i++) {
                    if (event.getPointerId(i) == stylus) touch(event.getX(i), event.getY(i));
                    else if (stick != null && stick.heldBy(event.getPointerId(i))) stick.move(event.getX(i), event.getY(i));
                    else press(event.getPointerId(i), event.getX(i), event.getY(i));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int pointer = event.getPointerId(event.getActionIndex());
                if (pointer == stylus) {
                    lift();
                    break;
                }
                if (stick != null && stick.heldBy(pointer)) {
                    stick.release();
                    break;
                }
                pointers.remove(pointer);
                fingers.release(pointer);
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
            default:
                break;
        }
        return true;
    }

    private void press(int pointer, float x, float y) {
        DeltaSkinInput.Mapped mapped = input.at(x, y);
        DeltaSkinInput.Mapped previous = pointers.get(pointer);
        if (previous == null) previous = DeltaSkinInput.Mapped.NONE;
        boolean started = (mapped.mask & ~previous.mask) != 0 || (mapped.menu && !previous.menu);
        if (started && haptics) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (mapped.empty()) pointers.remove(pointer);
        else pointers.put(pointer, mapped);
        fingers.update(pointer, mapped);
    }

    /** The stylus on the touch screen, kept on it while the finger slides off. */
    private void touch(float x, float y) {
        DeltaSkinLayout.Box box = touchScreen;
        float across = (float) Math.max(0, Math.min(1, (x - box.left) / box.width()));
        float down = (float) Math.max(0, Math.min(1, (y - box.top) / box.height()));
        listener.onTouch(true, across, 0.5f + down / 2f);
    }

    private void lift() {
        if (stylus == -1) return;
        stylus = -1;
        listener.onTouch(false, 0f, 0f);
    }

    private void visualsChanged(Set<DeltaSkinInput.Target> visuals) {
        Set<DeltaSkinInput.Target> removed = new HashSet<>(active);
        removed.removeAll(visuals);
        if (!removed.isEmpty()) {
            fading = removed;
            fadeStarted = SystemClock.uptimeMillis();
            postInvalidateOnAnimation();
        }
        active = visuals;
        if (!fading.isEmpty()) {
            Set<DeltaSkinInput.Target> still = new HashSet<>(fading);
            still.removeAll(visuals);
            fading = still;
        }
        invalidate();
    }

    private void feedback(float alpha) {
        feedbackFill.setAlpha(Math.round(48 * alpha));
        feedbackLine.setAlpha(Math.round(90 * alpha));
    }

    private void mark(Canvas canvas, DeltaSkinInput.Target target, float alpha) {
        feedback(alpha);
        mark.set((float) target.box.left, (float) target.box.top, (float) target.box.right, (float) target.box.bottom);
        canvas.drawRoundRect(mark, 4, 4, feedbackFill);
        canvas.drawRoundRect(mark, 4, 4, feedbackLine);
    }

    /** The kind for this size, its layout, then its page, drawn once per size. */
    private void update() {
        DeltaSkins.Configuration config = configuration;
        if (config == null || getWidth() <= 0 || getHeight() <= 0) return;
        java.util.Map<Kind, DeltaSkins.Asset> assets = config.assets(landscape);
        Kind chosen = choose(config, assets);
        if (chosen == null) {
            fail(DeltaSkinException.Code.PORTRAIT_REPRESENTATION_MISSING);
            return;
        }
        DeltaSkins.Asset chosenAsset = assets.get(chosen);
        DeltaSkinLayout next = placesItsPicture(config.console)
                ? DeltaSkinLayout.calculateWithScreens(getWidth(), getHeight(), chosenAsset.representation, landscape,
                        config.screenWidth, config.screenHeight)
                : landscape
                ? DeltaSkinLayout.calculateLandscape(getWidth(), getHeight(), chosenAsset.representation,
                        config.screenWidth, config.screenHeight)
                : DeltaSkinLayout.calculate(getWidth(), getHeight(), chosenAsset.representation.mapping,
                        config.screenWidth, config.screenHeight);
        if (next == null) {
            fail(DeltaSkinException.Code.INVALID_MAPPING_SIZE);
            return;
        }
        boolean moved = layout == null || !layout.panel.equals(next.panel) || !layout.gameArea.equals(next.gameArea);
        layout = next;
        input = new DeltaSkinInput(config.console, chosenAsset.representation, next.panel);
        if (touchScreen != null && !touchScreen.equals(input.touchScreen())) lift();
        touchScreen = input.touchScreen();
        if (stick != null) stick.release();
        final DeltaSkinStick placed = DeltaSkinStick.of(config.console, chosenAsset.representation, next.panel,
                this::stickTilted);
        stick = placed;
        menuInput = DeltaSkinInput.hasMenu(chosenAsset.representation);
        keepFromGestures(chosenAsset.representation, next.panel);
        int width = Math.max(1, (int) next.panel.width()), height = Math.max(1, (int) next.panel.height());
        if (chosen == kind && chosenAsset == asset && page != null && page.getWidth() == width
                && page.getHeight() == height) {
            if (!ready) becomeReady();
            else if (moved) listener.onReady(next);
            invalidate();
            return;
        }
        releaseAll();
        kind = chosen;
        asset = chosenAsset;
        page = null;
        stickImage = null;
        ready = false;
        setVisibility(INVISIBLE);
        final long token = ++generation;
        final Kind renderKind = chosen;
        RENDER.execute(() -> {
            try {
                Bitmap rendered = renderer.render(chosenAsset.pdf, config.sha256, renderKind, width, height);
                Bitmap knob = placed == null || chosenAsset.stick == null ? null : renderer.render(chosenAsset.stick,
                        config.sha256, renderKind, placed.imageWidth, placed.imageHeight);
                List<DeltaSkinButton> buttons = DeltaSkinButton.cut(rendered, next);
                post(() -> {
                    if (token != generation || configuration != config) return;
                    page = rendered;
                    overPicture = buttons;
                    stickImage = knob;
                    becomeReady();
                    invalidate();
                });
            } catch (DeltaSkinException error) {
                post(() -> { if (token == generation) fail(error.code); });
            } catch (RuntimeException error) {
                post(() -> { if (token == generation) fail(DeltaSkinException.Code.PDF_INVALID); });
            }
        });
    }

    /** Where a finger slides, on a D-pad, a stick or the DS's touch screen, up
     * to the screen's edge: never Android's back gesture, which would leave
     * the game. */
    private void keepFromGestures(Representation representation, DeltaSkinLayout.Box panel) {
        if (Build.VERSION.SDK_INT < 29) return;
        List<Rect> kept = new ArrayList<>();
        for (Item item : representation.items) {
            if (!item.directional() && !item.stick && !item.touchScreen) continue;
            DeltaSkinLayout.Box reach = DeltaSkinInput.reach(item, representation, panel);
            if (reach != null) kept.add(new Rect((int) reach.left, (int) reach.top,
                    (int) Math.ceil(reach.right), (int) Math.ceil(reach.bottom)));
        }
        setSystemGestureExclusionRects(kept);
    }

    private void stickTilted(float x, float y) {
        listener.onStick(x, y);
        invalidate();
    }

    /** The consoles the beta lacked: their skins may place the picture in
     * portrait too. The others keep the beta's layout. */
    private static boolean placesItsPicture(Console console) {
        return console == Console.NDS || console == Console.N64;
    }

    /** Wide screens take the edge-to-edge kind in landscape, tall ones in
     * portrait; the DS and the Nintendo 64 the kind that shows their picture
     * the largest. */
    private Kind choose(DeltaSkins.Configuration config, java.util.Map<Kind, DeltaSkins.Asset> assets) {
        if (!placesItsPicture(config.console))
            return landscape ? DeltaSkinLayout.select(assets.keySet(), getHeight(), getWidth())
                    : DeltaSkinLayout.select(assets.keySet(), getWidth(), getHeight());
        java.util.Map<Kind, Representation> kinds = new java.util.EnumMap<>(Kind.class);
        for (java.util.Map.Entry<Kind, DeltaSkins.Asset> entry : assets.entrySet())
            kinds.put(entry.getKey(), entry.getValue().representation);
        return DeltaSkinLayout.selectLargestPicture(kinds, getWidth(), getHeight(), landscape, config.screenWidth,
                config.screenHeight);
    }

    private void becomeReady() {
        if (layout == null) return;
        ready = true;
        setVisibility(VISIBLE);
        listener.onReady(layout);
    }

    private void fail(DeltaSkinException.Code code) {
        releaseAll();
        ready = false;
        setVisibility(GONE);
        listener.onError(code);
    }
}
