package com.ravenemu.app.data.skins;

import com.ravenemu.app.data.skins.DeltaSkin.Console;
import com.ravenemu.app.data.skins.DeltaSkin.Kind;
import com.ravenemu.app.data.skins.DeltaSkinException.Code;

import java.util.Arrays;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Robolectric only for org.json. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class DeltaSkinTest {
    @Test public void theManifestReadsLikeTheBetasAndKeepsUnknownInputsAside() throws Exception {
        DeltaSkin.Manifest manifest = DeltaSkin.parse((char) 0xfeff + DeltaSkinFixtures.manifest("Test"));
        assertEquals("Test", manifest.name);
        assertEquals(DeltaSkinFixtures.IDENTIFIER, manifest.identifier);
        assertNull(manifest.edgePortrait);
        DeltaSkin.Representation portrait = manifest.portrait(Kind.STANDARD);
        assertEquals("skin.pdf", portrait.resizable);
        assertEquals(400, portrait.mapping.width, 0);
        assertEquals(6, portrait.items.size());
        assertTrue(portrait.items.get(0).directional());
        assertEquals("left", portrait.items.get(0).directions.get("left"));
        assertEquals(Arrays.asList("start", "select"), portrait.items.get(4).buttons);
        assertEquals(15, portrait.items.get(1).extendedEdges.left(portrait.extendedEdges), 0);
        assertEquals("An item's missing side is its representation's", 5,
                portrait.items.get(1).extendedEdges.top(portrait.extendedEdges), 0);

        DeltaSkinValidator.Validation validation = DeltaSkinValidator.validate(manifest);
        assertEquals(Console.GB_GBC, validation.console);
        assertEquals(java.util.EnumSet.of(Kind.STANDARD), validation.portraitKinds);
        assertEquals(Arrays.asList("x"), validation.ignoredInputs);
    }

    @Test public void aDsSkinsTouchScreenIsNoDpadAndXYLRAreItsButtons() throws Exception {
        DeltaSkin.Manifest manifest = DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS"));
        DeltaSkin.Representation portrait = manifest.portrait(Kind.STANDARD);
        DeltaSkin.Item touch = portrait.items.get(portrait.items.size() - 1);
        assertTrue(touch.touchScreen);
        assertFalse(touch.directional());
        assertTrue(touch.buttons.isEmpty());
        assertFalse(portrait.items.get(0).touchScreen);
        assertEquals(328, portrait.gameScreenFrame.height, 0);
        DeltaSkinValidator.Validation validation = DeltaSkinValidator.validate(manifest);
        assertEquals(Console.NDS, validation.console);
        assertTrue("X, Y, L and R are the DS's", validation.ignoredInputs.isEmpty());
        // The same items on a Game Boy skin: inputs it does not have, kept aside.
        DeltaSkinValidator.Validation gb = DeltaSkinValidator.validate(DeltaSkin.parse(
                DeltaSkinFixtures.dsManifest("DS").replace(Console.NDS.gameType, Console.GB_GBC.gameType)));
        assertEquals(Arrays.asList("l", "r", "touchScreenX", "touchScreenY", "x", "y"), gb.ignoredInputs);
        // An object of other keys is still a D-pad, which must name its four directions.
        try {
            DeltaSkinValidator.validate(DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS")
                    .replace("\"touchScreenY\"", "\"analogY\"")));
            fail("accepted");
        } catch (DeltaSkinException expected) {
            assertEquals(Code.MISSING_REQUIRED_PROPERTY, expected.code);
        }
    }

    @Test public void anN64SkinsStickIsNoDpadAndTheConsoleHasNoSelect() throws Exception {
        String good = DeltaSkinFixtures.n64Manifest("N64");
        DeltaSkin.Manifest manifest = DeltaSkin.parse(good);
        DeltaSkin.Representation portrait = manifest.portrait(Kind.STANDARD);
        DeltaSkin.Item stick = portrait.stick();
        assertSame(portrait.items.get(0), stick);
        assertEquals("knob.pdf", stick.thumbstick.name);
        assertEquals(100, stick.thumbstick.size.height, 0);
        assertFalse("A D-pad", portrait.items.get(1).stick);
        assertNull(DeltaSkin.parse(DeltaSkinFixtures.dsManifest("DS")).portrait(Kind.STANDARD).stick());
        DeltaSkinValidator.Validation validation = DeltaSkinValidator.validate(manifest);
        assertEquals(Console.N64, validation.console);
        assertTrue(validation.ignoredInputs.isEmpty());
        assertEquals(Arrays.asList("select"), DeltaSkinValidator.validate(DeltaSkin.parse(
                good.replace("[\"start\"]", "[\"select\"]"))).ignoredInputs);
        // The same items on a GBA skin: inputs it does not have, kept aside.
        assertEquals(Arrays.asList("analogStickDown", "analogStickLeft", "analogStickRight", "analogStickUp", "cDown",
                "cLeft", "cRight", "cUp", "z"), DeltaSkinValidator.validate(DeltaSkin.parse(
                good.replace(Console.N64.gameType, Console.GBA.gameType))).ignoredInputs);
        // A stick without an image, or with one the skin could not hold.
        String image = "\"thumbstick\":{\"name\":\"knob.pdf\",\"width\":90,\"height\":100},";
        DeltaSkin.Item bare = DeltaSkin.parse(good.replace(image, "")).portrait(Kind.STANDARD).stick();
        assertNotNull(bare);
        assertNull(bare.thumbstick);
        assertInvalid(Code.INVALID_FRAME, good.replace("\"width\":90,", "\"width\":90000,"));
        assertInvalid(Code.INVALID_FRAME, good.replace("\"width\":90,", "\"width\":0,"));
        assertCode(Code.MISSING_REQUIRED_PROPERTY, good.replace("\"name\":\"knob.pdf\",", ""));
        assertCode(Code.MALFORMED_JSON, good.replace(image, "\"thumbstick\":\"knob.pdf\","));
    }

    @Test public void aMissingPropertyOrAWrongTypeRefusesTheSkin() {
        String good = DeltaSkinFixtures.manifest("Test");
        assertCode(Code.MISSING_REQUIRED_PROPERTY, good.replace("\"debug\":false,", ""));
        assertCode(Code.MISSING_REQUIRED_PROPERTY, good.replace("\"identifier\":\"" + DeltaSkinFixtures.IDENTIFIER + "\",", ""));
        assertCode(Code.MALFORMED_JSON, good.replace("\"debug\":false", "\"debug\":\"non\""));
        assertCode(Code.MALFORMED_JSON, good.replace("\"width\":400", "\"width\":\"400\""));
        assertCode(Code.MALFORMED_JSON, good.replace("[\"a\"]", "[1]"));
        assertCode(Code.MALFORMED_JSON, good.replace("[\"a\"]", "12"));
        assertCode(Code.MALFORMED_JSON, "{pas du json");
        assertCode(Code.MISSING_REQUIRED_PROPERTY, good.replace("\"frame\":{\"x\":320", "\"cadre\":{\"x\":320"));
    }

    @Test public void theValidatorKeepsTheBetasLimits() throws Exception {
        String good = DeltaSkinFixtures.manifest("Test");
        assertInvalid(Code.UNSUPPORTED_CONSOLE, DeltaSkinFixtures.manifest("Test", "com.rileytestut.delta.game.nes"));
        assertInvalid(Code.PORTRAIT_REPRESENTATION_MISSING, good.replace("\"portrait\":", "\"landscape\":"));
        assertInvalid(Code.PORTRAIT_REPRESENTATION_MISSING, good.replace("\"iphone\":", "\"ipad\":"));
        assertInvalid(Code.RESIZABLE_ASSET_MISSING, good.replace("skin.pdf", "../skin.pdf"));
        assertInvalid(Code.RESIZABLE_ASSET_MISSING, good.replace("skin.pdf", "dossier/skin.pdf"));
        assertInvalid(Code.RESIZABLE_ASSET_MISSING, good.replace("skin.pdf", "skin.png"));
        assertInvalid(Code.INVALID_MAPPING_SIZE, good.replace("\"width\":400,\"height\":300", "\"width\":0,\"height\":300"));
        assertInvalid(Code.INVALID_FRAME, good.replace("\"x\":320,", "\"x\":350,"));
        assertInvalid(Code.INVALID_FRAME, good.replace("\"x\":20,\"y\":60", "\"x\":-1,\"y\":60"));
        assertInvalid(Code.INVALID_NUMBER, good.replace("\"left\":15", "\"left\":-2"));
        assertInvalid(Code.MISSING_REQUIRED_PROPERTY, good.replace(",\"right\":\"right\"}", "}"));
        assertInvalid(Code.MISSING_REQUIRED_PROPERTY, good.replace("[\"b\"]", "[]"));
        assertInvalid(Code.MISSING_REQUIRED_PROPERTY, good.replace("\"name\":\"Test\"", "\"name\":\"  \""));
        // A frame rounded a little past the mapping size (1 %) is kept, as in the beta.
        DeltaSkinValidator.validate(DeltaSkin.parse(good.replace("\"x\":320,\"y\":80,\"width\":60",
                "\"x\":320,\"y\":80,\"width\":83")));
        DeltaSkinValidator.Validation gba = DeltaSkinValidator.validate(DeltaSkin.parse(
                DeltaSkinFixtures.manifest("GBA", Console.GBA.gameType).replace("[\"x\"]", "[\"l\"]")));
        assertEquals(Console.GBA, gba.console);
        assertTrue("L is a GBA button", gba.ignoredInputs.isEmpty());
    }

    @Test public void onlyANameAtTheArchivesRootIsSafe() {
        for (String name : new String[]{"skin.pdf", "Skin Été.pdf", "a..b.pdf"})
            assertTrue(name, DeltaSkinValidator.isSafeRootAssetName(name));
        for (String name : new String[]{"", " ", "..", ".", "/skin.pdf", "\\skin.pdf", "C:skin.pdf", "a/b.pdf",
                "a\\b.pdf", "a∕b.pdf", "a／b.pdf", "a\u0000.pdf", "a\n.pdf"})
            assertFalse(name, DeltaSkinValidator.isSafeRootAssetName(name));
    }

    private static void assertCode(Code expected, String json) {
        try {
            DeltaSkin.parse(json);
            fail("accepted: " + json);
        } catch (DeltaSkinException error) {
            assertEquals(json, expected, error.code);
        }
    }

    private static void assertInvalid(Code expected, String json) throws DeltaSkinException {
        DeltaSkin.Manifest manifest = DeltaSkin.parse(json);
        try {
            DeltaSkinValidator.validate(manifest);
            fail("accepted: " + json);
        } catch (DeltaSkinException error) {
            assertEquals(json, expected, error.code);
        }
    }
}
