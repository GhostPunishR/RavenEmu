package com.ravenemu.app.ui.player;

import com.ravenemu.app.data.skins.DeltaSkin.Frame;
import com.ravenemu.app.data.skins.DeltaSkin.Item;
import com.ravenemu.app.data.skins.DeltaSkin.Kind;
import com.ravenemu.app.data.skins.DeltaSkin.Representation;
import com.ravenemu.app.data.skins.DeltaSkin.Screen;
import com.ravenemu.app.data.skins.DeltaSkin.Size;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Where a Delta skin goes in the player, after the beta's
 * DeltaSkinLayoutCalculator and DeltaSkinRepresentationSelector. Portrait:
 * the skin's panel as wide as the area and at its bottom, the game's area
 * above it. Landscape (the beta had none): the whole skin fitted in the area
 * and centred, the game's area the screen frame the skin names. The Nintendo
 * DS and the Nintendo 64, which the beta lacked, as in Delta: the picture in
 * the frame the skin names, in portrait too, the skin fitted whole, at the
 * bottom in portrait, in the kind that shows the picture the largest. The
 * picture is centred in the game's area at the console's aspect. Pure
 * geometry. */
final class DeltaSkinLayout {
    /** A tall phone (twice as high as wide) takes the edge-to-edge representation. */
    static final double EDGE_TO_EDGE_ASPECT = 2.0;

    final Box panel, gameArea, gameScreen;
    final double scale;
    /** The buttons drawn across the picture's bottom edge, L and R often:
     * they go over the picture, which would hide part of them. */
    final List<Box> overPicture;

    private DeltaSkinLayout(Box panel, Box gameArea, Box gameScreen, double scale) {
        this(panel, gameArea, gameScreen, scale, Collections.emptyList());
    }

    private DeltaSkinLayout(Box panel, Box gameArea, Box gameScreen, double scale, List<Box> overPicture) {
        this.panel = panel;
        this.gameArea = gameArea;
        this.gameScreen = gameScreen;
        this.scale = scale;
        this.overPicture = overPicture;
    }

    /** One of these buttons is at this point, rather than the picture. */
    boolean buttonOverPicture(double x, double y) {
        for (Box button : overPicture) if (button.contains(x, y)) return true;
        return false;
    }

    static final class Box {
        final double left, top, right, bottom;

        Box(double left, double top, double right, double bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        double width() { return right - left; }
        double height() { return bottom - top; }

        boolean contains(double x, double y) { return x >= left && x <= right && y >= top && y <= bottom; }

        Box intersect(Box other) {
            Box result = new Box(Math.max(left, other.left), Math.max(top, other.top),
                    Math.min(right, other.right), Math.min(bottom, other.bottom));
            return result.width() > 0 && result.height() > 0 ? result : null;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Box)) return false;
            Box box = (Box) other;
            return box.left == left && box.top == top && box.right == right && box.bottom == bottom;
        }

