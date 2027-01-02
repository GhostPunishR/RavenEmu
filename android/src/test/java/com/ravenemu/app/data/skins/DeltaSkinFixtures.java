package com.ravenemu.app.data.skins;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Skins made by the tests: no real skin, no real PDF. A fake "PDF" says its
 * page count and size in text, and the fake inspector reads it back. */
public final class DeltaSkinFixtures {
    public static final String IDENTIFIER = "com.ravenemu.tests.skin";
    /** The portrait mapping size; the fake PDF keeps its aspect. */
    public static final double WIDTH = 400, HEIGHT = 300;

    private DeltaSkinFixtures() {}

    public static final DeltaSkinArchive.PdfInspector INSPECTOR = pdf -> {
        String[] parts = new String(Files.readAllBytes(pdf.toPath()), StandardCharsets.US_ASCII).trim().split(" ");
        if (parts.length != 4 || !parts[0].equals("PDF")) throw new IOException("pas un PDF de test");
        return new DeltaSkinArchive.PdfInfo(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                Integer.parseInt(parts[3]));
    };

    public static byte[] pdf(int pages, int width, int height) {
        return ("PDF " + pages + " " + width + " " + height).getBytes(StandardCharsets.US_ASCII);
    }

    /** A GB/GBC skin: a D-pad, A (with a wider touch area), B, Start+Select, a
     * menu button, and an "x" RavenCore does not have. */
    public static String manifest(String name, String console) {
        return "{\"name\":\"" + name + "\",\"identifier\":\"" + IDENTIFIER + "\",\"gameTypeIdentifier\":\""
                + console + "\",\"debug\":false,\"representations\":{\"iphone\":{\"standard\":{\"portrait\":"
                + representation("skin.pdf") + "}}}}";
    }

    public static String manifest(String name) {
        return manifest(name, DeltaSkin.Console.GB_GBC.gameType);
    }

    /** The same skin with a standard landscape representation (600 × 300, wide.pdf):
     * D-pad, A and menu, and the picture in the screen's output frame. */
    public static String landscapeManifest(String name) {
        return manifest(name).replace("{\"portrait\":" + representation("skin.pdf") + "}",
                "{\"portrait\":" + representation("skin.pdf") + ",\"landscape\":" + landscape() + "}");
    }

    static String landscape() {
        return "{\"assets\":{\"resizable\":\"wide.pdf\"},\"mappingSize\":{\"width\":600,\"height\":300},"
                + "\"screens\":[{\"outputFrame\":{\"x\":150,\"y\":30,\"width\":300,\"height\":240}}],"
                + "\"items\":["
                + "{\"inputs\":{\"up\":\"up\",\"down\":\"down\",\"left\":\"left\",\"right\":\"right\"},"
                + "\"frame\":{\"x\":15,\"y\":90,\"width\":120,\"height\":120}},"
                + "{\"inputs\":[\"a\"],\"frame\":{\"x\":510,\"y\":120,\"width\":60,\"height\":60}},"
                + "{\"inputs\":[\"menu\"],\"frame\":{\"x\":275,\"y\":272,\"width\":50,\"height\":25}}]}";
    }

    /** The landscape skin's entries: both PDFs at their mapping's aspect. */
    public static Map<String, byte[]> landscapeSkin(String name) {
        Map<String, byte[]> entries = skin(landscapeManifest(name));
        entries.put("wide.pdf", pdf(1, 1200, 600));
        return entries;
    }

