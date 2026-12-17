package com.ravenemu.app.ui.library;

import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.SaveRepository;
import com.ravenemu.app.data.saves.SaveStorage;
import com.ravenemu.app.data.saves.SaveTransfer;
import com.ravenemu.app.ui.common.RavenTheme;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;

/** The game sheet's « Sauvegardes » section, after the beta's
 * GbSaveTransfersUi and SaveTransferSection (RavenEmu 0.8.1): the game's
 * save exported as .sav or .srm, and a .sav, .srm or RavenEmu .zip imported
 * after a review that names what it replaces. File work runs on
 * SaveStorage.IO, after the player's last SRAM write; the host forwards its
 * picker results and saved state. */
final class SaveTransferUi {
    static final int EXPORT_SAVE = 73, IMPORT_SAVE = 74, EXPORT_ALL = 75;
    static final int DANGER = 0xffff928b;
    private static final String[] FORMATS = {SaveTransfer.SAV, SaveTransfer.SRM};
    private static final String[] FORMAT_LABELS = {
            "Fichier .sav (la plupart des émulateurs)", "Fichier .srm (RetroArch)"};

    private final Activity host;
    private final ExecutorService io = SaveStorage.IO;
    private boolean destroyed, busy;
    /** The game a picker was opened for, and the export's extension. */
    private String pendingKey, pendingFormat;
    /** The picker was opened for the whole library's archive. */
    private boolean pendingAll;
    private AlertDialog review;

    /** The colours of the Activity it belongs to (Settings → Interface → Thème). */
    private final RavenTheme theme;

    SaveTransferUi(Activity host, Bundle state) {
        this.theme = RavenTheme.of(host);
        this.host = host;
        if (state != null) {
            pendingKey = state.getString("saves.game");
            pendingFormat = state.getString("saves.format");
            pendingAll = state.getBoolean("saves.all");
        }
    }

    void save(Bundle state) {
        state.putString("saves.game", pendingKey);
        state.putString("saves.format", pendingFormat);
        state.putBoolean("saves.all", pendingAll);
    }

    void destroy() {
        destroyed = true;
        if (review != null) review.dismiss();
    }

