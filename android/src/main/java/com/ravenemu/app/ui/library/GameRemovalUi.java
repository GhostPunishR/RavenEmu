package com.ravenemu.app.ui.library;

import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.ui.common.RavenTheme;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** The game sheet's « Retirer de la bibliothèque », under its play buttons,
 * after a confirmation that says what goes and what stays. */
final class GameRemovalUi {
    private final Activity host;
    private final ExecutorService io;
    /** UI thread, with the key of the game removed. */
    private final Consumer<String> removed;
    private final RavenTheme theme;
    private AlertDialog confirmation;
    private boolean destroyed;

    GameRemovalUi(Activity host, ExecutorService io, Consumer<String> removed) {
        this.host = host;
        this.io = io;
        this.removed = removed;
        this.theme = RavenTheme.of(host);
    }

    void destroy() {
        destroyed = true;
        if (confirmation != null) confirmation.dismiss();
    }

    /** `close` dismisses the sheet, once the removal is confirmed. */
    void addButton(LinearLayout panel, RomLibrary.Entry entry, Runnable close) {
        float density = host.getResources().getDisplayMetrics().density;
        Button remove = new Button(host);
        remove.setText("Retirer de la bibliothèque");
        remove.setTextSize(13);
        remove.setAllCaps(false);
        remove.setTextColor(SaveTransferUi.DANGER);
        GradientDrawable outline = new GradientDrawable();
        outline.setCornerRadius(12 * density);
        outline.setStroke(Math.max(1, Math.round(density)), theme.outline);
        remove.setBackground(outline);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, Math.round(48 * density));
        size.topMargin = Math.round(8 * density);
        panel.addView(remove, size);
        remove.setOnClickListener(view -> confirm(entry, close));
    }

    private void confirm(RomLibrary.Entry entry, Runnable close) {
        if (destroyed || (confirmation != null && confirmation.isShowing())) return;
        confirmation = new AlertDialog.Builder(host).setTitle("Retirer ce jeu ?")
                .setMessage(entry.title + " quitte la bibliothèque, avec sa jaquette et la copie de la ROM gardée par "
                        + "RavenEmu. Le fichier que vous aviez importé n'est pas touché.\n\nVos sauvegardes, vos états "
                        + "et vos codes de triche restent sur le téléphone : ils reviennent si vous ajoutez de nouveau "
                        + "la même ROM.")
                .setPositiveButton("Retirer", (dialog, which) -> {
                    close.run();
                    remove(entry);
                })
                .setNegativeButton("Annuler", null).create();
        confirmation.show();
        confirmation.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(SaveTransferUi.DANGER);
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(theme.secondary);
    }

    private void remove(RomLibrary.Entry entry) {
        File files = host.getFilesDir();
        io.execute(() -> {
            String problem = null;
            try {
                RomLibrary.remove(files, entry.key);
            } catch (IOException | RuntimeException failure) {
                problem = failure.getMessage();
            }
            final String message = problem == null ? "Jeu retiré : " + entry.title : "Retrait impossible : " + problem;
            host.runOnUiThread(() -> {
                if (destroyed) return;
                Toast.makeText(host, message, Toast.LENGTH_LONG).show();
                removed.accept(entry.key);
            });
        });
    }
}
