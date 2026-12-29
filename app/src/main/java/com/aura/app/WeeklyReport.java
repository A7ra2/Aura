package com.aura.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Weekly report on the History tab. The numbers are worked out by the app
 * from the last 7 days (compared with the 7 before); the on-device model
 * only turns them into a short coach-style write-up. Nothing leaves the
 * phone. The last generated report is cached so it survives restarts.
 */
final class WeeklyReport {
    private static final AtomicBoolean busy = new AtomicBoolean(false);

    static final class Stats {
        int foodDays, waterDays, waterGoalDays, kcalOnTarget, proteinOnTarget;
        double avgKcal, avgProtein, avgWaterMl;
        double prevAvgKcal, prevAvgProtein, prevAvgWaterMl;
        int prevFoodDays;
        String bestDay = "", topFoods = "", weightChange = "";
        double bestProtein;
    }

    static Stats stats(MainActivity a) {
        Stats s = new Stats();
        Targets.Result target = Targets.of(a.prefs);
        Map<String, Integer> foods = new HashMap<>();
        double kcal = 0, protein = 0, water = 0;
        double prevKcal = 0, prevProtein = 0, prevWater = 0;
        int prevWaterDays = 0;
        for (int i = -13; i <= 0; i++) {
            List<FoodLog.Entry> log = FoodLog.load(a.prefs, i);
            int ml = a.db.total(DB.day(i));
            if (i >= -6) {
                if (ml > 0) { water += ml; s.waterDays++; }
                if (ml >= a.goalFor(i)) s.waterGoalDays++;
                if (!log.isEmpty()) {
                    s.foodDays++;
                    double k = FoodLog.kcal(log), p = FoodLog.protein(log);
                    kcal += k; protein += p;
                    if (target.ready) {
                        if (Math.abs(k - target.kcal) <= target.kcal * 0.10) s.kcalOnTarget++;
                        if (p >= target.protein * 0.90) s.proteinOnTarget++;
                    }
                    if (p > s.bestProtein) {
                        s.bestProtein = p;
                        Calendar c = Calendar.getInstance();
                        c.add(Calendar.DAY_OF_YEAR, i);
                        s.bestDay = i == 0 ? "Today" : i == -1 ? "Yesterday"
                                : new SimpleDateFormat("EEEE", Locale.getDefault()).format(c.getTime());
                    }
                    for (FoodLog.Entry e : log) {
                        String name = e.name.trim().toLowerCase(Locale.US);
                        if (!name.isEmpty()) foods.put(name, foods.containsKey(name) ? foods.get(name) + 1 : 1);
                    }
                }
            } else {
                if (ml > 0) { prevWater += ml; prevWaterDays++; }
                if (!log.isEmpty()) {
                    s.prevFoodDays++;
                    prevKcal += FoodLog.kcal(log);
                    prevProtein += FoodLog.protein(log);
                }
            }
        }
        if (s.foodDays > 0) { s.avgKcal = kcal / s.foodDays; s.avgProtein = protein / s.foodDays; }
        if (s.waterDays > 0) s.avgWaterMl = water / s.waterDays;
        if (s.prevFoodDays > 0) {
            s.prevAvgKcal = prevKcal / s.prevFoodDays;
            s.prevAvgProtein = prevProtein / s.prevFoodDays;
        }
        if (prevWaterDays > 0) s.prevAvgWaterMl = prevWater / prevWaterDays;

        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(foods.entrySet());
        Collections.sort(ranked, (x, y) -> y.getValue() - x.getValue());
        StringBuilder top = new StringBuilder();
        for (int i = 0; i < Math.min(3, ranked.size()); i++) {
            if (ranked.get(i).getValue() < 2) break;
            if (top.length() > 0) top.append(", ");
            top.append(ranked.get(i).getKey()).append(" ×").append(ranked.get(i).getValue());
        }
        s.topFoods = top.toString();

        List<String[]> weights = Memory.weights(a.prefs);
        if (weights.size() > 1) {
            String weekAgo = DB.day(-7);
            String[] first = null, last = weights.get(weights.size() - 1);
            for (String[] w : weights) if (w[0].compareTo(weekAgo) >= 0) { first = w; break; }
            if (first != null && first != last) {
                double d = Double.parseDouble(last[1]) - Double.parseDouble(first[1]);
                s.weightChange = (d > 0 ? "+" : "") + Memory.number(Math.round(d * 10) / 10.0)
                        + " kg since " + first[0].substring(5);
            }
        }
        return s;
    }

    private static String trend(double now, double before, String unit) {
        if (before <= 0) return "";
        double d = now - before;
        if (Math.abs(d) < 1) return " (same as last week)";
        return String.format(Locale.US, " (%s%.0f %s vs last week)", d > 0 ? "+" : "", d, unit);
    }