    /** Adds the section under the sheet's actions; `close` dismisses the sheet. */
    void addSection(LinearLayout panel, RomLibrary.Entry entry, Runnable close) {
        float density = host.getResources().getDisplayMetrics().density;
        TextView heading = label("Sauvegardes", 16, theme.text);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams top = new LinearLayout.LayoutParams(-1, -2);
        top.topMargin = Math.round(18 * density);
        panel.addView(heading, top);
        panel.addView(label("Transférez votre progression sans exporter la ROM.", 12, theme.muted));
        LinearLayout row = new LinearLayout(host);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = Math.round(6 * density);
        panel.addView(row, rowParams);
        Button export = button("Exporter", density);
        Button load = button("Importer", density);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, Math.round(44 * density), 1);
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(0, Math.round(44 * density), 1);
        second.leftMargin = Math.round(8 * density);
        row.addView(export, half);
        row.addView(load, second);
        export.setOnClickListener(view -> chooseFormat(view, entry, close));
        load.setOnClickListener(view -> {
            if (busy) return;
            close.run();
            pickImport(entry.key);
        });
    }

    private void chooseFormat(View anchor, RomLibrary.Entry entry, Runnable close) {
        if (busy) return;
        PopupMenu menu = new PopupMenu(host, anchor);
        for (int i = 0; i < FORMATS.length; i++) {
            final String format = FORMATS[i];
            // Ids 1 and 2: one per format.
            menu.getMenu().add(0, i + 1, i, FORMAT_LABELS[i]).setOnMenuItemClickListener(item -> {
                close.run();
                startExport(entry, format);
                return true;
            });
        }
        menu.show();
    }

    private void startExport(RomLibrary.Entry entry, String format) {
        busy = true;
        File files = host.getFilesDir();
        io.execute(() -> {
            String problem = null;
            try {
                if (SaveRepository.read(files, entry.key, "srm") == null)
                    problem = "Ce jeu n'a pas encore de sauvegarde.";
            } catch (IOException unreadable) {
                problem = "Export " + format + " impossible : " + unreadable.getMessage();
            }
            final String result = problem;
            ui(() -> {
                busy = false;
                if (result != null) { toast(result); return; }
                pendingKey = entry.key;
                pendingFormat = format;
                Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                create.addCategory(Intent.CATEGORY_OPENABLE);
                create.setType("application/octet-stream");
                create.putExtra(Intent.EXTRA_TITLE, SaveTransfer.exportName(entry.title, format));
                DocumentPicker.start(host, create, EXPORT_SAVE);
            });
        });
    }

    private void pickImport(String key) {
        pendingKey = key;
        pendingFormat = null;
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("*/*");
        pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/octet-stream", "*/*"});
        DocumentPicker.start(host, pick, IMPORT_SAVE);
    }

    /** The host's onActivityResult: true when the request was one of these. */
    boolean onResult(int request, int result, Intent data) {
        if (request != EXPORT_SAVE && request != IMPORT_SAVE && request != EXPORT_ALL) return false;
        String key = pendingKey, format = pendingFormat;
        boolean all = pendingAll;
        pendingKey = null;
        pendingFormat = null;
        pendingAll = false;
        Uri uri = result == Activity.RESULT_OK && data != null ? data.getData() : null;
        if (request == EXPORT_ALL) {
            if (uri != null && all) exportLibrary(uri);
            return true;
        }
        if (uri == null || key == null) return true;
        if (request == EXPORT_SAVE) export(key, format == null ? SaveTransfer.SAV : format, uri);
        else preview(key, uri);
        return true;
    }

    private void export(String key, String format, Uri uri) {
        busy = true;
        File files = host.getFilesDir();
        io.execute(() -> {
            String message;
            try {
                byte[] battery = SaveRepository.read(files, key, "srm");
                if (battery == null) throw new IOException("Ce jeu n'a pas encore de sauvegarde.");
                try (OutputStream out = host.getContentResolver().openOutputStream(uri, "wt")) {
                    if (out == null) throw new IOException("Destination d'export inaccessible.");
                    out.write(battery);
                }
                message = "Fichier " + format + " exporté";
            } catch (IOException | RuntimeException failure) {
                message = "Export " + format + " impossible : " + reason(failure);
            }
            final String result = message;
            ui(() -> { busy = false; toast(result); });
        });
    }

    /** The beta's « Exporter toutes les sauvegardes (.zip) »: each game's
     * SRAM in the beta's library archive, which both apps import. */
    void exportAll() {
        if (busy) return;
        busy = true;
        File files = host.getFilesDir();
        io.execute(() -> {
            String problem = null;
            try {
                if (!hasSave(files))
                    problem = "Aucun jeu de la bibliothèque n'a de sauvegarde à exporter.";
            } catch (IOException unreadable) {
                problem = "Export impossible : " + reason(unreadable);
            }
            final String result = problem;
            ui(() -> {
                busy = false;
                if (result != null) { toast(result); return; }
                pendingAll = true;
                Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                create.addCategory(Intent.CATEGORY_OPENABLE);
                create.setType("application/zip");
                create.putExtra(Intent.EXTRA_TITLE, "RavenEmu-sauvegardes-" + java.time.LocalDate.now() + ".zip");
                DocumentPicker.start(host, create, EXPORT_ALL);
            });
        });
    }

    private void exportLibrary(Uri uri) {
        busy = true;
        File files = host.getFilesDir();
        io.execute(() -> {
            File archive = null;
            List<String> skipped = new ArrayList<>();
            try {
                archive = File.createTempFile("saves-", ".zip", host.getCacheDir());
                int count;
                try {
                    count = SaveTransfer.exportLibrary(RomLibrary.list(files), entry -> {
                        try {
                            byte[] battery = SaveRepository.read(files, entry.key, "srm");
                            if (battery == null) return null;
                            String sha = SaveTransfer.sha256(RomLibrary.readRom(files, entry));
                            return new SaveTransfer.Game(entry.title, entry.system, sha, battery);
                        } catch (IOException unreadable) {
                            skipped.add(RomLibrary.displayTitle(entry.title));
                            return null;
                        }
                    }, Files.newOutputStream(archive.toPath()));
                } catch (SaveTransfer.EmptyLibrary empty) {
                    if (skipped.isEmpty()) throw empty;
                    throw new IOException("Aucune sauvegarde exportable. Jeux illisibles : " + skippedGames(skipped),
                            empty);
                }
                if (skipped.isEmpty()) {
                    copyArchive(uri, archive, count, 0);
                } else {
                    File staged = archive;
                    archive = null; // The dialog (or its confirmed copy) owns the temporary file.
                    host.runOnUiThread(() -> reviewPartialExport(uri, staged, count, skipped));
                }
            } catch (IOException | RuntimeException failure) {
                finishExport("Export impossible : " + reason(failure));
            } finally {
                discardArchive(archive);
            }
        });
    }

    private void reviewPartialExport(Uri uri, File archive, int count, List<String> skipped) {
        if (destroyed || host.isFinishing()) {
            io.execute(() -> discardArchive(archive));
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle("Exporter une archive partielle ?")
                .setMessage("Sauvegardes exportables : " + count + ". Jeux ignorés (ROM ou sauvegarde illisible) : "
                        + skippedGames(skipped) + ".")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Exporter les sauvegardes lisibles", (confirmed, which) -> {
                    review = null; // The queued copy now owns the temporary file.
                    io.execute(() -> {
                        try {
                            copyArchive(uri, archive, count, skipped.size());
                        } finally {
                            discardArchive(archive);
                        }
                    });
                }).create();
        review = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (review != dialog) return;
            review = null;
            busy = false;
            io.execute(() -> discardArchive(archive));
        });
        dialog.show();
    }

    private void copyArchive(Uri uri, File archive, int count, int skipped) {
        try (OutputStream out = host.getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("Destination d'export inaccessible.");
            Files.copy(archive.toPath(), out);
        } catch (IOException | RuntimeException failure) {
            finishExport("Export impossible : " + reason(failure));
            return;
        }
        String result = count == 1 ? "Sauvegardes d'un jeu exportées" : "Sauvegardes de " + count + " jeux exportées";
        if (skipped > 0) result += skipped == 1 ? " · 1 jeu ignoré" : " · " + skipped + " jeux ignorés";
        finishExport(result);
    }

    private static String skippedGames(List<String> games) {
        int shown = Math.min(5, games.size());
        String names = String.join(", ", games.subList(0, shown));
        return games.size() == shown ? names : names + " (et " + (games.size() - shown) + " autres)";
    }

    private static void discardArchive(File archive) {
        if (archive == null) return;
        try {
            Files.deleteIfExists(archive.toPath());
        } catch (IOException ignored) {
            // The cache can be cleared independently of the user's export.
        }
    }

    private void finishExport(String message) {
        ui(() -> { busy = false; toast(message); });
    }

    private static boolean hasSave(File files) throws IOException {
        IOException unreadable = null;
        for (RomLibrary.Entry entry : RomLibrary.list(files)) {
            try {
                if (SaveRepository.read(files, entry.key, "srm") != null) return true;
            } catch (IOException failure) {
                if (unreadable == null)
                    unreadable = new IOException(RomLibrary.displayTitle(entry.title) + " : " + reason(failure),
                            failure);
            }
        }
        if (unreadable != null) throw unreadable;
        return false;
    }

    private void preview(String key, Uri uri) {
        busy = true;
        File files = host.getFilesDir();
        io.execute(() -> {
            try {
                RomLibrary.Entry game = find(files, key);
                String name = displayName(uri);
                // Only an archive names its ROM: by the SHA-256 of its bytes.
                String romSha = SaveTransfer.isArchive(name)
                        ? SaveTransfer.sha256(RomLibrary.readRom(files, game)) : null;
                SaveTransfer.Payload payload;
                try (InputStream in = host.getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Sauvegarde inaccessible.");
                    payload = SaveTransfer.read(in, name, romSha, game.system);
                }
                byte[] current = SaveRepository.read(files, key, "srm");
                String expected = saveDigest(current);
                ui(() -> { busy = false; showReview(game, payload, current, expected, false); });
            } catch (IOException | RuntimeException failure) {
                ui(() -> { busy = false; toast("Import refusé : " + reason(failure)); });
            }
        });
    }

    /** The beta's SaveImportReviewDialog. */
    private void showReview(RomLibrary.Entry game, SaveTransfer.Payload payload, byte[] current,
                            String expected, boolean changed) {
        float density = host.getResources().getDisplayMetrics().density;
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(22 * density);
        body.setPadding(pad, Math.round(8 * density), pad, 0);
        body.addView(line("Jeu : " + game.title, 14, theme.text, density));
        if (changed)
            body.addView(line("La sauvegarde a changé depuis l’aperçu. Vérifiez avant de reconfirmer.",
                    13, DANGER, density));
        body.addView(line("Contenu : sauvegarde du jeu (" + payload.battery.length + " octets)",
                14, theme.text, density));
        if (payload.skippedSlots.length > 0)
            body.addView(line("États " + slots(payload.skippedSlots) + " de l'archive non importés : "
                    + "ce sont des états de la bêta, liés à son propre core.", 13, theme.secondary, density));
        if (payload.raw)
            body.addView(line("Un fichier .sav ou .srm seul n'identifie pas sa ROM. "
                    + "Vérifiez que vous avez choisi le bon jeu.", 13, DANGER, density));
        if (current != null) {
            body.addView(line("Des données existantes seront remplacées : sauvegarde du jeu.", 13, DANGER, density));
            if (current.length != payload.battery.length)
                body.addView(line("Le jeu utilise " + current.length + " octets : RavenEmu lira le début du "
                        + "fichier, comme le jeu le ferait.", 13, theme.secondary, density));
        } else {
            body.addView(line("Les autres sauvegardes resteront inchangées.", 13, theme.secondary, density));
        }
        review = new AlertDialog.Builder(host).setTitle("Importer les sauvegardes ?").setView(body)
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Confirmer l'import", (dialog, which) -> apply(game, payload, expected))
                .create();
        AlertDialog shown = review;
        shown.setOnDismissListener(ignored -> { if (review == shown) review = null; });
        shown.show();
        shown.getWindow().setBackgroundDrawable(HomeActivity.shape(theme.surface, 18, density));
        shown.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(theme.accent);
        shown.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(theme.secondary);
    }

    private static String saveDigest(byte[] bytes) {
        return bytes == null ? null : SaveTransfer.sha256(bytes);
    }

    private void apply(RomLibrary.Entry game, SaveTransfer.Payload payload, String expected) {
        if (busy) return;
        busy = true;
        File files = host.getFilesDir();
        io.execute(() -> {
            String message;
            try {
                // Never write for a game removed meanwhile.
                find(files, game.key);
                byte[] current = SaveRepository.read(files, game.key, "srm");
                String actual = saveDigest(current);
                if (!Objects.equals(expected, actual)) {
                    ui(() -> { busy = false; showReview(game, payload, current, actual, true); });
                    return;
                }
                SaveRepository.write(files, game.key, "srm", payload.battery);
                message = "Sauvegardes importées avec succès";
            } catch (IOException | RuntimeException failure) {
                message = "Import impossible : " + reason(failure);
            }
            final String result = message;
            ui(() -> { busy = false; toast(result); });
        });
    }

    private static RomLibrary.Entry find(File files, String key) throws IOException {
        for (RomLibrary.Entry entry : RomLibrary.list(files))
            if (entry.key.equals(key)) return entry;
        throw new IOException("Ce jeu n'est plus dans la bibliothèque.");
    }

    private String displayName(Uri uri) throws IOException {
        try (Cursor cursor = host.getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0);
        } catch (RuntimeException refused) {
            // A provider without the column: the document's path names it.
        }
        String last = uri.getLastPathSegment();
        if (last == null) throw new IOException("Nom de fichier inaccessible.");
        return last;
    }

    private static String slots(int[] slots) {
        StringBuilder text = new StringBuilder();
        for (int slot : slots) text.append(text.length() == 0 ? "" : ", ").append(slot);
        return text.toString();
    }

    private static String reason(Exception failure) {
        return failure.getMessage() == null ? "erreur inconnue" : failure.getMessage();
    }

    private void ui(Runnable work) {
        host.runOnUiThread(() -> { if (!destroyed) work.run(); });
    }

    private void toast(String message) {
        Toast.makeText(host, message, Toast.LENGTH_LONG).show();
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(host);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private TextView line(String value, int size, int color, float density) {
        TextView view = label(value, size, color);
        view.setPadding(0, Math.round(4 * density), 0, Math.round(4 * density));
        return view;
    }

    private Button button(String text, float density) {
        Button button = new Button(host);
        button.setText(text);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setTextColor(theme.accent);
        android.graphics.drawable.GradientDrawable outline =
                HomeActivity.shape(theme.background, 12, density);
        outline.setStroke(Math.max(1, Math.round(density)), theme.outline);
        button.setBackground(outline);
        return button;
    }
}
