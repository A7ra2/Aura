package com.aura.app;

import android.view.Gravity;
import android.widget.*;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Today: water progress, quick add and a food summary. */
final class Home {
    static void show(MainActivity a) {
        int total = a.db.total(DB.day(0)), goal = a.goalFor(0);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        a.greeting(greeting, a.prefs.getString("name", "there"));
        String insight = Brain.insight(a);
        if (!insight.isEmpty()) a.put(a.body, a.text(insight, 13, a.accent(), false), 6);

        Wave wave = new Wave(a, total / (float) goal, a.amount(total), "of " + a.amount(goal) + "  •  " + (total * 100 / goal) + "%");
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, 0, 1);
        wp.topMargin = a.dp(14);
        wave.setMinimumHeight(a.dp(262));
        a.body.addView(wave, wp);
        TextView left = a.text(total >= goal ? "Goal complete" : a.amount(goal - total) + " to go", 16, a.ink(), true);
        left.setGravity(Gravity.CENTER);
        a.put(a.body, left, 12);

        TextView add = a.pill("+  Add drink", a.accent(), a.onAccent(), () -> Water.add(a, 0));
        add.setTextSize(17);
        add.setMinHeight(a.dp(60)); add.setBackground(a.gradient(0xFFC9AEFF, 0xFFA78BFA, 30)); add.setTextColor(0xFF2A145E);
        a.put(a.body, add, 16);
        int mins = a.prefs.getInt("ex" + DB.day(0), 0);
        LinearLayout tools = a.row(8);
        a.addSide(tools, a.pill("Undo", a.card(), a.ink(), () -> {
            long id = a.db.latest(DB.day(0));
            if (id < 0) a.toast("Nothing to undo"); else { a.db.delete(id); a.changed(); }
        }));
        a.addSide(tools, a.pill(mins == 0 ? "Exercise" : "Exercise: " + mins + " min", a.card(), a.ink(), () -> Water.exercise(a)));

        List<FoodLog.Entry> food = FoodLog.load(a.prefs, 0);
        Targets.Result target = Targets.of(a.prefs);
        LinearLayout card = a.panel(12);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout info = a.column();
        a.put(info, a.text("Food today", 13, a.muted(), false), 0);
        a.put(info, a.text(food.isEmpty() && !target.ready ? "Nothing logged yet"
                : target.ready ? Targets.kcalLine(FoodLog.kcal(food), target)
                        + "  •  " + Targets.proteinLine(FoodLog.protein(food), target)
                : String.format(Locale.US, "%.0f kcal  •  %.1f g protein",
                        FoodLog.kcal(food), FoodLog.protein(food)), 16, a.ink(), true), 2);
        if (target.ready)
            a.put(info, a.text(Targets.remaining(FoodLog.kcal(food), target), 13, a.muted(), false), 2);
        card.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(a.text("Log", 15, a.accent(), true));
        a.clickable(card, () -> { a.foodDay = 0; a.foodTab = 0; a.go("food"); });
        if (!target.ready)
            a.put(a.body, a.pill("Set up daily target", a.tint(), a.accent(), () -> Memory.details(a)), 10);
        // Getting started checklist: guides new users, hides when done or dismissed
        boolean drinkDone = total > 0, foodDone = !food.isEmpty();
        boolean modelDone = Models.state(a, Models.selected(a)) == -1;
        if (!a.prefs.getBoolean("guideCardDismissed", false)
                && !(target.ready && drinkDone && foodDone && modelDone)) {
            LinearLayout guide = a.panel(12);
            LinearLayout gHead = new LinearLayout(a);
            gHead.setGravity(Gravity.CENTER_VERTICAL);
            TextView gTitle = a.text("Getting started", 16, a.ink(), true);
            gHead.addView(gTitle, new LinearLayout.LayoutParams(0, -2, 1));
            TextView gClose = a.text("✕", 15, a.muted(), true);
            gClose.setPadding(a.dp(10), a.dp(4), a.dp(4), a.dp(4));
            gClose.setContentDescription("Hide getting started");
            a.clickable(gClose, () -> {
                a.prefs.edit().putBoolean("guideCardDismissed", true).apply();
                a.changed();
            });
            gHead.addView(gClose);
            a.put(guide, gHead, 0);
            guideRow(a, guide, target.ready, "Set daily target", () -> Memory.details(a));
            guideRow(a, guide, drinkDone, "Log first drink", () -> Water.add(a, 0));
            guideRow(a, guide, foodDone, "Log first food", () -> { a.foodDay = 0; a.go("food"); });
            guideRow(a, guide, modelDone, "Download AI model", () -> Models.sheet(a));
            a.put(guide, a.pill("Replay tutorial", a.tint(), a.accent(), () -> Guide.show(a, false)), 10);
        }
    }

    private static void guideRow(MainActivity a, LinearLayout box, boolean done, String label, Runnable action) {
        TextView row = a.text((done ? "✓  " : "○  ") + label + (done ? "" : "   ›"),
                15, done ? a.accent() : a.ink(), done);
        row.setPadding(0, a.dp(7), 0, a.dp(7));
        if (!done) a.clickable(row, action);
        a.put(box, row, 2);
    }
}
