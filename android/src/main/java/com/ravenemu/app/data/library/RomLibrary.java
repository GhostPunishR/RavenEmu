package com.ravenemu.app.data.library;
import com.ravenemu.app.data.saves.SaveRepository;

import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.text.Normalizer;

/** Offline-only ROM catalogue in this preview app's private files directory.
 * User-imported ROM bytes are copied; no persistent SAF URI access is needed.
 * The catalogue never reads or modifies the existing RavenEmu beta library. */
public final class RomLibrary {
    public static final int MAX_ROM_BYTES = 64 * 1024 * 1024;
    public static final int MAX_GAMES = 256;
    private static final int MAX_INDEX_BYTES = 256 * 1024;
    /** One index for every Activity: a recreated library starts its own
     * executor while the old one may still be importing a folder, so each
     * read, and each read-modify-write, of index.json holds this lock. */
    private static final Object INDEX = new Object();

    public static final class Entry {
        public final String key, title, system, cartridgeTitle;
        public final int size;
        public Entry(String key, String title, String system, int size) {
            this(key, title, system, size, "");
        }
        public Entry(String key, String title, String system, int size, String cartridgeTitle) {
            this.key = key;
            this.title = title;
            this.system = system;
            this.size = size;
            this.cartridgeTitle = cartridgeTitle == null ? "" : cartridgeTitle;
        }
        public String label() {
            return system.toUpperCase(Locale.ROOT) + "  ·  " + title +
                    (cartridgeTitle.isEmpty() ||
                     cartridgeTitle.equalsIgnoreCase(title) ? ""
                     : "\nEn-tête : " + cartridgeTitle);
        }
    }

    public enum SortOrder { TITLE_ASC, TITLE_DESC, SYSTEM }

