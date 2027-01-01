package com.ravenemu.app.ui.player;
import com.ravenemu.app.R;
import com.ravenemu.app.data.library.RomLibrary;
import com.ravenemu.app.data.saves.CheatList;
import com.ravenemu.app.data.saves.StateSlotRepository;
import com.ravenemu.app.settings.AchievementAccount;
import com.ravenemu.app.ui.common.GameDetailsSheet;
import com.ravenemu.app.ui.common.RavenTheme;
import com.ravenemu.app.ui.common.SwitchRow;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.widget.NestedScrollView;
import java.util.Date;
import java.util.Locale;

/** Java Views counterpart of the beta's pause menu and four state slots.
 * Rendering and confirmations only: all core and file operations belong to
 * the listener. Preview bitmaps are decoded on the storage executor. */
final class PlayerMenuSheet {
    interface Listener {
        void onSave(int slot);
        void onLoad(int slot);
        void onDelete(int slot);
        void onDismiss();
        default void onUndo() {}
        default void onSettings() {}
        default void onFastForward(boolean on) {}
        default void onScreenshot() {}
        default void onMoveControls() {}
        /** The RetroAchievements panel opened: a fresh snapshot is welcome. */
        default void onAchievementsOpened() {}
        default void onAchievementsSignIn() {}
        default void onAchievementsRetry() {}
        default void onAchievementsSignOut() {}
        default void onFetchScores(int board, boolean around) {}
        default void onOpenLink(String url) {}
        /** A code to check with the core, then cheatAdded() or cheatRefused(). */
        default void onCheatAdd(String name, String code) {}
        default void onCheatToggle(int index) {}
        default void onCheatDelete(int index) {}
    }

    private final Activity owner;
    private final Listener listener;
    private final GameDetailsSheet dialog;
    private final Button[] choices = new Button[StateSlotRepository.SLOT_COUNT];
    private final TextView slotTitle, savedAt, warning, operationMessage;
    private final Button save, load, delete, undo, settings;
    private final ImageView previewImage;
    private final TextView previewBadge;
    private Bitmap[] previews;
    private StateSlotRepository.Slot[] slots;
    private AlertDialog confirmation;
    private int selectedSlot;
    private boolean busy, undoAvailable;
    /** RetroAchievements: the card under the heading, the panel it opens. */
    private final FrameLayout accountHost;
    private final AchievementsPanel panel;
    private final LinearLayout menu;
    /** The game's cheats: the entry in the menu, the page it opens. */
    private final Button cheatsButton;
    private final SwitchRow fastForward;
    private final CheatsPanel cheats;
    private final NestedScrollView scroll;
    private AchievementsSnapshot achievements = AchievementsSnapshot.SIGNED_OUT;

    PlayerMenuSheet(Activity owner, String title, int selectedSlot, Listener listener) {
        this(owner, title, selectedSlot, new BadgeCache(), listener);
    }

    /** The colours of the Activity it belongs to (Settings → Interface → Thème). */
    private final RavenTheme theme;

    PlayerMenuSheet(Activity owner, String title, int selectedSlot, BadgeCache badges, Listener listener) {
        this.theme = RavenTheme.of(owner);
        this.owner = owner;
        this.listener = listener;
        this.selectedSlot = selectedSlot >= 0 && selectedSlot < StateSlotRepository.SLOT_COUNT
                ? selectedSlot : 0;
        dialog = new GameDetailsSheet(owner);
        accountHost = new FrameLayout(owner);
        String system = RomLibrary.detectSystem(title);
        previewBadge = text(system == null ? "—" : system.toUpperCase(Locale.ROOT), 16, theme.muted);
        previewImage = new ImageView(owner);
        slotTitle = text("", 15, theme.text);
        savedAt = text("", 12, theme.muted);
        warning = text("", 12, theme.muted);
        save = button("Sauver", 12);
        load = button("Charger", 12);
        delete = button("Supprimer", 11);
        operationMessage = text("", 12, theme.muted);
        undo = button("Annuler le chargement", 14);
        cheatsButton = button(CheatList.menuLabel(java.util.Collections.emptyList()), 14);
        settings = button("Paramètres", 14);
        fastForward = new SwitchRow(owner, theme, "Avance rapide",
                "Le jeu tourne jusqu'à 4 fois plus vite ; le son passe par morceaux. Aussi par le bouton » en haut "
                        + "de l'écran ou, sauf sur Nintendo 64, le clic du stick droit de la manette.",
                false, listener::onFastForward);
        menu = column();
        addHeading(title);
        add(menu, slotSwitcher(), 12);
        add(menu, slotCard(), 12);
        addGameActions();
        panel = new AchievementsPanel(owner, badges, achievementActions());
        cheats = new CheatsPanel(owner, cheatActions());
        LinearLayout pages = column();
        pages.addView(menu);
        for (View page : new View[]{panel.view(), cheats.view()}) {
            page.setPadding(dp(18), dp(12), dp(18), dp(28));
            page.setVisibility(View.GONE);
            pages.addView(page);
        }
        scroll = new NestedScrollView(owner);
        scroll.addView(pages);
        dialog.setContentView(scroll);
        setAchievements(AchievementsSnapshot.SIGNED_OUT);
        dialog.setOnDismissListener(ignored -> {
            dismissConfirmation();
            panel.dismissDetails();
            listener.onDismiss();
        });
        dialog.setOnKeyListener((ignored, key, event) -> controllerKey(key, event));
        refresh();
    }

