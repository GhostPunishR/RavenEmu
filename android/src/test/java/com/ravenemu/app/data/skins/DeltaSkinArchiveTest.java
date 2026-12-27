package com.ravenemu.app.data.skins;

import com.ravenemu.app.data.skins.DeltaSkinException.Code;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Robolectric only for org.json. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class DeltaSkinArchiveTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test public void aLandscapeRepresentationKeepsItsOwnPdf() throws Exception {
        File root = temporary.newFolder("skins"), work = temporary.newFolder("work");
        File archive = DeltaSkinFixtures.zip(work, "large.deltaskin", DeltaSkinFixtures.landscapeSkin("Large"));
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR)
                .prepare(archive, archive.getName());
        assertTrue(new File(prepared.staging, "assets/standard-portrait.pdf").isFile());
        assertTrue(new File(prepared.staging, "assets/standard-landscape.pdf").isFile());
        assertEquals("standard-landscape.pdf", prepared.metadata.standardLandscape);
        assertNull(prepared.metadata.edgeLandscape);
        assertEquals("PDF 1 1200 600", new String(Files.readAllBytes(
                new File(prepared.staging, "assets/standard-landscape.pdf").toPath()), StandardCharsets.US_ASCII));
        JSONObject stored = new JSONObject(new String(Files.readAllBytes(
                new File(prepared.staging, "metadata.json").toPath()), StandardCharsets.UTF_8));
        assertEquals("standard-landscape.pdf", stored.getString("standardLandscapeAsset"));
        // A landscape PDF at the wrong aspect refuses the whole skin.
        Map<String, byte[]> wrong = DeltaSkinFixtures.landscapeSkin("Large");
        wrong.put("wide.pdf", DeltaSkinFixtures.pdf(1, 800, 600));
        File refused = DeltaSkinFixtures.zip(work, "faux.deltaskin", wrong);
        try {
            new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR).prepare(refused, refused.getName());
            fail("accepted");
        } catch (DeltaSkinException expected) {
            assertNotNull(expected.code);
        }
    }

    /** Some skins name a landscape PDF their archive lacks: the classic
     * controls stand in for it, a missing portrait one still refuses the skin. */
    @Test public void aLandscapeRepresentationWithoutItsPdfIsLeftOut() throws Exception {
        File root = temporary.newFolder("skins"), work = temporary.newFolder("work");
        Map<String, byte[]> entries = DeltaSkinFixtures.landscapeSkin("Large");
        entries.remove("wide.pdf");
        File archive = DeltaSkinFixtures.zip(work, "sans-paysage.deltaskin", entries);
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR)
                .prepare(archive, archive.getName());
        assertEquals("standard-portrait.pdf", prepared.metadata.standardPortrait);
        assertNull(prepared.metadata.standardLandscape);
        assertFalse(new File(prepared.staging, "assets/standard-landscape.pdf").exists());
        DeltaSkinRepository.Installed installed = new DeltaSkinRepository(root).install(prepared, false).skin;
        assertNotNull("It reads back", installed);
        assertNotNull(installed.manifest.landscape(DeltaSkin.Kind.STANDARD));
        assertNull(installed.pdf(DeltaSkin.Kind.STANDARD, true));

        Map<String, byte[]> noPortrait = DeltaSkinFixtures.landscapeSkin("Large");
        noPortrait.remove("skin.pdf");
        assertRefused(root, work, "sans-portrait.deltaskin", noPortrait, Code.RESIZABLE_ASSET_MISSING);
    }

    @Test public void aNintendoDsSkinIsTheDsOwn() throws Exception {
        File root = temporary.newFolder("skins"), work = temporary.newFolder("work");
        File archive = DeltaSkinFixtures.zip(work, "ds.deltaskin", DeltaSkinFixtures.dsSkin("DS"));
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR)
                .prepare(archive, archive.getName());
        assertEquals(DeltaSkin.Console.NDS, prepared.metadata.console);
        assertTrue(prepared.metadata.ignoredInputs.isEmpty());
        assertEquals("standard-portrait.pdf", prepared.metadata.standardPortrait);
    }

    @Test public void anN64SkinKeepsItsSticksOwnPdf() throws Exception {
        File root = temporary.newFolder("skins"), work = temporary.newFolder("work");
        DeltaSkinRepository.Installed installed = DeltaSkinFixtures.installN64(root, work, "N64");
        assertEquals(DeltaSkin.Console.N64, installed.metadata.console);
        File knob = installed.stick(DeltaSkin.Kind.STANDARD, false);
        assertEquals("stick-standard-portrait.pdf", knob.getName());
        assertEquals("PDF 1 90 100", new String(Files.readAllBytes(knob.toPath()), StandardCharsets.US_ASCII));
        assertNull("Its landscape PDF is missing", installed.pdf(DeltaSkin.Kind.STANDARD, true));
        assertNull(installed.stick(DeltaSkin.Kind.STANDARD, true));
        assertFalse(new File(installed.directory, "assets/stick-standard-landscape.pdf").exists());

        // Without its image, or with one that is no PDF, the stick still answers.
        Map<String, byte[]> bare = DeltaSkinFixtures.n64Skin("N64");
        bare.remove("knob.pdf");
        File archive = DeltaSkinFixtures.zip(work, "sans-stick.deltaskin", bare);
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR)
                .prepare(archive, archive.getName());
        DeltaSkinRepository.Installed replaced = new DeltaSkinRepository(root).install(prepared, true).skin;
        assertNotNull(replaced.manifest.portrait(DeltaSkin.Kind.STANDARD).stick());
        assertNull(replaced.stick(DeltaSkin.Kind.STANDARD, false));
        Map<String, byte[]> picture = DeltaSkinFixtures.n64Skin("N64");
        picture.put("knob.png", picture.remove("knob.pdf"));
        picture.put("info.json", DeltaSkinFixtures.n64Manifest("N64").replace("knob.pdf", "knob.png")
                .getBytes(StandardCharsets.UTF_8));
        archive = DeltaSkinFixtures.zip(work, "png.deltaskin", picture);
        prepared = new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR).prepare(archive, archive.getName());
        assertFalse(new File(prepared.staging, "assets/stick-standard-portrait.pdf").exists());

        Map<String, byte[]> damaged = DeltaSkinFixtures.n64Skin("N64");
        damaged.put("knob.pdf", new byte[]{9, 9});
        assertRefused(root, work, "stick-abime.deltaskin", damaged, Code.PDF_INVALID);
    }

    @Test public void aCheckedSkinWaitsInStagingUnderFixedNames() throws Exception {
        File root = temporary.newFolder("skins"), work = temporary.newFolder("work");
        Map<String, byte[]> entries = DeltaSkinFixtures.skin(DeltaSkinFixtures.manifest("Test"));
        entries.put("__MACOSX/._skin.pdf", new byte[]{1});
        entries.put(".DS_Store", new byte[]{2});
        File archive = DeltaSkinFixtures.zip(work, "Mon skin.DELTASKIN", entries);
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR, () -> 42L)
                .prepare(archive, archive.getName());

        assertEquals(new File(root, ".staging"), prepared.staging.getParentFile());
        assertTrue(new File(prepared.staging, "skin.deltaskin").isFile());
        assertTrue(new File(prepared.staging, "info.json").isFile());
        assertTrue(new File(prepared.staging, "assets/standard-portrait.pdf").isFile());
        assertFalse("Only the PDFs are extracted", new File(prepared.staging, "assets/.DS_Store").exists());
        DeltaSkinRepository.Metadata metadata = prepared.metadata;
        assertEquals(DeltaSkinArchive.storageKey(DeltaSkinFixtures.IDENTIFIER), metadata.storageKey);
        assertEquals(DeltaSkin.Console.GB_GBC, metadata.console);
        assertEquals("standard-portrait.pdf", metadata.standardPortrait);
        assertNull(metadata.edgePortrait);
        assertEquals(42L, metadata.importedAt);
        assertEquals(archive.length(), metadata.archiveSize);
        assertEquals(DeltaSkinArchive.sha256(archive), metadata.archiveSha256);
        JSONObject stored = new JSONObject(new String(Files.readAllBytes(
                new File(prepared.staging, "metadata.json").toPath()), StandardCharsets.UTF_8));
        assertEquals("x", stored.getJSONArray("ignoredInputs").getString(0));
    }

    @Test public void unsafeArchivesAreRefusedAndLeaveNothingBehind() throws Exception {
        File root = temporary.newFolder("skins"), work = temporary.newFolder("work");
        String manifest = DeltaSkinFixtures.manifest("Test");
        assertRefused(root, work, "skin.zip", DeltaSkinFixtures.skin(manifest), Code.INVALID_EXTENSION);

        Map<String, byte[]> traversal = DeltaSkinFixtures.skin(manifest);
        traversal.put("../evil.pdf", new byte[]{1});
        assertRefused(root, work, "a.deltaskin", traversal, Code.UNSAFE_ARCHIVE_PATH);

        Map<String, byte[]> folder = DeltaSkinFixtures.skin(manifest);
        folder.put("dossier/", null);
        assertRefused(root, work, "b.deltaskin", folder, Code.UNSAFE_ARCHIVE_PATH);

        Map<String, byte[]> nested = DeltaSkinFixtures.skin(manifest);
        nested.put("autre.zip", DeltaSkinFixtures.nestedZip());
        assertRefused(root, work, "c.deltaskin", nested, Code.NESTED_ARCHIVE);

        Map<String, byte[]> disguised = DeltaSkinFixtures.skin(manifest);
        disguised.put("donnees.bin", DeltaSkinFixtures.nestedZip());
        assertRefused(root, work, "d.deltaskin", disguised, Code.NESTED_ARCHIVE);

        Map<String, byte[]> twice = DeltaSkinFixtures.skin(manifest);
        twice.put("INFO.JSON", manifest.getBytes(StandardCharsets.UTF_8));
        assertRefused(root, work, "e.deltaskin", twice, Code.MANIFEST_DUPLICATE);

        Map<String, byte[]> none = new LinkedHashMap<>();
        none.put("skin.pdf", DeltaSkinFixtures.pdf(1, 800, 600));
        assertRefused(root, work, "f.deltaskin", none, Code.MANIFEST_MISSING);

        Map<String, byte[]> many = DeltaSkinFixtures.skin(manifest);
        for (int i = 0; i < 63; i++) many.put("extra" + i + ".txt", new byte[]{1});
        assertRefused(root, work, "g.deltaskin", many, Code.TOO_MANY_ENTRIES);

        Map<String, byte[]> bomb = DeltaSkinFixtures.skin(manifest);
        bomb.put("zeros.bin", DeltaSkinFixtures.zeros(2 * 1024 * 1024));
        assertRefused(root, work, "h.deltaskin", bomb, Code.DECOMPRESSED_TOO_LARGE);

        Map<String, byte[]> noPdf = new LinkedHashMap<>();
        noPdf.put("info.json", manifest.getBytes(StandardCharsets.UTF_8));
        assertRefused(root, work, "i.deltaskin", noPdf, Code.RESIZABLE_ASSET_MISSING);

        Map<String, byte[]> pages = DeltaSkinFixtures.skin(manifest);
        pages.put("skin.pdf", DeltaSkinFixtures.pdf(2, 800, 600));
        assertRefused(root, work, "j.deltaskin", pages, Code.PDF_MULTIPLE_PAGES);

        Map<String, byte[]> aspect = DeltaSkinFixtures.skin(manifest);
        aspect.put("skin.pdf", DeltaSkinFixtures.pdf(1, 800, 800));
        assertRefused(root, work, "k.deltaskin", aspect, Code.PDF_INVALID);

        Map<String, byte[]> unreadable = DeltaSkinFixtures.skin(manifest);
        unreadable.put("skin.pdf", new byte[]{9, 9});
        assertRefused(root, work, "l.deltaskin", unreadable, Code.PDF_INVALID);

        Map<String, byte[]> latin = DeltaSkinFixtures.skin(manifest);
        latin.put("info.json", new byte[]{'{', (byte) 0xe9, '}'});
        assertRefused(root, work, "m.deltaskin", latin, Code.MALFORMED_JSON);

        File link = DeltaSkinFixtures.zip(work, "n.deltaskin", DeltaSkinFixtures.skin(manifest));
        DeltaSkinFixtures.markSymbolicLink(link, "skin.pdf");
        assertRefused(root, link, Code.SYMBOLIC_LINK);

        File text = new File(work, "o.deltaskin");
        Files.write(text.toPath(), "pas une archive".getBytes(StandardCharsets.US_ASCII));
        assertRefused(root, text, Code.NOT_A_ZIP);

        File[] staged = new File(root, ".staging").listFiles();
        assertTrue("No staging folder left after a refusal", staged == null || staged.length == 0);
    }

    private static void assertRefused(File root, File work, String name, Map<String, byte[]> entries, Code expected)
            throws Exception {
        assertRefused(root, DeltaSkinFixtures.zip(work, name, entries), expected);
    }

    private static void assertRefused(File root, File archive, Code expected) {
        try {
            new DeltaSkinArchive(root, DeltaSkinFixtures.INSPECTOR).prepare(archive, archive.getName());
            fail("accepted: " + archive.getName());
        } catch (DeltaSkinException error) {
            assertEquals(archive.getName(), expected, error.code);
        }
    }
}
