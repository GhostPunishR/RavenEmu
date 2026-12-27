package com.ravenemu.app.data.saves;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Robolectric only for org.json, as AwardPolicyTest. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class SaveTransferTest {
    private static final byte[] ROM = new byte[0x180];
    private static final String ROM_SHA = SaveTransfer.sha256(ROM);
    private static final byte[] BATTERY = {1, 2, 3, 4, 5, 6, 7, 8};

    @Test public void aRawSavOrSrmIsTheGamesSaveWhateverItsCase() throws Exception {
        for (String name : new String[]{"Jeu.sav", "Jeu.SRM", "dossier/Jeu.srm"}) {
            SaveTransfer.Payload payload = read(BATTERY, name, null);
            assertTrue(payload.raw);
            assertArrayEquals(BATTERY, payload.battery);
            assertEquals(0, payload.skippedSlots.length);
        }
    }

    @Test public void theNameAndTheContentMustAgreeAndTheSizeStayBounded() {
        refused(BATTERY, "Jeu.txt", null, "Sélectionnez une sauvegarde .sav ou .srm, ou une archive .zip RavenEmu.");
        refused(new byte[0], "Jeu.sav", null, "Le fichier est vide.");
        refused(new byte[]{'P', 'K', 3, 4, 0}, "Jeu.sav", null,
                "Le contenu du fichier ne correspond pas à son extension.");
        refused(BATTERY, "Jeu.zip", ROM_SHA, "Le contenu du fichier ne correspond pas à son extension.");
        refused(new byte[SaveTransfer.MAX_BATTERY + 1], "Jeu.sav", null,
                "Le fichier de sauvegarde est trop volumineux.");
    }

    @Test public void aGamesPackageGivesItsSaveAndNamesTheStatesLeftOut() throws Exception {
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("battery.sav", BATTERY);
        files.put("slot2.state", new byte[]{9});
        files.put("slot2.png", new byte[]{8});
        files.put("slot0.state", new byte[]{7});
        SaveTransfer.Payload payload = read(zip(pkg("", ROM_SHA, files, SaveTransfer.FORMAT)), "Jeu.zip", ROM_SHA);
        assertFalse(payload.raw);
        assertArrayEquals(BATTERY, payload.battery);
        assertArrayEquals(new int[]{1, 3}, payload.skippedSlots);
        // The exact historical generation of the beta stays readable.
        assertArrayEquals(BATTERY, read(zip(pkg("", ROM_SHA, files, "RavenEmu-V3-GB-Saves")), "a.zip", ROM_SHA).battery);
    }

    @Test public void aLibraryArchiveGivesOnlyTheTargetGamesFolder() throws Exception {
        String other = SaveTransfer.sha256(new byte[]{1});
        Map<String, byte[]> theirs = new LinkedHashMap<>(), ours = new LinkedHashMap<>();
        theirs.put("battery.sav", new byte[]{42, 42});
        ours.put("battery.sav", BATTERY);
        Map<String, byte[]> archive = new LinkedHashMap<>(pkg("Autre (abcd1234)/", other, theirs, SaveTransfer.FORMAT));
        archive.putAll(pkg("Jeu (" + ROM_SHA.substring(0, 8) + ")/", ROM_SHA, ours, SaveTransfer.FORMAT));
        assertArrayEquals(BATTERY, read(zip(archive), "RavenEmu-sauvegardes.zip", ROM_SHA).battery);
        refused(zip(pkg("Autre/", other, theirs, SaveTransfer.FORMAT)), "x.zip", ROM_SHA,
                "Cette archive ne contient aucune sauvegarde de ce jeu.");
    }

    @Test public void anotherRomATamperedFileOrAnUnexpectedPathIsRefused() throws Exception {
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("battery.sav", BATTERY);
        refused(zip(pkg("", SaveTransfer.sha256(new byte[]{1}), files, SaveTransfer.FORMAT)), "x.zip", ROM_SHA,
                "Cette sauvegarde appartient à une autre ROM : import refusé.");
        refused(zip(pkg("", ROM_SHA, files, "Autre-Format")), "x.zip", ROM_SHA, "Format de sauvegarde non pris en charge.");

        Map<String, byte[]> tampered = pkg("", ROM_SHA, files, SaveTransfer.FORMAT);
        tampered.put("battery.sav", new byte[]{1, 2, 3});
        refused(zip(tampered), "x.zip", ROM_SHA, "Contrôle d'intégrité échoué pour battery.sav.");

        Map<String, byte[]> extra = pkg("", ROM_SHA, files, SaveTransfer.FORMAT);
        extra.put("rom.gb", ROM);
        refused(zip(extra), "x.zip", ROM_SHA, "Fichier inattendu ou doublon dans l'archive.");
        refused(zip(pkg("../", ROM_SHA, files, SaveTransfer.FORMAT)), "x.zip", ROM_SHA, "Dossier inattendu dans l'archive.");
        refused(zip(pkg("a/b/", ROM_SHA, files, SaveTransfer.FORMAT)), "x.zip", ROM_SHA, "Dossier inattendu dans l'archive.");

        Map<String, byte[]> states = new LinkedHashMap<>();
        states.put("slot0.state", new byte[]{7});
        refused(zip(pkg("", ROM_SHA, states, SaveTransfer.FORMAT)), "x.zip", ROM_SHA,
                "Cette archive ne contient que des états de la bêta, sans sauvegarde du jeu.");
        Map<String, byte[]> orphan = new LinkedHashMap<>(files);
        orphan.put("slot1.png", new byte[]{8});
        refused(zip(pkg("", ROM_SHA, orphan, SaveTransfer.FORMAT)), "x.zip", ROM_SHA,
                "Une miniature ne peut pas exister sans save state.");
    }

    @Test public void aSaveOfAnotherSizeIsReadAsTheCoreReadsIt() {
        byte[] fresh = {9, 9, 9, 9};
        assertArrayEquals("Longer: its first bytes", new byte[]{1, 2, 3, 4},
                SaveTransfer.fit(new byte[]{1, 2, 3, 4, 5, 6}, fresh));
        assertArrayEquals("Shorter: the rest stays the core's", new byte[]{1, 2, 9, 9},
                SaveTransfer.fit(new byte[]{1, 2}, fresh));
        byte[] same = {5, 6, 7, 8};
        assertSame(same, SaveTransfer.fit(same, fresh));
        assertArrayEquals("The core's SRAM is never changed", new byte[]{9, 9, 9, 9}, fresh);
        assertNull("A game without SRAM", SaveTransfer.fit(same, null));
        assertNull(SaveTransfer.fit(same, new byte[0]));
    }

    @Test public void anExportKeepsTheRomsNameForOtherEmulators() {
        assertEquals("Pokémon Cristal.srm", SaveTransfer.exportName("Pokémon Cristal.gbc", SaveTransfer.SRM));
        assertEquals("Jeu.sav", SaveTransfer.exportName("dossier/Jeu.gb", SaveTransfer.SAV));
        assertEquals("Zelda.sav", SaveTransfer.exportName("Ze\u0007lda.gba", SaveTransfer.SAV));
        assertEquals("GameBoy.sav", SaveTransfer.exportName("", "?"));
    }

    @Test public void theLibraryArchiveIsTheBetasAndEachGameReadsItsOwnSaveBack() throws Exception {
        String other = SaveTransfer.sha256(new byte[]{1}), third = SaveTransfer.sha256(new byte[]{2});
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertEquals(3, export(Arrays.asList(
                new SaveTransfer.Game("Jeu.gb", "gb", ROM_SHA, BATTERY),
                new SaveTransfer.Game("dossier/Autre.gbc", "gbc", other, new byte[]{42}),
                new SaveTransfer.Game("Poké:mon?.gba", "gba", third, new byte[]{7})), out));
        byte[] archive = out.toByteArray();
        assertEquals(Arrays.asList(
                "Jeu (" + ROM_SHA.substring(0, 8) + ")/manifest.json", "Jeu (" + ROM_SHA.substring(0, 8) + ")/battery.sav",
                "Autre (" + other.substring(0, 8) + ")/manifest.json", "Autre (" + other.substring(0, 8) + ")/battery.sav",
                "Poké_mon_ (" + third.substring(0, 8) + ")/manifest.json",
                "Poké_mon_ (" + third.substring(0, 8) + ")/battery.sav"), names(archive));
        assertArrayEquals(BATTERY, read(archive, "RavenEmu-sauvegardes.zip", ROM_SHA).battery);
        assertArrayEquals(new byte[]{42}, readSystem(archive, other, "gbc").battery);
        assertArrayEquals(new byte[]{7}, readSystem(archive, third, "gba").battery);
        refused(archive, "x.zip", SaveTransfer.sha256(new byte[]{3}), "Cette archive ne contient aucune sauvegarde de ce jeu.");
    }

    @Test public void aNintendo64GameKeepsItsSaveInTheLibraryArchive() throws Exception {
        String rom = SaveTransfer.sha256(new byte[]{6});
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertEquals(1, export(Collections.singletonList(
                new SaveTransfer.Game("Démo.z64", "n64", rom, new byte[]{6, 4})), out));
        assertArrayEquals(new byte[]{6, 4}, readSystem(out.toByteArray(), rom, "n64").battery);
    }

    @Test public void twoGamesOfTheSameFolderNameStayApart() throws Exception {
        String first = "aaaaaaaa" + String.join("", Collections.nCopies(56, "0"));
        String second = "aaaaaaaa" + String.join("", Collections.nCopies(56, "1"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        export(Arrays.asList(new SaveTransfer.Game("Jeu.gb", "gb", first, new byte[]{1}),
                new SaveTransfer.Game("Jeu.gbc", "gbc", second, new byte[]{2})), out);
        List<String> names = names(out.toByteArray());
        assertEquals("Jeu (aaaaaaaa) 2/manifest.json", names.get(2));
        assertArrayEquals(new byte[]{2}, readSystem(out.toByteArray(), second, "gbc").battery);
        assertEquals("Jeu (aaaaaaaa)", SaveTransfer.libraryFolder(".gb", first));
    }

    @Test public void anEmptyLibraryOrAnInvalidSaveWritesNoArchive() {
        try {
            export(new ArrayList<>(), new ByteArrayOutputStream());
            fail();
        } catch (IOException expected) {
            assertEquals("Aucun jeu de la bibliothèque n'a de sauvegarde à exporter.", expected.getMessage());
        }
        try {
            export(Arrays.asList(new SaveTransfer.Game("Jeu.gb", "gb", ROM_SHA, new byte[0])),
                    new ByteArrayOutputStream());
            fail();
        } catch (IOException expected) {
            assertEquals("Sauvegarde invalide : Jeu.gb.", expected.getMessage());
        }
    }

    @Test public void identicalRomBytesOnTwoPlatformsKeepBothSavesAndStreamInOrder() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int count = SaveTransfer.exportLibrary(Arrays.asList("gb", "gbc", "gba"), system -> {
            if ("gb".equals(system)) return new SaveTransfer.Game("Jeu.gb", system, ROM_SHA, BATTERY);
            assertTrue("The first save must already be written", out.size() > 0);
            if ("gbc".equals(system)) return new SaveTransfer.Game("Jeu.gbc", system, ROM_SHA, new byte[]{42});
            return null;
        }, out);
        assertEquals(2, count);
        byte[] zip = out.toByteArray();
        assertArrayEquals(BATTERY, readSystem(zip, ROM_SHA, "gb").battery);
        assertArrayEquals(new byte[]{42}, readSystem(zip, ROM_SHA, "gbc").battery);
        assertThrows(IOException.class, () -> readSystem(zip, ROM_SHA, "gba"));
    }

    @Test public void ambiguousLegacyFoldersAndWrongSinglePlatformAreRefused() throws Exception {
        Map<String, byte[]> saves = Collections.singletonMap("battery.sav", BATTERY);
        Map<String, byte[]> archive = pkg("A/", ROM_SHA, saves, SaveTransfer.FORMAT);
        archive.putAll(pkg("B/", ROM_SHA, Collections.singletonMap("battery.sav", new byte[]{42}),
                SaveTransfer.FORMAT));
        refused(zip(archive), "x.zip", ROM_SHA, "Plusieurs sauvegardes correspondent à ce jeu : import refusé.");

        Map<String, byte[]> single = pkg("", ROM_SHA, saves, SaveTransfer.FORMAT);
        JSONObject manifest = new JSONObject(new String(single.get("manifest.json"), StandardCharsets.UTF_8));
        single.put("manifest.json", manifest.put("system", "gbc").toString().getBytes(StandardCharsets.UTF_8));
        refused(zip(single), "x.zip", ROM_SHA, "Cette sauvegarde appartient à une autre plateforme.");
    }

    private static int export(List<SaveTransfer.Game> games, ByteArrayOutputStream out) throws IOException {
        return SaveTransfer.exportLibrary(games, game -> game, out);
    }

    private static SaveTransfer.Payload readSystem(byte[] bytes, String sha, String system) throws IOException {
        return SaveTransfer.read(new ByteArrayInputStream(bytes), "x.zip", sha, system);
    }

    private static List<String> names(byte[] archive) throws IOException {
        List<String> names = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) names.add(entry.getName());
        }
        return names;
    }

    private static SaveTransfer.Payload read(byte[] bytes, String name, String sha) throws IOException {
        return SaveTransfer.read(new ByteArrayInputStream(bytes), name, sha, "gb");
    }

    private static void refused(byte[] bytes, String name, String sha, String reason) {
        try {
            read(bytes, name, sha);
            fail("Accepted: " + name);
        } catch (IOException expected) {
            assertEquals(reason, expected.getMessage());
        }
    }

    /** A package laid out as the beta writes one, manifest first. */
    private static Map<String, byte[]> pkg(String folder, String sha, Map<String, byte[]> files, String format)
            throws Exception {
        JSONObject checksums = new JSONObject();
        for (Map.Entry<String, byte[]> file : files.entrySet())
            checksums.put(file.getKey(), SaveTransfer.sha256(file.getValue()));
        JSONObject manifest = new JSONObject().put("format", format).put("version", SaveTransfer.VERSION)
                .put("romSha256", sha).put("entries", checksums);
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put(folder + "manifest.json", manifest.toString().getBytes(StandardCharsets.UTF_8));
        for (Map.Entry<String, byte[]> file : files.entrySet()) entries.put(folder + file.getKey(), file.getValue());
        return entries;
    }

    private static byte[] zip(Map<String, byte[]> entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }
}
