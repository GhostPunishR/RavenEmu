package com.ravenemu.app.ui.player;

import com.ravenemu.app.bridge.NativeBridge;
import com.ravenemu.app.data.skins.DeltaSkin;
import com.ravenemu.app.data.skins.DeltaSkinFixtures;
import com.ravenemu.app.ui.player.DeltaSkinLayout.Box;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** The beta's layout and touch rules on the fixtures' skin (400 × 300).
 * Robolectric only for org.json. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class DeltaSkinInputTest {
    @Test public void thePanelSitsAtTheBottomAndThePictureAboveAtItsAspect() throws Exception {
        DeltaSkin.Representation skin = representation();
        DeltaSkinLayout layout = DeltaSkinLayout.calculate(800, 1400, skin.mapping, 160, 144);
        assertEquals(2.0, layout.scale, 0);
        assertEquals(new Box(0, 800, 800, 1400), layout.panel);
        assertEquals(new Box(0, 0, 800, 800), layout.gameArea);
        assertEquals("The picture centred in its area", new Box(0, 40, 800, 760), layout.gameScreen);
        assertNull("No room left for the picture", DeltaSkinLayout.calculate(800, 600, skin.mapping, 160, 144));
        assertEquals(new Box(40, 920, 280, 1160), DeltaSkinLayout.map(skin.items.get(0).frame, layout.panel, skin.mapping));
    }

    @Test public void inLandscapeTheWholeSkinFitsAndThePictureGoesInItsScreenFrame() throws Exception {
        DeltaSkin.Representation wide = DeltaSkin.parse(DeltaSkinFixtures.landscapeManifest("Test"))
                .landscape(DeltaSkin.Kind.STANDARD);
        DeltaSkinLayout layout = DeltaSkinLayout.calculateLandscape(1200, 600, wide, 160, 144);
        assertEquals(2.0, layout.scale, 0);
        assertEquals(new Box(0, 0, 1200, 600), layout.panel);
        assertEquals("The screen's output frame", new Box(300, 60, 900, 540), layout.gameArea);
        assertEquals(333.333, layout.gameScreen.left, 0.001);
        assertEquals(60, layout.gameScreen.top, 0.001);
        assertEquals(480, layout.gameScreen.height(), 0.001);
        // A wider phone: the skin keeps its aspect, centred.
        DeltaSkinLayout centred = DeltaSkinLayout.calculateLandscape(1600, 600, wide, 160, 144);
        assertEquals(new Box(200, 0, 1400, 600), centred.panel);
        assertEquals(new Box(500, 60, 1100, 540), centred.gameArea);
        // Without a screen, gameScreenFrame; without either, the whole skin.
        DeltaSkin.Representation framed = DeltaSkin.parse(DeltaSkinFixtures.landscapeManifest("Test").replace(
                "\"screens\":[{\"outputFrame\":{\"x\":150,\"y\":30,\"width\":300,\"height\":240}}]",
                "\"gameScreenFrame\":{\"x\":100,\"y\":0,\"width\":400,\"height\":300}"))
                .landscape(DeltaSkin.Kind.STANDARD);
        assertEquals(new Box(200, 0, 1000, 600), DeltaSkinLayout.calculateLandscape(1200, 600, framed, 160, 144).gameArea);
        DeltaSkin.Representation bare = DeltaSkin.parse(DeltaSkinFixtures.landscapeManifest("Test").replace(
                "\"screens\":[{\"outputFrame\":{\"x\":150,\"y\":30,\"width\":300,\"height\":240}}],", ""))
                .landscape(DeltaSkin.Kind.STANDARD);
        DeltaSkinLayout whole = DeltaSkinLayout.calculateLandscape(1200, 600, bare, 160, 144);
        assertEquals(whole.panel, whole.gameArea);
        assertNull(DeltaSkinLayout.calculateLandscape(0, 600, wide, 160, 144));
        // Its buttons where the skin draws them.
        DeltaSkinInput input = new DeltaSkinInput(DeltaSkin.Console.GB_GBC, wide, layout.panel);
        assertEquals(NativeBridge.A, input.at(1080, 300).mask);
        assertTrue(input.at(600, 570).menu);
        assertEquals("The picture is not a button", 0, input.at(600, 300).mask);
    }

    /** As in Delta: the whole DS skin at the bottom, its two screens in its
     * gameScreenFrame, its touch screen over the lower one. */
    @Test public void aDsSkinPutsBothScreensInItsFrameAndPressesXYLR() throws Exception {
        DeltaSkin.Representation ds = DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS"))
                .portrait(DeltaSkin.Kind.STANDARD);
        DeltaSkinLayout layout = DeltaSkinLayout.calculateWithScreens(640, 1200, ds, false, 256, 384);
        assertEquals(2.0, layout.scale, 0);
        assertEquals("Fitted whole, at the bottom", new Box(0, 64, 640, 1200), layout.panel);
        assertEquals("Its gameScreenFrame", new Box(0, 64, 640, 720), layout.gameArea);
        assertEquals(656, layout.gameScreen.height(), 0.001);
        assertEquals(101.333, layout.gameScreen.left, 0.001);
        // Two screens one above the other: the same area as one frame around both.
        String twoScreens = DeltaSkinFixtures.dsManifest("DS").replace(
                "\"gameScreenFrame\":{\"x\":0,\"y\":0,\"width\":320,\"height\":328}",
                "\"screens\":[{\"outputFrame\":{\"x\":0,\"y\":0,\"width\":320,\"height\":164}},"
                        + "{\"outputFrame\":{\"x\":0,\"y\":164,\"width\":320,\"height\":164}}]");
        DeltaSkin.Representation screens = DeltaSkin.parse(twoScreens).portrait(DeltaSkin.Kind.STANDARD);
        assertEquals(layout.gameArea, DeltaSkinLayout.calculateWithScreens(640, 1200, screens, false, 256, 384).gameArea);
        // Without a frame: above the panel in portrait, over the whole skin in landscape.
        DeltaSkin.Representation bare = DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS").replace(
                "\"gameScreenFrame\":{\"x\":0,\"y\":0,\"width\":320,\"height\":328},", ""))
                .portrait(DeltaSkin.Kind.STANDARD);
        assertEquals(DeltaSkinLayout.calculate(640, 1400, bare.mapping, 256, 384).gameArea,
                DeltaSkinLayout.calculateWithScreens(640, 1400, bare, false, 256, 384).gameArea);
        DeltaSkinLayout wide = DeltaSkinLayout.calculateWithScreens(1200, 640, bare, true, 256, 384);
        assertEquals(wide.panel, wide.gameArea);

        DeltaSkinInput input = new DeltaSkinInput(DeltaSkin.Console.NDS, ds, layout.panel);
        assertEquals(new Box(102, 392, 538, 720), input.touchScreen());
        assertEquals(NativeBridge.X, input.at(457, 871).mask);
        assertEquals(NativeBridge.Y, input.at(369, 963).mask);
        assertEquals(NativeBridge.L, input.at(97, 749).mask);
        assertEquals(NativeBridge.R, input.at(545, 749).mask);
        assertTrue("The touch screen presses nothing", input.at(320, 556).empty());
        DeltaSkinInput gb = new DeltaSkinInput(DeltaSkin.Console.GB_GBC, ds, layout.panel);
        assertNull("No touch screen but the DS's", gb.touchScreen());
        assertEquals(0, gb.at(457, 871).mask);
        assertEquals(0, gb.at(97, 749).mask);
    }

    @Test public void aTallPhoneTakesTheEdgeToEdgeKindWhenTheSkinHasIt() {
        Set<DeltaSkin.Kind> both = EnumSet.allOf(DeltaSkin.Kind.class);
        assertEquals(DeltaSkin.Kind.STANDARD, DeltaSkinLayout.select(both, 1000, 1900));
        assertEquals(DeltaSkin.Kind.EDGE_TO_EDGE, DeltaSkinLayout.select(both, 1000, 2000));
        assertEquals(DeltaSkin.Kind.STANDARD, DeltaSkinLayout.select(EnumSet.of(DeltaSkin.Kind.STANDARD), 1000, 2400));
        assertEquals(DeltaSkin.Kind.EDGE_TO_EDGE, DeltaSkinLayout.select(EnumSet.of(DeltaSkin.Kind.EDGE_TO_EDGE), 1000, 1000));
        assertNull(DeltaSkinLayout.select(EnumSet.noneOf(DeltaSkin.Kind.class), 1000, 1000));
    }

    /** The owner's phone, the bar's place taken by the DS skin: 1080 by 2154,
     * just short of the tall aspect. A DS skin's edge-to-edge kind still
     * shows its two screens larger than its standard one, which left them at
     * 68 % of the width, between two black bars. */
    @Test public void aDsSkinTakesTheKindThatShowsItsScreensTheLargest() throws Exception {
        String standardManifest = DeltaSkinFixtures.dsManifest("DS");
        String edgeManifest = DeltaSkinFixtures.dsEdgeManifest("DS");
        DeltaSkin.Representation standard = DeltaSkin.parse(standardManifest).portrait(DeltaSkin.Kind.STANDARD);
        DeltaSkin.Representation edge = DeltaSkin.parse(edgeManifest).portrait(DeltaSkin.Kind.EDGE_TO_EDGE);
        Map<DeltaSkin.Kind, DeltaSkin.Representation> both = new EnumMap<>(DeltaSkin.Kind.class);
        both.put(DeltaSkin.Kind.STANDARD, standard);
        both.put(DeltaSkin.Kind.EDGE_TO_EDGE, edge);
        assertEquals("The other consoles' rule", DeltaSkin.Kind.STANDARD, DeltaSkinLayout.select(both.keySet(), 1080, 2154));
        assertEquals(DeltaSkin.Kind.EDGE_TO_EDGE, DeltaSkinLayout.selectLargestPicture(both, 1080, 2154, false, 256, 384));
        assertEquals(738.0, DeltaSkinLayout.calculateWithScreens(1080, 2154, standard, false, 256, 384).gameScreen.width(), 0.1);
        DeltaSkinLayout tall = DeltaSkinLayout.calculateWithScreens(1080, 2154, edge, false, 256, 384);
        assertEquals(994.6, tall.gameScreen.width(), 0.1);
        assertEquals("Fitted whole, without room above", 0, tall.panel.top, 0.001);
        // The phone's bars hidden too: no black band left on the sides.
        DeltaSkinLayout full = DeltaSkinLayout.calculateWithScreens(1080, 2400, edge, false, 256, 384);
        assertEquals(1080.0, full.gameScreen.width(), 0.001);
        assertEquals(0, full.panel.left, 0.001);
        assertEquals("At the bottom, the room left under the camera", 2400, full.panel.bottom, 0.001);

        // A standard kind whose screens come out larger keeps them, on a tall phone too.
        DeltaSkin.Representation roomy = DeltaSkin.parse(standardManifest.replace(
                "\"width\":320,\"height\":328}", "\"width\":320,\"height\":500}")).portrait(DeltaSkin.Kind.STANDARD);
        both.put(DeltaSkin.Kind.STANDARD, roomy);
        assertEquals(DeltaSkin.Kind.STANDARD, DeltaSkinLayout.selectLargestPicture(both, 900, 1900, false, 256, 384));
        // A tie keeps the other consoles' rule; one kind or none.
        both.put(DeltaSkin.Kind.STANDARD, edge);
        assertEquals(DeltaSkin.Kind.STANDARD, DeltaSkinLayout.selectLargestPicture(both, 900, 1684, false, 256, 384));
        assertEquals(DeltaSkin.Kind.EDGE_TO_EDGE, DeltaSkinLayout.selectLargestPicture(both, 900, 1900, false, 256, 384));
        both.remove(DeltaSkin.Kind.EDGE_TO_EDGE);
        assertEquals(DeltaSkin.Kind.STANDARD, DeltaSkinLayout.selectLargestPicture(both, 900, 1900, false, 256, 384));
        assertNull(DeltaSkinLayout.selectLargestPicture(new EnumMap<>(DeltaSkin.Kind.class), 900, 1900, false, 256, 384));
    }

    /** L and R across the two screens' bottom edge, 17 of their 29 units on
     * them: the owner's phone showed them cut, the skin's author whole. */
    @Test public void aButtonAcrossTheScreensBottomEdgeGoesOverThem() throws Exception {
        String manifest = DeltaSkinFixtures.dsEdgeManifest("DS");
        DeltaSkin.Representation skin = DeltaSkin.parse(manifest).portrait(DeltaSkin.Kind.EDGE_TO_EDGE);
        DeltaSkinLayout layout = DeltaSkinLayout.calculateWithScreens(1080, 2400, skin, false, 256, 384);
        assertEquals("The screens keep their frame", 480 * 3.375, layout.gameScreen.height(), 0.001);
        assertEquals(2, layout.overPicture.size());
        double y = layout.panel.top + 465 * 3.375;
        assertTrue("L", layout.buttonOverPicture(50, y));
        assertTrue("R", layout.buttonOverPicture(1000, y));
        assertFalse("The touch screen between them", layout.buttonOverPicture(540, y));
        assertFalse("And above them", layout.buttonOverPicture(50, layout.panel.top + 460 * 3.375));

        DeltaSkin.Representation translucent = DeltaSkin.parse(manifest.replace("\"mappingSize\"",
                "\"translucent\":true,\"mappingSize\"")).portrait(DeltaSkin.Kind.EDGE_TO_EDGE);
        assertTrue("Its whole page goes over them already", DeltaSkinLayout.calculateWithScreens(1080, 2400,
                translucent, false, 256, 384).overPicture.isEmpty());
        assertTrue("Under the screens, nothing to do", DeltaSkinLayout.calculateWithScreens(1080, 2400,
                DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS")).portrait(DeltaSkin.Kind.STANDARD), false, 256, 384)
                .overPicture.isEmpty());
    }

    @Test public void touchesPressTheSkinsButtonsAsTheBetaDoes() throws Exception {
        DeltaSkin.Representation skin = representation();
        Box panel = new Box(0, 300, 400, 600);
        DeltaSkinInput input = new DeltaSkinInput(DeltaSkin.Console.GB_GBC, skin, panel);
        assertEquals("Outside the panel", 0, input.at(200, 100).mask);
        assertEquals(NativeBridge.A, input.at(350, 410).mask);
        assertEquals("A's wider left edge", NativeBridge.A, input.at(310, 410).mask);
        assertEquals(NativeBridge.START | NativeBridge.SELECT, input.at(200, 555).mask);
        assertEquals("D-pad up", NativeBridge.UP, input.at(80, 370).mask);
        assertEquals("D-pad diagonal", NativeBridge.DOWN | NativeBridge.RIGHT, input.at(130, 470).mask);
        DeltaSkinInput.Mapped hub = input.at(80, 420);
        assertEquals("The hub presses nothing", 0, hub.mask);
        assertTrue(hub.visuals.isEmpty());
        DeltaSkinInput.Mapped menu = input.at(200, 325);
        assertTrue(menu.menu);
        assertEquals(0, menu.mask);
        assertEquals("An input RavenCore lacks", 0, input.at(370, 320).mask);
        assertTrue(input.at(370, 320).empty());
        assertEquals("L is only a GBA button", 0, new DeltaSkinInput(DeltaSkin.Console.GB_GBC,
                representation("[\"l\"]"), panel).at(370, 320).mask);
        assertEquals(NativeBridge.L, new DeltaSkinInput(DeltaSkin.Console.GBA,
                representation("[\"l\"]"), panel).at(370, 320).mask);
    }

    /** As the classic controls: RavenN64 takes A and B as RetroPad B and Y. */
    @Test public void anN64SkinPressesTheConsolesButtonsAndItsStickNone() throws Exception {
        String manifest = DeltaSkinFixtures.n64Manifest("N64");
        DeltaSkin.Representation skin = DeltaSkin.parse(manifest).portrait(DeltaSkin.Kind.STANDARD);
        Box panel = new Box(0, 0, 320, 320);
        DeltaSkinInput input = new DeltaSkinInput(DeltaSkin.Console.N64, skin, panel);
        int[][] expected = {{268, 128, NativeBridge.B}, {208, 108, NativeBridge.Y}, {248, 68, NativeBridge.L2},
                {18, 18, NativeBridge.L}, {298, 18, NativeBridge.R}, {163, 168, NativeBridge.START},
                {238, 198, NativeBridge.SELECT}, {238, 278, NativeBridge.A}, {198, 238, NativeBridge.X},
                {278, 238, NativeBridge.R2}, {80, 190, NativeBridge.UP}, {130, 290, NativeBridge.DOWN | NativeBridge.RIGHT}};
        for (int[] one : expected) assertEquals(one[0] + "," + one[1], one[2], input.at(one[0], one[1]).mask);
        assertTrue(input.at(163, 38).menu);
        assertTrue("The stick presses nothing", input.at(80, 100).empty());
        assertNull(input.touchScreen());
        DeltaSkin.Representation select = DeltaSkin.parse(manifest.replace("[\"start\"]", "[\"select\"]"))
                .portrait(DeltaSkin.Kind.STANDARD);
        assertEquals("Not C-Up, which reaches the core as Select", 0,
                new DeltaSkinInput(DeltaSkin.Console.N64, select, panel).at(163, 168).mask);
        assertEquals("No Z on a GBA", 0, new DeltaSkinInput(DeltaSkin.Console.GBA, skin, panel).at(248, 68).mask);
    }

    @Test public void aButtonIsReleasedWithItsLastFingerAndTheMenuOpensOnce() throws Exception {
        List<Integer> masks = new ArrayList<>();
        int[] menus = {0};
        DeltaSkinInput.Fingers fingers = new DeltaSkinInput.Fingers(new DeltaSkinInput.Fingers.Listener() {
            @Override public void buttons(int mask) { masks.add(mask); }
            @Override public void menu() { menus[0]++; }
            @Override public void visuals(Set<DeltaSkinInput.Target> visuals) {}
        });
        DeltaSkinInput input = new DeltaSkinInput(DeltaSkin.Console.GB_GBC, representation(), new Box(0, 300, 400, 600));
        fingers.update(1, input.at(350, 410));
        fingers.update(2, input.at(345, 400));
        fingers.update(3, input.at(80, 370));
        assertEquals(NativeBridge.A | NativeBridge.UP, fingers.mask());
        fingers.release(1);
        assertEquals("Another finger still holds A", NativeBridge.A | NativeBridge.UP, fingers.mask());
        fingers.release(2);
        assertEquals(NativeBridge.UP, fingers.mask());
        fingers.update(3, input.at(130, 470));
        assertEquals("Sliding on the D-pad", NativeBridge.DOWN | NativeBridge.RIGHT, fingers.mask());
        fingers.update(4, input.at(200, 325));
        fingers.update(4, input.at(205, 330));
        assertEquals("Opened once while held", 1, menus[0]);
        fingers.releaseAll();
        assertEquals(0, fingers.mask());
        assertEquals(Integer.valueOf(0), masks.get(masks.size() - 1));
        fingers.update(5, input.at(200, 325));
        assertEquals(2, menus[0]);
    }

    private static DeltaSkin.Representation representation() throws Exception {
        return DeltaSkin.parse(DeltaSkinFixtures.manifest("Test")).portrait(DeltaSkin.Kind.STANDARD);
    }

    private static DeltaSkin.Representation representation(String lastItem) throws Exception {
        return DeltaSkin.parse(DeltaSkinFixtures.manifest("Test").replace("[\"x\"]", lastItem))
                .portrait(DeltaSkin.Kind.STANDARD);
    }
}
