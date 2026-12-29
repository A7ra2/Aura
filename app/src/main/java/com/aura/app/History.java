package com.aura.app;

import android.database.Cursor;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Seven days of water or food. Tap a day to see what was logged. */
final class History {
    static void show(MainActivity a) {
        a.title("History", "Last 7 days. Tap a day for details.");
        a.segmented(a.header, new String[]{"Water", "Food"}, a.foodHistory ? 1 : 0, n -> {
            a.foodHistory = n == 1;
            a.render();
        });
        a.put(a.body, a.iconPill(R.drawable.ic_star, "Weekly report  ›", a.card(), a.accent(), () -> a.go("weekly")), 14);
        if (a.foodHistory) food(a); else water(a);
    }

    static void weeklyPage(MainActivity a) {
        a.title("Weekly report", "Last 7 days");
        a.put(a.body, a.pill("‹  Back", a.tint(), a.accent(), () -> a.go("history")), 8);
        WeeklyReport.card(a);
    }
    private static String dayName(int index, String pattern) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, index - 6);
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(c.getTime());
    }
    private static String longName(int index) {
        return index == 6 ? "Today" : index == 5 ? "Yesterday" : dayName(index, "EEEE, MMM d");
    }

    private static void water(MainActivity a) {
        int[] v = new int[7];
        int sum = 0, streak = 0, met = 0;
        for (int i = 0; i < 7; i++) {
            v[i] = a.db.total(DB.day(i - 6));
            sum += v[i];
            if (v[i] >= a.goalFor(i - 6)) met++;
        }
        for (int i = 0; i < 365; i++) { if (a.db.total(DB.day(-i)) >= a.goalFor(-i)) streak++; else if (i > 0) break; }
        LinearLayout stats = a.row(0);
        a.stat(stats, "" + streak, "day streak");
        a.stat(stats, met + "/7", "goals met");
        a.stat(stats, a.unit.equals("oz") ? "" + Math.round(sum / 7 / MainActivity.OZ) : String.format(Locale.US, "%.1f L", sum / 7000f),
                a.unit.equals("oz") ? "oz a day" : "a day");

        String[] labels = new String[7];
        boolean[] met7 = new boolean[7];
        for (int i = 0; i < 7; i++) {
            labels[i] = v[i] == 0 ? "" : a.unit.equals("oz") ? "" + Math.round(v[i] / MainActivity.OZ)
                    : String.format(Locale.US, "%.1f", v[i] / 1000f);
            met7[i] = v[i] >= a.goalFor(i - 6);
        }
        chart(a, v, labels, met7, a.goal);

        int day = a.selectedDay, goal = a.goalFor(day - 6);
        a.heading(longName(day));
        LinearLayout card = a.panel(8);
        a.put(card, a.text(a.amount(v[day]) + " of " + a.amount(goal), 18, a.ink(), true), 0);
        ProgressBar progress = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(goal);
        progress.setProgress(Math.min(v[day], goal));
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(a.accent()));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(a.tint()));
        a.put(card, progress, 6);
        Cursor c = a.db.entries(DB.day(day - 6));
        if (c.getCount() == 0) a.put(card, a.text("No drinks logged.", 14, a.muted(), false), 6);
        while (c.moveToNext()) {
            long id = c.getLong(0);
            LinearLayout item = new LinearLayout(a);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.addView(a.icon(R.drawable.ic_drop, a.water()), new LinearLayout.LayoutParams(a.dp(18), a.dp(18)));
            TextView amount = a.text(a.amount(c.getInt(1)) + "  " + c.getString(2), 15, a.ink(), true);
            amount.setPadding(a.dp(12), 0, 0, 0);
            item.addView(amount, new LinearLayout.LayoutParams(0, -2, 1));
            item.addView(a.text(new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date(c.getLong(3))), 13, a.muted(), false));
            View x = a.iconButton(R.drawable.ic_close, "Delete drink", a.card(), a.muted(), () -> { a.db.delete(id); a.changed(); });
            item.addView(x, new LinearLayout.LayoutParams(a.dp(48), a.dp(48)));
            a.put(card, item, 0);
        }
        c.close();
        a.put(card, a.pill("Add a drink to this day", a.tint(), a.accent(), () -> Water.add(a, day - 6)), 8);

        a.heading("Badges");
        String[] names = {"First\ndrink", "3 day\nstreak", "7 day\nstreak", "30 day\nstreak"};
        boolean[] won = {a.db.any(), streak >= 3, streak >= 7, streak >= 30};
        LinearLayout badges = a.row(8);
        for (int i = 0; i < 4; i++) {
            TextView b = a.text((won[i] ? "★\n" : "☆\n") + names[i], 12, won[i] ? a.ink() : a.muted(), won[i]);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, a.dp(12), 0, a.dp(12));
            b.setBackground(a.shape(won[i] ? a.tint() : a.card(), 18));
            a.addSide(badges, b);
        }
    }

    private static void food(MainActivity a) {
        List<List<FoodLog.Entry>> week = new ArrayList<>();
        int[] v = new int[7];
        String[] labels = new String[7];
        boolean[] highlight = new boolean[7];
        double kcal = 0, protein = 0;
        int days = 0;
        for (int i = 0; i < 7; i++) {
            List<FoodLog.Entry> log = FoodLog.load(a.prefs, i - 6);
            week.add(log);
            v[i] = (int) Math.round(FoodLog.kcal(log));
            labels[i] = log.isEmpty() ? "" : "" + v[i];
            highlight[i] = i == a.selectedDay;
            if (!log.isEmpty()) { days++; kcal += FoodLog.kcal(log); protein += FoodLog.protein(log); }
        }
        LinearLayout stats = a.row(0);
        a.stat(stats, "" + days, "days logged");
        a.stat(stats, "" + Math.round(days == 0 ? 0 : kcal / days), "kcal a day");
        a.stat(stats, String.format(Locale.US, "%.0f g", days == 0 ? 0 : protein / days), "protein a day");
        chart(a, v, labels, highlight, 1);

        List<FoodLog.Entry> log = week.get(a.selectedDay);
        a.heading(longName(a.selectedDay));
        LinearLayout card = a.panel(8);
        if (log.isEmpty()) {
            a.put(card, a.text("No food logged.", 14, a.muted(), false), 0);
        } else {
        a.put(card, a.text(String.format(Locale.US, "%.0f kcal  •  %.1f g protein", FoodLog.kcal(log), FoodLog.protein(log)),
                18, a.ink(), true), 0);
        for (FoodLog.Entry e : log) a.put(card, Food.item(a, e, true, ""), 4);
        }
        a.put(card, a.pill("Add or edit food for this day", a.tint(), a.accent(), () -> {
            a.foodDay = a.selectedDay - 6;
            a.foodTab = 0;
            a.go("food");
        }), 8);
    }

    private static void chart(MainActivity a, int[] v, String[] labels, boolean[] strong, int floor) {
        int max = Math.max(1, floor);
        for (int n : v) max = Math.max(max, n);
        LinearLayout chart = new LinearLayout(a);
        for (int i = 0; i < 7; i++) {
            final int n = i;
            boolean selected = i == a.selectedDay;
            LinearLayout col = a.column();
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, a.dp(6), 0, a.dp(6));
            if (selected) col.setBackground(a.shape(a.tint(), 14));
            TextView value = a.text("", 10, a.muted(), false);
            value.setGravity(Gravity.CENTER);
            col.addView(value);
            View bar = new View(a);
            bar.setBackground(a.shape(strong[i] ? a.accent() : v[i] == 0 ? a.tint() : a.water(), 17));
            col.addView(bar, new LinearLayout.LayoutParams(a.dp(34), Math.max(a.dp(6), a.dp(118) * v[i] / max)));
            TextView name = a.text(dayName(i, "EEE"), 11, selected ? a.ink() : a.muted(), selected);
            name.setGravity(Gravity.CENTER);
            col.addView(name);
            col.setContentDescription(longName(i) + " " + labels[i]);
            a.clickable(col, () -> { a.selectedDay = n; a.render(); });
            chart.addView(col, new LinearLayout.LayoutParams(0, a.dp(164), 1));
        }
        LinearLayout panel = a.panel(10);
        panel.setPadding(a.dp(8), a.dp(10), a.dp(8), a.dp(10));
        a.put(panel, chart, 0);
    }
}