    private void addHeading(String title) {
        menu.setPadding(dp(18), dp(12), dp(18), dp(28));
        View handle = new View(owner);
        handle.setBackground(shape(theme.muted, 2));
        LinearLayout.LayoutParams handleSize = new LinearLayout.LayoutParams(dp(32), dp(4));
        handleSize.gravity = Gravity.CENTER_HORIZONTAL;
        handleSize.bottomMargin = dp(20);
        menu.addView(handle, handleSize);
        TextView heading = text("Menu du jeu", 20, theme.text);
        heading.setTypeface(null, Typeface.BOLD);
        menu.addView(heading);
        // As in the beta: the RetroAchievements account right under the heading.
        add(menu, accountHost, 12);
        add(menu, text(title, 13, theme.secondary), 12);
        add(menu, fastForward, 12);
        add(menu, text("Partie en pause · 4 emplacements de sauvegarde", 12,
                theme.muted), 12);
    }

    /** The four slots' buttons, side by side. */
    private LinearLayout slotSwitcher() {
        LinearLayout switcher = new LinearLayout(owner);
        for (int i = 0; i < choices.length; i++) {
            final int index = i;
            Button choice = button(String.valueOf(i + 1), 15);
            choice.setTypeface(null, Typeface.BOLD);
            choice.setOnClickListener(view -> {
                if (busy) return;
                dismissConfirmation();
                this.selectedSlot = index;
                refresh();
            });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, dp(48), 1);
            if (i > 0) size.leftMargin = dp(8);
            switcher.addView(choice, size);
            choices[i] = choice;
        }
        return switcher;
    }

    /** The selected slot: its picture, its date and what can be done with it. */
    private LinearLayout slotCard() {
        LinearLayout card = column();
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(shape(theme.card, 14));
        LinearLayout summary = new LinearLayout(owner);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout preview = new FrameLayout(owner);
        previewBadge.setGravity(Gravity.CENTER);
        preview.setContentDescription("Aperçu de sauvegarde indisponible");
        GradientDrawable frame = shape(theme.frame, 9);
        frame.setStroke(dp(1), theme.outline);
        preview.setBackground(frame);
        preview.setClipToOutline(true);
        preview.addView(previewBadge, new FrameLayout.LayoutParams(-1, -1));
        previewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        previewImage.setVisibility(View.GONE);
        preview.addView(previewImage, new FrameLayout.LayoutParams(-1, -1));
        summary.addView(preview, new LinearLayout.LayoutParams(dp(94), dp(84)));
        LinearLayout description = column();
        description.setPadding(dp(12), 0, 0, 0);
        slotTitle.setTypeface(null, Typeface.BOLD);
        description.addView(slotTitle);
        add(description, savedAt, 5);
        summary.addView(description, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(summary);
        add(card, warning, 10);
        LinearLayout actions = new LinearLayout(owner);
        Button[] actionButtons = {save, load, delete};
        for (int i = 0; i < actionButtons.length; i++) {
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) size.leftMargin = dp(6);
            actions.addView(actionButtons[i], size);
        }
        save.setOnClickListener(view -> requestSave());
        load.setOnClickListener(view -> requestLoad());
        delete.setOnClickListener(view -> requestDelete());
        add(card, actions, 10);
        return card;
    }

    /** What the slots' operations say, then the menu's other buttons. */
    private void addGameActions() {
        operationMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        operationMessage.setVisibility(View.GONE);
        add(menu, operationMessage, 8);
        undo.setOnClickListener(view -> {
            if (!busy && undoAvailable && dialog.isShowing()) begin(listener::onUndo);
        });
        add(menu, undo, 12);
        // As in the beta: the cheats right after « Annuler le chargement ».
        cheatsButton.setOnClickListener(view -> showCheats());
        add(menu, cheatsButton, 12);
        Button screenshot = button("Capture d'écran", 14);
        screenshot.setOnClickListener(view -> {
            if (!busy && dialog.isShowing()) listener.onScreenshot();
        });
        add(menu, screenshot, 12);
        Button resume = button("Reprendre le jeu", 14);
        resume.setTextColor(theme.background);
        resume.setBackground(buttonBackground(theme.accent));
        resume.setOnClickListener(view -> dismiss());
        add(menu, resume, 12);
        Button move = button("Déplacer les boutons", 14);
        move.setOnClickListener(view -> {
            if (!busy && dialog.isShowing()) listener.onMoveControls();
        });
        add(menu, move, 12);
        settings.setOnClickListener(view -> {
            if (!busy && dialog.isShowing()) listener.onSettings();
        });
        add(menu, settings, 12);
    }

    private AchievementsPanel.Actions achievementActions() {
        return new AchievementsPanel.Actions() {
            @Override public void back() { showMenu(); }
            @Override public void signIn() { if (dialog.isShowing()) listener.onAchievementsSignIn(); }
            @Override public void retry() { if (dialog.isShowing()) listener.onAchievementsRetry(); }
            // The unlocks still waiting go with the token: asked first, with their count.
            @Override public void signOut() {
                if (!dialog.isShowing()) return;
                confirm(AchievementAccount.SIGN_OUT_TITLE, AchievementAccount.signOutMessage(achievements.pendingAwards),
                        "Se déconnecter", () -> { if (dialog.isShowing()) listener.onAchievementsSignOut(); });
            }
            @Override public void fetchScores(int board, boolean around) {
                if (dialog.isShowing()) listener.onFetchScores(board, around);
            }
            @Override public void openLink(String url) { listener.onOpenLink(url); }
        };
    }

    private CheatsPanel.Actions cheatActions() {
        return new CheatsPanel.Actions() {
            @Override public void back() { showMenu(); }
            @Override public void add(String name, String code) {
                if (dialog.isShowing()) listener.onCheatAdd(name, code);
            }
            @Override public void toggle(int index) { if (dialog.isShowing()) listener.onCheatToggle(index); }
            @Override public void delete(int index) { if (dialog.isShowing()) listener.onCheatDelete(index); }
        };
    }

    /** The controller in the menu: A presses what has the focus, B closes. */
    private boolean controllerKey(int key, KeyEvent event) {
        boolean page = achievementsShown() || cheatsShown();
        if (key == KeyEvent.KEYCODE_BUTTON_B || key == KeyEvent.KEYCODE_BACK && page) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                // A page goes back to the menu first, as its own back button.
                if (page) showMenu(); else dismiss();
            }
            return true;
        }
        if (key != KeyEvent.KEYCODE_BUTTON_A) return false;
        if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
            View focused = dialog.getCurrentFocus();
            if (focused != null && focused.isEnabled() && focused.isClickable()) focused.performClick();
        }
        return true;
    }

    void show() { dialog.show(); }

    /** The account card, and the panel if open: from the GL thread's snapshot. */
    void setAchievements(AchievementsSnapshot snapshot) {
        achievements = snapshot == null ? AchievementsSnapshot.SIGNED_OUT : snapshot;
        accountHost.removeAllViews();
        accountHost.addView(panel.card(achievements, this::showAchievements),
                new FrameLayout.LayoutParams(-1, -2));
        panel.show(achievements);
    }

    boolean achievementsShown() { return panel.view().getVisibility() == View.VISIBLE; }
    boolean cheatsShown() { return cheats.view().getVisibility() == View.VISIBLE; }

    /** The game's cheats, and whether they may run (not in Hardcore). */
    void setCheats(java.util.List<CheatList.Cheat> list, boolean allowed) {
        cheatsButton.setText(CheatList.menuLabel(list));
        cheats.show(list, allowed);
    }

    /** Fast forward as it runs, whichever control turned it. */
    void setFastForward(boolean on) { fastForward.control().setChecked(on); }

    void cheatAdded() { cheats.added(); }
    void cheatRefused(String reason) { cheats.refused(reason); }

    void showCheats() {
        if (busy || !dialog.isShowing()) return;
        menu.setVisibility(View.GONE);
        panel.view().setVisibility(View.GONE);
        cheats.view().setVisibility(View.VISIBLE);
        scroll.scrollTo(0, 0);
    }

    /** Signed out, the card leads to Settings → RetroAchievements. */
    void showAchievements() {
        if (busy || !dialog.isShowing()) return;
        if (!achievements.signedIn) {
            listener.onAchievementsSignIn();
            return;
        }
        menu.setVisibility(View.GONE);
        panel.view().setVisibility(View.VISIBLE);
        scroll.scrollTo(0, 0);
        listener.onAchievementsOpened();
    }

    void showMenu() {
        panel.dismissDetails();
        panel.view().setVisibility(View.GONE);
        cheats.view().setVisibility(View.GONE);
        menu.setVisibility(View.VISIBLE);
        scroll.scrollTo(0, 0);
    }
    void dismiss() { dialog.dismiss(); }
    boolean isShowing() { return dialog.isShowing(); }
    int getSelectedSlot() { return selectedSlot; }

    void setUndoAvailable(boolean available) {
        undoAvailable = available;
        refresh();
    }

    /** The caller owns these bitmaps; never recycle an image still in a view. */
    void setPreviews(Bitmap[] previews) {
        this.previews = previews == null ? null : previews.clone();
        refresh();
    }

    void showMessage(String message) {
        operationMessage.setText(message);
        operationMessage.setVisibility(View.VISIBLE);
    }

    void render(StateSlotRepository.Slot[] slots, boolean busy) {
        dismissConfirmation();
        this.slots = slots == null ? null : slots.clone();
        previews = null;
        this.busy = busy;
        if (busy) operationMessage.setVisibility(View.GONE);
        refresh();
    }

    private StateSlotRepository.Slot slot(int index) {
        if (slots != null) for (StateSlotRepository.Slot entry : slots)
            if (entry != null && entry.index == index) return entry;
        return null;
    }

    private void refresh() {
        for (int i = 0; i < choices.length; i++) {
            StateSlotRepository.Slot entry = slot(i);
            boolean occupied = entry != null && entry.occupied;
            boolean selected = selectedSlot == i;
            choices[i].setText(String.valueOf(i + 1) + (occupied ? "  •" : ""));
            choices[i].setContentDescription("Emplacement " + (i + 1) + (occupied ? ", occupé" : ", vide"));
            choices[i].setSelected(selected);
            choices[i].setTextColor(selected ? theme.background : theme.text);
            choices[i].setBackground(buttonBackground(selected ? theme.accent : theme.raised));
            choices[i].setEnabled(!busy);
            choices[i].setAlpha(busy ? .5f : 1f);
        }
        StateSlotRepository.Slot entry = slot(selectedSlot);
        Bitmap bitmap = entry != null && entry.occupied && entry.error == null && previews != null
                && selectedSlot < previews.length ? previews[selectedSlot] : null;
        if (bitmap != null && bitmap.isRecycled()) bitmap = null;
        if (bitmap == null) {
            previewImage.setImageDrawable(null);
            previewImage.setVisibility(View.GONE);
            previewBadge.setVisibility(View.VISIBLE);
        } else {
            BitmapDrawable drawable = new BitmapDrawable(owner.getResources(), bitmap);
            drawable.setFilterBitmap(false);
            previewImage.setImageDrawable(drawable);
            previewImage.setVisibility(View.VISIBLE);
            previewBadge.setVisibility(View.GONE);
        }
        ((View) previewImage.getParent()).setContentDescription(bitmap == null
                ? "Aperçu de sauvegarde indisponible" : "Aperçu de l'emplacement " + (selectedSlot + 1));
        slotTitle.setText("Emplacement " + (selectedSlot + 1));
        savedAt.setText(entry == null ? "Chargement des emplacements…"
                : !entry.occupied ? "Vide" : entry.savedAt <= 0 ? "Date inconnue"
                : android.text.format.DateFormat.getMediumDateFormat(owner).format(new Date(entry.savedAt))
                + " · " + android.text.format.DateFormat.getTimeFormat(owner).format(new Date(entry.savedAt)));
        String note = busy ? "Opération en cours…" : entry == null || !entry.occupied ? ""
                : entry.legacy ? "Ancien état · compatibilité à confirmer"
                : !entry.compatible ? "État incompatible ou endommagé · fichier conservé" : "";
        warning.setText(note);
        warning.setVisibility(note.isEmpty() ? View.GONE : View.VISIBLE);
        enabled(save, !busy && entry != null);
        enabled(load, !busy && entry != null && entry.occupied && (entry.compatible || entry.legacy));
        enabled(delete, !busy && entry != null && entry.occupied);
        undo.setVisibility(undoAvailable ? View.VISIBLE : View.GONE);
        enabled(undo, undoAvailable && !busy);
        enabled(settings, !busy);
    }

    private boolean ready() { return !busy && dialog.isShowing() && slot(selectedSlot) != null; }

    private void requestSave() {
        if (!ready()) return;
        StateSlotRepository.Slot entry = slot(selectedSlot);
        int slot = selectedSlot;
        if (entry.occupied) confirm("Écraser la sauvegarde ?",
                "Remplacer l'état de l'emplacement " + (slot + 1) + " par la partie actuelle ? Cette action est irréversible.",
                "Écraser", entry, () -> listener.onSave(slot));
        else begin(() -> listener.onSave(slot));
    }

    private void requestLoad() {
        if (!ready()) return;
        StateSlotRepository.Slot entry = slot(selectedSlot);
        if (!entry.occupied || (!entry.compatible && !entry.legacy)) return;
        int slot = selectedSlot;
        if (entry.legacy) confirm("Charger cet ancien état ?",
                "La compatibilité de cet ancien état n'est pas connue. Tenter de le charger peut remplacer la partie en cours. Le fichier d'origine sera conservé.",
                "Charger", entry, () -> listener.onLoad(slot));
        else begin(() -> listener.onLoad(slot));
    }

    private void requestDelete() {
        if (!ready()) return;
        StateSlotRepository.Slot entry = slot(selectedSlot);
        if (!entry.occupied) return;
        int slot = selectedSlot;
        confirm("Supprimer la sauvegarde ?", "Supprimer définitivement l'emplacement " + (slot + 1)
                + " ? La sauvegarde classique du jeu restera intacte.", "Supprimer", entry,
                () -> listener.onDelete(slot));
    }

    private void confirm(String title, String message, String action,
                         StateSlotRepository.Slot expected, Runnable callback) {
        confirm(title, message, action, () -> {
            if (ready() && slot(selectedSlot) == expected) begin(callback);
        });
    }

    /** A question over the menu, answered by touch or by the controller's A and B. */
    private void confirm(String title, String message, String action, Runnable confirmed) {
        dismissConfirmation();
        confirmation = new AlertDialog.Builder(owner).setTitle(title).setMessage(message)
                .setNegativeButton("Annuler", null)
                .setPositiveButton(action, (ignored, which) -> confirmed.run()).create();
        confirmation.setOnKeyListener((ignored, key, event) -> {
            if (key == KeyEvent.KEYCODE_BUTTON_A) {
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                    View focused = ((AlertDialog) ignored).getCurrentFocus();
                    if (focused != null && focused.isEnabled() && focused.isClickable()) focused.performClick();
                }
                return true;
            }
            if (key != KeyEvent.KEYCODE_BUTTON_B) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) dismissConfirmation();
            return true;
        });
        confirmation.show();
        confirmation.getWindow().setBackgroundDrawable(shape(theme.surface, 18));
        confirmation.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(theme.accent);
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(theme.accent);
    }

    private void dismissConfirmation() {
        if (confirmation == null) return;
        AlertDialog current = confirmation;
        confirmation = null;
        current.dismiss();
    }

    private void begin(Runnable action) {
        busy = true;
        refresh();
        action.run();
    }

    private void enabled(Button button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .45f);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(owner);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        return view;
    }

    private Button button(String label, int size) {
        Button button = new Button(owner);
        button.setText(label);
        button.setTextColor(theme.text);
        button.setTextSize(size);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setPadding(dp(6), dp(4), dp(6), dp(4));
        button.setBackground(buttonBackground(theme.raised));
        return button;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(owner);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private void add(LinearLayout column, View child, int top) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(top);
        column.addView(child, size);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private Drawable buttonBackground(int color) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},
                shape(color == theme.accent ? theme.accentLight : theme.accentDim, 12));
        GradientDrawable focused = shape(color, 12);
        focused.setStroke(dp(2), color == theme.accent
                ? theme.text : theme.accent);
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{}, shape(color, 12));
        return states;
    }

    private int dp(int size) { return Math.round(size * owner.getResources().getDisplayMetrics().density); }
}