    /** An installed skin with a landscape representation. */
    public static DeltaSkinRepository.Installed installLandscape(File root, File work, String name) throws Exception {
        File archive = zip(work, name.replace(' ', '_') + "-wide.deltaskin", landscapeSkin(name));
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, INSPECTOR).prepare(archive, archive.getName());
        return new DeltaSkinRepository(root).install(prepared, true).skin;
    }

    public static final String DS_IDENTIFIER = "com.ravenemu.tests.ds-skin";

    /** A Nintendo DS skin made as Delta's: the whole screen (320 × 568), the
     * two screens in its gameScreenFrame at the top, a D-pad, A, X, Y, L, R,
     * the menu, and a touch screen over the lower screen's place. */
    public static String dsManifest(String name) {
        return "{\"name\":\"" + name + "\",\"identifier\":\"" + DS_IDENTIFIER + "\",\"gameTypeIdentifier\":\""
                + DeltaSkin.Console.NDS.gameType + "\",\"debug\":false,\"representations\":{\"iphone\":{"
                + "\"standard\":{\"portrait\":{\"assets\":{\"resizable\":\"ds.pdf\"},"
                + "\"mappingSize\":{\"width\":320,\"height\":568},"
                + "\"gameScreenFrame\":{\"x\":0,\"y\":0,\"width\":320,\"height\":328},\"items\":["
                + "{\"inputs\":{\"up\":\"up\",\"down\":\"down\",\"left\":\"left\",\"right\":\"right\"},"
                + "\"frame\":{\"x\":6,\"y\":384,\"width\":132,\"height\":132}},"
                + "{\"inputs\":[\"a\"],\"frame\":{\"x\":250,\"y\":424,\"width\":51,\"height\":51}},"
                + "{\"inputs\":[\"x\"],\"frame\":{\"x\":203,\"y\":378,\"width\":51,\"height\":51}},"
                + "{\"inputs\":[\"y\"],\"frame\":{\"x\":159,\"y\":424,\"width\":51,\"height\":51}},"
                + "{\"inputs\":[\"l\"],\"frame\":{\"x\":0,\"y\":328,\"width\":97,\"height\":29}},"
                + "{\"inputs\":[\"r\"],\"frame\":{\"x\":224,\"y\":328,\"width\":97,\"height\":29}},"
                + "{\"inputs\":[\"menu\"],\"frame\":{\"x\":8,\"y\":533,\"width\":21,\"height\":21}},"
                + "{\"inputs\":{\"x\":\"touchScreenX\",\"y\":\"touchScreenY\"},"
                + "\"frame\":{\"x\":51,\"y\":164,\"width\":218,\"height\":164}}]}}}}}";
    }

    /** Its edge-to-edge kind, 320 × 693: taller screens, L and R across their
     * bottom edge, the touch screen the whole lower one, the other buttons
     * as far below as the skin is taller. */
    public static String dsEdgeManifest(String name) {
        return dsManifest(name).replace("\"standard\"", "\"edgeToEdge\"")
                .replace("\"height\":568}", "\"height\":693}")
                .replace("\"width\":320,\"height\":328}", "\"width\":320,\"height\":480}")
                .replace("\"y\":384", "\"y\":509").replace("\"y\":424", "\"y\":549")
                .replace("\"y\":378", "\"y\":503").replace("\"y\":533", "\"y\":658")
                .replace("\"x\":0,\"y\":328", "\"x\":0,\"y\":463")
                .replace("\"x\":224,\"y\":328", "\"x\":224,\"y\":463")
                .replace("{\"x\":51,\"y\":164,\"width\":218,\"height\":164}",
                        "{\"x\":0,\"y\":240,\"width\":320,\"height\":240}");
    }

    public static Map<String, byte[]> dsSkin(String name) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("info.json", dsManifest(name).getBytes(StandardCharsets.UTF_8));
        entries.put("ds.pdf", pdf(1, 640, 1136));
        return entries;
    }

    /** An installed Nintendo DS skin. */
    public static DeltaSkinRepository.Installed installDs(File root, File work, String name) throws Exception {
        File archive = zip(work, name.replace(' ', '_') + "-ds.deltaskin", dsSkin(name));
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, INSPECTOR).prepare(archive, archive.getName());
        return new DeltaSkinRepository(root).install(prepared, true).skin;
    }

    /** An installed Nintendo DS skin with its edge-to-edge kind alone. */
    public static DeltaSkinRepository.Installed installDsEdge(File root, File work, String name) throws Exception {
        Map<String, byte[]> entries = dsSkin(name);
        entries.put("info.json", dsEdgeManifest(name).getBytes(StandardCharsets.UTF_8));
        entries.put("ds.pdf", pdf(1, 640, 1386));
        File archive = zip(work, name.replace(' ', '_') + "-ds-edge.deltaskin", entries);
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, INSPECTOR).prepare(archive, archive.getName());
        return new DeltaSkinRepository(root).install(prepared, true).skin;
    }

    public static final String N64_IDENTIFIER = "com.ravenemu.tests.n64-skin";

    /** A Nintendo 64 skin made as Delta's, 320 × 320 under the picture: an
     * analog stick whose moving part is its own PDF, a D-pad just below it,
     * every button of the console, and a landscape representation whose PDF
     * the archive lacks. */
    public static String n64Manifest(String name) {
        String items = "\"mappingSize\":{\"width\":320,\"height\":320},\"items\":["
                + "{\"thumbstick\":{\"name\":\"knob.pdf\",\"width\":90,\"height\":100},\"inputs\":{\"up\":\"analogStickUp\","
                + "\"down\":\"analogStickDown\",\"left\":\"analogStickLeft\",\"right\":\"analogStickRight\"},"
                + "\"frame\":{\"x\":40,\"y\":60,\"width\":80,\"height\":80},"
                + "\"extendedEdges\":{\"top\":20,\"bottom\":60,\"left\":20,\"right\":20}},"
                + "{\"inputs\":{\"up\":\"up\",\"down\":\"down\",\"left\":\"left\",\"right\":\"right\"},"
                + "\"frame\":{\"x\":20,\"y\":180,\"width\":120,\"height\":120}}";
        String[] buttons = {"a", "b", "z", "l", "r", "start", "menu", "cUp", "cDown", "cLeft", "cRight"};
        int[][] places = {{250, 110}, {190, 90}, {230, 50}, {0, 0}, {280, 0}, {145, 150}, {145, 20}, {220, 180}, {220, 260},
                {180, 220}, {260, 220}};
        StringBuilder all = new StringBuilder(items);
        for (int i = 0; i < buttons.length; i++)
            all.append(",{\"inputs\":[\"").append(buttons[i]).append("\"],\"frame\":{\"x\":").append(places[i][0])
                    .append(",\"y\":").append(places[i][1]).append(",\"width\":36,\"height\":36}}");
        return "{\"name\":\"" + name + "\",\"identifier\":\"" + N64_IDENTIFIER + "\",\"gameTypeIdentifier\":\""
                + DeltaSkin.Console.N64.gameType + "\",\"debug\":false,\"representations\":{\"iphone\":{\"standard\":{"
                + "\"portrait\":{\"assets\":{\"resizable\":\"n64.pdf\"}," + all + "]},"
                + "\"landscape\":{\"assets\":{\"resizable\":\"absent.pdf\"}," + all + "]}}}}}";
    }

    public static Map<String, byte[]> n64Skin(String name) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("knob.pdf", pdf(1, 90, 100));
        entries.put("n64.pdf", pdf(1, 1000, 1000));
        entries.put("info.json", n64Manifest(name).getBytes(StandardCharsets.UTF_8));
        return entries;
    }

    /** An installed Nintendo 64 skin. */
    public static DeltaSkinRepository.Installed installN64(File root, File work, String name) throws Exception {
        File archive = zip(work, name.replace(' ', '_') + "-n64.deltaskin", n64Skin(name));
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, INSPECTOR).prepare(archive, archive.getName());
        return new DeltaSkinRepository(root).install(prepared, true).skin;
    }

    static String representation(String pdf) {
        return "{\"assets\":{\"resizable\":\"" + pdf + "\"},\"mappingSize\":{\"width\":400,\"height\":300},"
                + "\"extendedEdges\":{\"top\":5,\"bottom\":5,\"left\":5,\"right\":5},\"items\":["
                + "{\"inputs\":{\"up\":\"up\",\"down\":\"down\",\"left\":\"left\",\"right\":\"right\"},"
                + "\"frame\":{\"x\":20,\"y\":60,\"width\":120,\"height\":120}},"
                + "{\"inputs\":[\"a\"],\"frame\":{\"x\":320,\"y\":80,\"width\":60,\"height\":60},"
                + "\"extendedEdges\":{\"left\":15}},"
                + "{\"inputs\":[\"b\"],\"frame\":{\"x\":240,\"y\":130,\"width\":60,\"height\":60}},"
                + "{\"inputs\":[\"menu\"],\"frame\":{\"x\":175,\"y\":10,\"width\":50,\"height\":30}},"
                + "{\"inputs\":[\"start\",\"select\"],\"frame\":{\"x\":175,\"y\":240,\"width\":50,\"height\":30}},"
                + "{\"inputs\":[\"x\"],\"frame\":{\"x\":360,\"y\":10,\"width\":20,\"height\":20}}]}";
    }

    /** The entries in this order, stored or deflated by the default. */
    public static File zip(File folder, String fileName, Map<String, byte[]> entries) throws IOException {
        File archive = new File(folder, fileName);
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(archive))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                if (entry.getValue() != null) zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return archive;
    }

    public static Map<String, byte[]> skin(String manifest) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("info.json", manifest.getBytes(StandardCharsets.UTF_8));
        entries.put("skin.pdf", pdf(1, 800, 600));
        return entries;
    }

    /** A checked, installed skin in this root. */
    public static DeltaSkinRepository.Installed install(File root, File work, String name) throws Exception {
        File archive = zip(work, name.replace(' ', '_') + ".deltaskin", skin(manifest(name)));
        DeltaSkinArchive.Prepared prepared = new DeltaSkinArchive(root, INSPECTOR).prepare(archive, archive.getName());
        DeltaSkinRepository.Result result = new DeltaSkinRepository(root).install(prepared, true);
        return result.skin;
    }

    /** The central directory's entry made a Unix symbolic link. */
    public static void markSymbolicLink(File archive, String name) throws IOException {
        byte[] bytes = Files.readAllBytes(archive.toPath());
        byte[] wanted = name.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i + 46 + wanted.length <= bytes.length; i++) {
            if (bytes[i] != 0x50 || bytes[i + 1] != 0x4b || bytes[i + 2] != 1 || bytes[i + 3] != 2) continue;
            int nameLength = (bytes[i + 28] & 0xff) | (bytes[i + 29] & 0xff) << 8;
            if (nameLength != wanted.length) continue;
            boolean same = true;
            for (int j = 0; j < wanted.length; j++) same &= bytes[i + 46 + j] == wanted[j];
            if (!same) continue;
            bytes[i + 5] = 3;                                  // made by Unix
            int mode = 0xa1ff;                                 // lrwxrwxrwx
            bytes[i + 40] = (byte) mode;
            bytes[i + 41] = (byte) (mode >> 8);
        }
        Files.write(archive.toPath(), bytes);
    }

    public static byte[] zeros(int size) { return new byte[size]; }

    public static byte[] nestedZip() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("x"));
            zip.write(1);
            zip.closeEntry();
        }
        return out.toByteArray();
    }
}