        @Override public int hashCode() {
            return Double.hashCode(left) * 31 * 31 * 31 + Double.hashCode(top) * 31 * 31
                    + Double.hashCode(right) * 31 + Double.hashCode(bottom);
        }
    }

    /** The preferred kind for this area, or the other one when the skin lacks it; null without any. */
    static Kind select(Set<Kind> available, double width, double height) {
        if (available.isEmpty()) return null;
        double ratio = width > 0 ? height / width : 0;
        Kind preferred = ratio >= EDGE_TO_EDGE_ASPECT ? Kind.EDGE_TO_EDGE : Kind.STANDARD;
        if (available.contains(preferred)) return preferred;
        Kind other = preferred == Kind.STANDARD ? Kind.EDGE_TO_EDGE : Kind.STANDARD;
        return available.contains(other) ? other : null;
    }

    /** The Nintendo DS and the Nintendo 64: the kind their picture comes out
     * the largest in, fitted in this area, and select's choice when they tie
     * or none fits. On the DS, between its system bars, a phone rarely reaches the tall aspect, yet
     * the edge-to-edge kind, made for tall screens, fills more of it with
     * the two screens one above the other than the standard one. */
    static Kind selectLargestPicture(Map<Kind, Representation> available, double width, double height,
                                 boolean landscape, double screenWidth, double screenHeight) {
        Kind preferred = landscape ? select(available.keySet(), height, width) : select(available.keySet(), width, height);
        Kind largest = preferred;
        double largestArea = 0;
        for (Map.Entry<Kind, Representation> entry : available.entrySet()) {
            DeltaSkinLayout layout = calculateWithScreens(width, height, entry.getValue(), landscape, screenWidth,
                    screenHeight);
            if (layout == null) continue;
            double area = layout.gameScreen.width() * layout.gameScreen.height();
            if (area > largestArea || (area == largestArea && entry.getKey() == preferred)) {
                largest = entry.getKey();
                largestArea = area;
            }
        }
        return largest;
    }

    /** Null when the skin cannot fit: no room left above its panel. */
    static DeltaSkinLayout calculate(double width, double height, Size mapping, double screenWidth,
                                     double screenHeight) {
        if (width <= 0 || height <= 0 || mapping.width <= 0 || mapping.height <= 0 || screenWidth <= 0
                || screenHeight <= 0) return null;
        double scale = width / mapping.width;
        double panelTop = height - mapping.height * scale;
        if (panelTop <= 0) return null;
        Box panel = new Box(0, panelTop, width, height);
        Box area = new Box(0, 0, width, panelTop);
        double gameScale = Math.min(area.width() / screenWidth, area.height() / screenHeight);
        if (Double.isNaN(gameScale) || Double.isInfinite(gameScale) || gameScale <= 0) return null;
        double gameWidth = screenWidth * gameScale, gameHeight = screenHeight * gameScale;
        double left = (area.width() - gameWidth) / 2, top = (area.height() - gameHeight) / 2;
        return new DeltaSkinLayout(panel, area, new Box(left, top, left + gameWidth, top + gameHeight), scale);
    }

    /** Landscape: the skin fitted whole and centred; the picture in its first
     * screen's output frame, else its gameScreenFrame, else over the whole
     * skin. Null when the skin cannot fit. */
    static DeltaSkinLayout calculateLandscape(double width, double height, Representation representation,
                                              double screenWidth, double screenHeight) {
        Frame frame = !representation.screens.isEmpty() ? representation.screens.get(0).outputFrame
                : representation.gameScreenFrame;
        return fitted(width, height, representation, frame, false, screenWidth, screenHeight);
    }

    /** The Nintendo DS and the Nintendo 64: the picture takes every screen the
     * skin names, RavenCore's DS frame holding both, else its gameScreenFrame. Without
     * either, as the other consoles: above the panel in portrait, over the
     * whole skin in landscape. Null when the skin cannot fit. */
    static DeltaSkinLayout calculateWithScreens(double width, double height, Representation representation,
                                               boolean landscape, double screenWidth, double screenHeight) {
        Frame frame = representation.gameScreenFrame;
        if (!representation.screens.isEmpty()) {
            double left = Double.MAX_VALUE, top = Double.MAX_VALUE, right = -Double.MAX_VALUE, bottom = -Double.MAX_VALUE;
            for (Screen screen : representation.screens) {
                Frame output = screen.outputFrame;
                left = Math.min(left, output.x);
                top = Math.min(top, output.y);
                right = Math.max(right, output.x + output.width);
                bottom = Math.max(bottom, output.y + output.height);
            }
            frame = new Frame(left, top, right - left, bottom - top);
        }
        if (frame == null && !landscape)
            return calculate(width, height, representation.mapping, screenWidth, screenHeight);
        return fitted(width, height, representation, frame, !landscape, screenWidth, screenHeight);
    }

    /** The skin fitted whole in the area, centred across, at the bottom or
     * centred down; the picture in its frame, or over the whole skin. */
    private static DeltaSkinLayout fitted(double width, double height, Representation representation, Frame frame,
                                          boolean bottom, double screenWidth, double screenHeight) {
        Size mapping = representation.mapping;
        if (width <= 0 || height <= 0 || mapping.width <= 0 || mapping.height <= 0 || screenWidth <= 0
                || screenHeight <= 0) return null;
        double scale = Math.min(width / mapping.width, height / mapping.height);
        double panelWidth = mapping.width * scale, panelHeight = mapping.height * scale;
        double left = (width - panelWidth) / 2, top = bottom ? height - panelHeight : (height - panelHeight) / 2;
        Box panel = new Box(left, top, left + panelWidth, top + panelHeight);
        Box area = frame != null ? map(frame, panel, mapping) : panel;
        if (area.width() <= 0 || area.height() <= 0) return null;
        double gameScale = Math.min(area.width() / screenWidth, area.height() / screenHeight);
        double gameWidth = screenWidth * gameScale, gameHeight = screenHeight * gameScale;
        double gameLeft = area.left + (area.width() - gameWidth) / 2, gameTop = area.top + (area.height() - gameHeight) / 2;
        return new DeltaSkinLayout(panel, area, new Box(gameLeft, gameTop, gameLeft + gameWidth, gameTop + gameHeight),
                scale, bottom && frame != null ? buttonsAcross(representation, panel, area) : Collections.emptyList());
    }

    /** None on a translucent skin: its whole page already goes over the picture. */
    private static List<Box> buttonsAcross(Representation representation, Box panel, Box area) {
        List<Box> result = new ArrayList<>();
        if (representation.translucent) return result;
        for (Item item : representation.items) {
            if (item.directional() || item.stick || item.touchScreen) continue;
            Box button = map(item.frame, panel, representation.mapping);
            if (button.top > area.top && button.top < area.bottom && button.bottom > area.bottom
                    && button.intersect(area) != null) result.add(button);
        }
        return result;
    }

    /** A frame of the skin, in the panel's place. */
    static Box map(Frame frame, Box panel, Size mapping) {
        double sx = panel.width() / mapping.width, sy = panel.height() / mapping.height;
        return new Box(panel.left + frame.x * sx, panel.top + frame.y * sy,
                panel.left + (frame.x + frame.width) * sx, panel.top + (frame.y + frame.height) * sy);
    }
}
