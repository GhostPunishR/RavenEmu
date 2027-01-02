package com.ravenemu.app.ui.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.ravenemu.app.ui.common.RavenIcon;
import com.ravenemu.app.ui.common.RavenTheme;
import java.util.Arrays;

/** A setting with many choices: one row with the one made, which opens the
 * others in a dialog, rather than a list as long as the page. */
final class ChoiceSelector {
    private final Activity activity;
    private final RavenTheme theme;
    private final SettingsWidgets widgets;
    private AlertDialog dialog;

    ChoiceSelector(Activity activity, RavenTheme theme, SettingsWidgets widgets) {
        this.activity = activity;
        this.theme = theme;
        this.widgets = widgets;
    }

    LinearLayout row(String title, String[] labels, String[] values, String selected,
                     SettingsWidgets.StringChange change) {
        final int chosen = Arrays.asList(values).indexOf(selected);
        String current = chosen < 0 ? "Choisir" : labels[chosen];
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(widgets.dp(52));
        row.setPadding(widgets.dp(14), widgets.dp(10), widgets.dp(12), widgets.dp(10));
        row.setBackground(widgets.shape(theme.surface));
        TextView name = widgets.text(current, 14, theme.text);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView open = RavenIcon.image(activity, RavenIcon.Glyph.CHEVRON, theme.accent, 20);
        open.setRotation(90f);
        row.addView(open, new LinearLayout.LayoutParams(widgets.dp(24), widgets.dp(24)));
        row.setContentDescription(title + " : " + current + ", changer");
        row.setOnClickListener(view -> choose(title, labels, chosen, which -> change.accept(values[which])));
        return row;
    }

    private void choose(String title, String[] labels, int chosen, SettingsWidgets.IntChange change) {
        if (dialog != null && dialog.isShowing()) return;
        dialog = new AlertDialog.Builder(activity).setTitle(title)
                .setSingleChoiceItems(labels, chosen, (shown, which) -> {
                    shown.dismiss();
                    if (which != chosen) change.accept(which);
                })
                .setNegativeButton("Annuler", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(theme.secondary);
    }

    void dismiss() {
        if (dialog != null) dialog.dismiss();
    }
}