    /** Query is pure Java and works with both older and newer index formats. */
    public static List<Entry> query(List<Entry> entries, String text, String system,
                             SortOrder order) {
        String needle = normalize(text == null ? "" : text.trim());
        String platform = system == null ? "" : system.toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (!platform.isEmpty() && !platform.equals(entry.system)) continue;
            if (!needle.isEmpty() &&
                !normalize(entry.title).contains(needle) &&
                !normalize(entry.cartridgeTitle).contains(needle)) continue;
            result.add(entry);
        }
        Comparator<Entry> title = Comparator.comparing(
                e -> normalize(e.title), String.CASE_INSENSITIVE_ORDER);
        Comparator<Entry> comparison = order == SortOrder.SYSTEM
                ? Comparator.comparing((Entry e) -> e.system).thenComparing(title)
                : order == SortOrder.TITLE_DESC ? title.reversed() : title;
        result.sort(comparison.thenComparing(e -> e.key));
        return result;
    }

    private static String normalize(String value) {
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD);
        return ascii.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private RomLibrary() {}

    public static String detectSystem(String name) {
        if (name == null) return null;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".gba")) return "gba";
        if (lower.endsWith(".gbc")) return "gbc";
        if (lower.endsWith(".gb") || lower.endsWith(".sgb")) return "gb";
        return null;
    }

    public static String safeTitle(String name) {
        if (name == null) return "Jeu";
        String title = name.replace('\\', '/');
        title = title.substring(title.lastIndexOf('/') + 1).trim();
        // A title is display-only; reject controls and restrict length.
        title = title.replaceAll("[\\p{Cntrl}]", "");
        return title.isEmpty() ? "Jeu" :
                title.substring(0, Math.min(title.length(), 128));
    }

    /** The last (…) or […] group of a name, and what is inside. */
    private static final Pattern LAST_GROUP = Pattern.compile("\\s*([(\\[])([^()\\[\\]]*)[)\\]]\\s*$");
    private static final Pattern GAME_EXTENSION = Pattern.compile("(?i)\\.(gb|gbc|sgb|cgb|gba|agb)$");
    /** What No-Intro and GoodTools put in parentheses after a game's name:
     * regions, languages, revisions, versions and editions. */
    private static final Pattern NAME_TAG = Pattern.compile("(?i)(usa|europe|japan|world|france|germany|spain|"
            + "italy|netherlands|sweden|norway|denmark|finland|australia|korea|china|taiwan|hong kong|asia|brazil|"
            + "canada|uk|russia|poland|portugal|greece|scandinavia|latin america|mexico|belgium|switzerland|austria|"
            + "unknown|rev\\s*[0-9a-z.]+|v\\s*\\d+(\\.\\d+)*[a-z]?|beta\\s*\\d*|proto(type)?\\s*\\d*|demo|"
            + "sample|kiosk|promo|debug|alt\\s*\\d*|unl|pirate|hack|aftermarket|homebrew|virtual console|"
            + "sgb enhanced|gb compatible|rumble version|np|[a-z]{2}(-[a-z]{2,4})?)");

    /** The game's name for the player's bar: the file's title without its
     * extension, nor the tags No-Intro and GoodTools put after the name
     * ("Dragon Warrior III (USA).gbc" gives "Dragon Warrior III"; "[!]" and
     * the like go too). Parentheses that are part of a name a player wrote
     * stay; a title that is only tags keeps them. */
    public static String displayTitle(String title) {
        if (title == null || title.trim().isEmpty()) return "Jeu";
        String name = GAME_EXTENSION.matcher(title.trim()).replaceFirst("").trim();
        String shown = name;
        for (Matcher group; (group = LAST_GROUP.matcher(shown)).find(); ) {
            if (!"[".equals(group.group(1)) && !onlyTags(group.group(2))) break;
            shown = shown.substring(0, group.start()).trim();
        }
        return shown.isEmpty() ? (name.isEmpty() ? title.trim() : name) : shown;
    }

    private static boolean onlyTags(String inside) {
        if (inside.trim().isEmpty()) return false;
        for (String part : inside.split("[,+]"))
            if (!NAME_TAG.matcher(part.trim()).matches()) return false;
        return true;
    }

    private static File directory(File privateFiles) {
        return new File(privateFiles, "native-library");
    }

    private static File romFile(File files, String key) {
        if (!key.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid ROM key");
        return new File(directory(files), key + ".rom");
    }

    private static File indexFile(File files) {
        return new File(directory(files), "index.json");
    }

    public static List<Entry> list(File files) throws IOException {
        synchronized (INDEX) {
            return readIndex(files);
        }
    }

    private static List<Entry> readIndex(File files) throws IOException {
        File path = indexFile(files);
        if (!path.exists() && !new File(path.getPath() + ".bak").exists())
            return new ArrayList<>();
        AtomicFile index = new AtomicFile(path);
        try (InputStream input = index.openRead();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[4096];
            int n;
            while ((n = input.read(chunk)) != -1) {
                if (output.size() > MAX_INDEX_BYTES - n)
                    throw new IOException("Catalogue trop volumineux");
                output.write(chunk, 0, n);
            }
            JSONArray items = new JSONArray(output.toString("UTF-8"));
            if (items.length() > MAX_GAMES) throw new IOException("Catalogue trop grand");
            List<Entry> entries = new ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.getJSONObject(i);
                String key = item.getString("key");
                String system = item.getString("system");
                String title = item.getString("title");
                String cartridgeTitle = item.optString("cartridgeTitle", "");
                int size = item.getInt("size");
                if (!key.matches("[a-f0-9]{64}") ||
                    !("gb".equals(system) || "gbc".equals(system) || "gba".equals(system)) ||
                    size <= 0 || size > MAX_ROM_BYTES ||
                    title.length() > 128 || title.trim().isEmpty() ||
                    cartridgeTitle.length() > 16)
                    throw new IOException("Entrée de catalogue invalide");
                entries.add(new Entry(key, title, system, size, cartridgeTitle));
            }
            Collections.sort(entries, Comparator.comparing(e -> e.title.toLowerCase(Locale.ROOT)));
            return entries;
        } catch (JSONException error) {
            throw new IOException("Catalogue illisible", error);
        }
    }

    private static void atomicWrite(File path, byte[] bytes) throws IOException {
        File parent = path.getParentFile();
        // mkdirs() is false when another thread just made it: look again after.
        if (!parent.mkdirs() && !parent.isDirectory())
            throw new IOException("Répertoire inaccessible");
        AtomicFile atomic = new AtomicFile(path);
        FileOutputStream stream = atomic.startWrite();
        try {
            stream.write(bytes);
            atomic.finishWrite(stream);
        } catch (IOException | RuntimeException error) {
            atomic.failWrite(stream);
            throw error;
        }
    }

    public static Entry importRom(File files, String name, byte[] rom) throws IOException {
        ImportResult result = storeRom(files, name, rom);
        if (result == null) throw new IOException("Bibliothèque complète");
        return result.entry;
    }

    enum Change { ADDED, REPAIRED, DUPLICATE }

    static final class ImportResult {
        final Entry entry;
        final Change change;

        ImportResult(Entry entry, Change change) {
            this.entry = entry;
            this.change = change;
        }
    }

    /** Null when a new entry cannot fit. A full catalogue still allows repairs. */
    static ImportResult storeRom(File files, String name, byte[] rom) throws IOException {
        String system = detectSystem(name);
        if (system == null || rom == null || rom.length == 0 || rom.length > MAX_ROM_BYTES)
            throw new IOException("ROM GB/GBC/GBA non valide");
        String key = SaveRepository.keyFor(system, rom);
        synchronized (INDEX) {
            return addToIndex(files, name, rom, system, key);
        }
    }

    private static ImportResult addToIndex(File files, String name, byte[] rom, String system, String key)
            throws IOException {
        List<Entry> games = readIndex(files);
        File path = romFile(files, key);
        for (Entry existing : games) {
            if (!existing.key.equals(key)) continue;
            if (existing.size != rom.length || !existing.system.equals(system))
                throw new IOException("Entrée de catalogue incohérente");
            if (matches(path, rom)) return new ImportResult(existing, Change.DUPLICATE);
            atomicWrite(path, rom);
            if (!matches(path, rom)) throw new IOException("Réparation de la ROM impossible");
            return new ImportResult(existing, Change.REPAIRED);
        }
        if (games.size() >= MAX_GAMES) return null;
        if (!matches(path, rom)) atomicWrite(path, rom);
        Entry added = new Entry(key, safeTitle(name), system, rom.length,
                RomMetadata.cartridgeTitle(system, rom));
        games.add(added);
        JSONArray json = new JSONArray();
        for (Entry entry : games) {
            JSONObject item = new JSONObject();
            try {
                item.put("key", entry.key);
                item.put("title", entry.title);
                item.put("system", entry.system);
                item.put("size", entry.size);
                item.put("cartridgeTitle", entry.cartridgeTitle);
            } catch (JSONException error) {
                throw new IOException("Indexation impossible", error);
            }
            json.put(item);
        }
        byte[] metadata = json.toString().getBytes(StandardCharsets.UTF_8);
        if (metadata.length > MAX_INDEX_BYTES) throw new IOException("Catalogue trop volumineux");
        atomicWrite(indexFile(files), metadata);
        return new ImportResult(added, Change.ADDED);
    }

    /** Compare against the bytes that produced the key without allocating a second ROM. */
    private static boolean matches(File path, byte[] rom) throws IOException {
        if (!path.isFile() || path.length() != rom.length) return false;
        try (InputStream input = new java.io.FileInputStream(path)) {
            byte[] buffer = new byte[16 * 1024];
            int offset = 0;
            while (offset < rom.length) {
                int count = input.read(buffer, 0, Math.min(buffer.length, rom.length - offset));
                if (count < 0) return false;
                for (int i = 0; i < count; i++)
                    if (buffer[i] != rom[offset++]) return false;
            }
            return input.read() == -1;
        }
    }

    public static byte[] readRom(File files, Entry entry) throws IOException {
        File path = romFile(files, entry.key);
        if (!path.isFile() || path.length() != entry.size || entry.size > MAX_ROM_BYTES)
            throw new IOException("ROM absente ou modifiée");
        byte[] bytes = new byte[entry.size];
        try (InputStream input = new java.io.FileInputStream(path)) {
            int offset = 0;
            while (offset < bytes.length) {
                int n = input.read(bytes, offset, bytes.length - offset);
                if (n < 0) throw new IOException("ROM tronquée");
                offset += n;
            }
            if (input.read() != -1) throw new IOException("ROM modifiée");
        }
        if (!SaveRepository.keyFor(entry.system, bytes).equals(entry.key))
            throw new IOException("Empreinte de ROM incorrecte");
        return bytes;
    }
}
