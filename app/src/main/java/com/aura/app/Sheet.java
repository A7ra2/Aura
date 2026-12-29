package com.aura.app;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;

/** A panel that slides up from the bottom, used for every "add" and chat option. */
final class Sheet {
    final LinearLayout content;
    private final MainActivity a;
    private final Dialog dialog;

    /** tall keeps a fixed height, for lists that are filtered while typing. */
    Sheet(MainActivity a, String title, String subtitle, boolean tall) {
        this.a = a;
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout panel = a.column();
        GradientDrawable background = a.shape(a.card(), 28);
        float r = a.dp(28);
        background.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        panel.setBackground(background);
        panel.setPadding(a.dp(20), a.dp(10), a.dp(20), a.dp(20));

        View handle = new View(a);
        handle.setBackground(a.shape(a.tint(), 3));
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(a.dp(40), a.dp(5));
        h.gravity = Gravity.CENTER_HORIZONTAL;
        panel.addView(handle, h);
        a.put(panel, a.text(title, 20, a.ink(), true), 14);
        if (subtitle != null) a.put(panel, a.text(subtitle, 13, a.muted(), false), 2);

        content = a.column();
        ScrollView scroll = new ScrollView(a);
        scroll.addView(content);
        int height = a.getResources().getDisplayMetrics().heightPixels;
        LinearLayout.LayoutParams body = new LinearLayout.LayoutParams(-1, tall ? height * 4 / 5 : -2);
        body.topMargin = a.dp(10);
        panel.addView(scroll, body);
        dialog.setContentView(panel);
    }

    Sheet show() {
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        w.setWindowAnimations(android.R.style.Animation_InputMethod); // slides up
        return this;
    }

    void dismiss() { dialog.dismiss(); }

    /** An icon tile with a title and a short explanation. */
    LinearLayout option(int icon, String title, String subtitle, Runnable action) {
        LinearLayout row = row(title, subtitle);
        FrameLayout tile = new FrameLayout(a);
        tile.setBackground(a.shape(a.tint(), 16));
        tile.addView(a.icon(icon, a.accent()), new FrameLayout.LayoutParams(a.dp(22), a.dp(22), Gravity.CENTER));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(a.dp(48), a.dp(48));
        p.rightMargin = a.dp(14);
        row.addView(tile, 0, p);
        a.clickable(row, () -> { dismiss(); action.run(); });
        a.put(content, row, 4);
        return row;
    }

    /** A row of options where one is picked. */
    void choices(String[] labels, int selected, java.util.function.IntConsumer choose) {
        LinearLayout bar = new LinearLayout(a);
        bar.setBackground(a.shape(a.tint(), 22));
        bar.setPadding(a.dp(4), a.dp(4), a.dp(4), a.dp(4));
        TextView[] items = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int n = i;
            items[i] = a.text(labels[i], 13, a.muted(), true);
            items[i].setGravity(Gravity.CENTER);
            a.clickable(items[i], () -> { mark(items, n); choose.accept(n); });
            bar.addView(items[i], new LinearLayout.LayoutParams(0, a.dp(40), 1));
        }
        mark(items, selected);
        a.put(content, bar, 8);
    }

    private void mark(TextView[] items, int selected) {
        for (int i = 0; i < items.length; i++) {
            items[i].setBackground(i == selected ? a.shape(a.accent(), 18) : null);
            items[i].setTextColor(i == selected ? a.onAccent() : a.muted());
        }
    }

    /** The main action at the bottom. The caller decides when to close. */
    void button(String label, Runnable action) {
        a.put(content, a.pill(label, a.accent(), a.onAccent(), action), 16);
    }

    /** A quiet text action. */
    void link(String label, Runnable action) { linkIn(content, label, action); }

    void linkIn(LinearLayout parent, String label, Runnable action) {
        TextView t = a.text(label, 14, a.muted(), true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, a.dp(14), 0, a.dp(6));
        a.clickable(t, action);
        a.put(parent, t, 4);
    }

    /** A switch bound to a setting. after may be null. */
    void lockedToggle(String title, String subtitle) {
        LinearLayout row = row(title, subtitle);
        Switch box = new Switch(a);
        box.setChecked(false);
        box.setEnabled(false);
        box.setAlpha(0.45f);
        row.setAlpha(0.65f);
        row.addView(box);
        a.put(content, row, 4);
    }

    void toggle(String title, String subtitle, String key, boolean initial, Runnable after) {
        LinearLayout row = row(title, subtitle);
        Switch box = new Switch(a);
        box.setChecked(a.prefs.getBoolean(key, initial));
        box.setClickable(false);
        row.addView(box);
        a.clickable(row, () -> {
            boolean on = !a.prefs.getBoolean(key, initial);
            a.prefs.edit().putBoolean(key, on).apply();
            box.setChecked(on);
            if (after != null) after.run();
        });
        a.put(content, row, 4);
    }

    /** A two line row. The caller adds it to the sheet. */
    LinearLayout row(String title, String subtitle) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, a.dp(9), 0, a.dp(9));
        LinearLayout text = a.column();
        a.put(text, a.text(title, 16, a.ink(), true), 0);
        if (subtitle != null) a.put(text, a.text(subtitle, 12, a.muted(), false), 2);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }
}
