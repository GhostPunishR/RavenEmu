package com.ravenemu.app.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** The beta's switch row: a label over its explanation, then the switch. A tap
 * anywhere on the row turns it. */
public final class SwitchRow extends LinearLayout {
    public interface Change { void accept(boolean checked); }

    private final Switch control;

    public SwitchRow(Context context, RavenTheme theme, String label, String summary, boolean checked, Change change) {
        super(context);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(dp(64));
        LinearLayout description = new LinearLayout(context);
        description.setOrientation(VERTICAL);
        TextView name = text(label, 15, theme.text);
        description.addView(name);
        LayoutParams below = new LayoutParams(-1, -2);
        below.topMargin = dp(4);
        description.addView(text(summary, 13, theme.muted), below);
        addView(description, new LayoutParams(0, -2, 1));
        control = new Switch(context);
        control.setSaveEnabled(false);
        control.setId(View.generateViewId());
        control.setContentDescription(label + ". " + summary);
        control.setMinimumHeight(dp(48));
        control.setMinWidth(dp(48));
        int[][] states = {{android.R.attr.state_checked}, {}};
        control.setThumbTintList(new ColorStateList(states, new int[]{theme.switchOn, theme.switchOff}));
        control.setTrackTintList(new ColorStateList(states, new int[]{theme.switchOnTrack, theme.switchOffTrack}));
        control.setChecked(checked);
        control.setOnCheckedChangeListener((button, value) -> change.accept(value));
        name.setLabelFor(control.getId());
        LayoutParams size = new LayoutParams(-2, -2);
        size.leftMargin = dp(12);
        addView(control, size);
        // A switch greyed out by another setting stays as it is.
        setOnClickListener(view -> { if (control.isEnabled()) control.performClick(); });
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public Switch control() { return control; }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(int size) { return Math.round(size * getResources().getDisplayMetrics().density); }
}