    /** Plain-text summary: shown in the app and given to the model. */
    static String summary(MainActivity a, Stats s) {
        Targets.Result target = Targets.of(a.prefs);
        StringBuilder out = new StringBuilder();
        out.append("Food logged ").append(s.foodDays).append(" of 7 days");
        if (s.foodDays > 0) {
            out.append(String.format(Locale.US, " • avg %.0f kcal%s • avg %.0f g protein%s",
                    s.avgKcal, trend(s.avgKcal, s.prevAvgKcal, "kcal"),
                    s.avgProtein, trend(s.avgProtein, s.prevAvgProtein, "g protein")));
        }
        if (target.ready && s.foodDays > 0) {
            out.append(String.format(Locale.US,
                    "\nTarget %d kcal / %d g protein: calories on target %d/%d days, protein %d/%d days",
                    target.kcal, target.protein, s.kcalOnTarget, s.foodDays,
                    s.proteinOnTarget, s.foodDays));
        }
        out.append(String.format(Locale.US, "\nWater: avg %.1f L a day%s, goal met %d/7 days",
                s.avgWaterMl / 1000.0, trend(s.avgWaterMl, s.prevAvgWaterMl, "ml"), s.waterGoalDays));
        if (!s.bestDay.isEmpty())
            out.append(String.format(Locale.US, "\nBest protein day: %s (%.0f g)", s.bestDay, s.bestProtein));
        if (!s.topFoods.isEmpty()) out.append("\nMost logged: ").append(s.topFoods);
        if (!s.weightChange.isEmpty()) out.append("\nWeight: ").append(s.weightChange);
        return out.toString();
    }

    static void card(MainActivity a) {
        Stats s = stats(a);
        a.heading("Weekly report");
        LinearLayout card = a.panel(8);
        if (s.foodDays == 0 && s.waterDays == 0) {
            a.put(card, a.text("Log food and water for a few days and your weekly report will appear here.",
                    14, a.muted(), false), 0);
            return;
        }
        TextView sum = a.text(summary(a, s), 16, a.ink(), false);
        sum.setLineSpacing(a.dp(6), 1.4f);
        a.put(card, sum, 0);

        String cached = a.prefs.getString("weeklyReport", "");
        String cachedDay = a.prefs.getString("weeklyReportDay", "");
        if (!cached.isEmpty()) {
            a.put(card, a.text("Aura's take" + (cachedDay.equals(DB.day(0)) ? " (today)" : " (" + cachedDay + ")"),
                    13, a.muted(), true), 12);
            TextView body = a.text("", 16, a.ink(), false); body.setLineSpacing(a.dp(5), 1.35f);
            body.setText(Markdown.format(cached, a.dp(18), a.ink() | 0xFF000000));
            a.put(card, body, 4);
        }
        if (busy.get()) {
            a.put(card, a.text("Aura is writing your report…", 14, a.muted(), false), 12);
        } else {
            a.put(card, a.pill(cached.isEmpty() ? "Generate AI report" : "Regenerate AI report",
                    a.tint(), a.accent(), () -> generate(a, s)), 12);
        }
        a.put(card, a.text("Worked out on this phone from your logs. General guidance, not medical advice.",
                11, a.muted(), false), 8);
    }

    private static void generate(MainActivity a, Stats s) {
        if (busy.get()) return;
        if (Safety.careful(Coach.history)) {
            a.toast("Let's skip numbers for now — talk to Aura in the Aura tab.");
            return;
        }
        File model = Chat.model(a);
        if (model == null) {
            a.toast("Download the AI model in the Aura tab first.");
            return;
        }
        busy.set(true);
        a.render();
        String prompt = "You are Aura, a friendly health coach in a water and food tracking app. "
                + "Write a short weekly report from these app-calculated numbers. The log may be incomplete, "
                + "so do not treat missing days as not eating. Format in Markdown: one direct opening sentence, "
                + "then ### What went well, ### One thing to improve, and ### Focus for next week, each with "
                + "1-3 short bullets. Bold only a few key numbers. Be warm and specific, no greeting, no praise "
                + "filler. Suggest only gradual, gentle changes. Never suggest skipping meals, crash diets or "
                + "very low calorie plans. You are not a doctor; do not diagnose or prescribe. "
                + "Do not invent numbers that are not below.\n\nThis week:\n" + summary(a, s);
        Context app = a.getApplicationContext();
        SharedPreferences prefs = a.prefs;
        Chat.worker.execute(() -> {
            String text;
            try {
                text = Ai.ask(model, prompt, null, false).text.trim();
                if (text.isEmpty()) text = "Aura couldn't write a report this time. Try again.";
            } catch (Throwable x) {
                android.util.Log.e("AuraWeekly", "Report failed", x);
                Throwable cause = x.getCause() != null ? x.getCause() : x;
                text = "That didn't work: " + cause.getMessage();
            }
            String result = text;
            prefs.edit().putString("weeklyReport", result)
                    .putString("weeklyReportDay", DB.day(0)).apply();
            busy.set(false);
            new android.os.Handler(app.getMainLooper()).post(() -> {
                if (Chat.screen != null) Chat.screen.render();
            });
        });
    }
}
