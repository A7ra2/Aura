package com.aura.app;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Daily calorie and protein targets from weight, height, age and gender.
 * Uses the Mifflin-St Jeor equation for resting energy (BMR), scaled by
 * activity level, then adjusted for the chosen goal. These are estimates,
 * not medical advice.
 */
final class Targets {
    static final String[] ACTIVITY = {"Low", "Light", "Moderate", "High"};
    static final String[] ACTIVITY_NOTE = {
            "Desk work, little exercise",
            "Light exercise 1-3 days a week",
            "Exercise 3-5 days a week",
            "Hard exercise 6-7 days a week"};
    private static final double[] ACTIVITY_FACTOR = {1.2, 1.375, 1.55, 1.725};

    static final String[] GOAL = {"Lose", "Maintain", "Gain"};
    // kcal added to maintenance, and protein grams per kg of body weight
    private static final int[] GOAL_KCAL = {-500, 0, 300};
    private static final double[] GOAL_PROTEIN = {1.6, 1.2, 1.8};

    static final class Result {
        final boolean ready;
        final int kcal, protein, bmr, maintenance;
        final String missing, note;

        Result(boolean ready, int kcal, int protein, int bmr, int maintenance, String missing, String note) {
            this.ready = ready;
            this.kcal = kcal;
            this.protein = protein;
            this.bmr = bmr;
            this.maintenance = maintenance;
            this.missing = missing;
            this.note = note;
        }
    }

    static int activity(SharedPreferences prefs) {
        int n = prefs.getInt("activity", 1);
        return n < 0 || n >= ACTIVITY.length ? 1 : n;
    }

    static int goal(SharedPreferences prefs) {
        int n = prefs.getInt("targetGoal", 1);
        return n < 0 || n >= GOAL.length ? 1 : n;
    }

    static Result of(SharedPreferences prefs) {
        double kg = number(prefs.getString("kg", ""));
        double cm = number(prefs.getString("cm", ""));
        double age = number(prefs.getString("age", ""));
        String sex = prefs.getString("sex", "");
        List<String> missing = new ArrayList<>();
        if (kg <= 0) missing.add("weight");
        if (cm <= 0) missing.add("height");
        if (age <= 0) missing.add("age");
        if (sex.isEmpty()) missing.add("gender");
        if (!missing.isEmpty()) {
            StringBuilder joined = new StringBuilder();
            for (String m : missing) {
                if (joined.length() > 0) joined.append(", ");
                joined.append(m);
            }
            return new Result(false, 0, 0, 0, 0, joined.toString(), "");
        }
        return compute(kg, cm, age, sex, activity(prefs), goal(prefs));
    }

    /** Pure calculation, kept separate so it can be unit tested. */
    static Result compute(double kg, double cm, double age, String sex, int activity, int goal) {
        // Mifflin-St Jeor: 10*kg + 6.25*cm - 5*age, +5 for men, -161 for women
        double bmr = 10 * kg + 6.25 * cm - 5 * age + ("Male".equals(sex) ? 5 : -161);
        double maintenance = bmr * ACTIVITY_FACTOR[activity];

        int adjust = GOAL_KCAL[goal];
        String note = "";
        double bmi = kg / Math.pow(cm / 100, 2);
        if (adjust < 0 && age < 18) {
            adjust = 0;
            note = "Under 18, so Aura keeps the target at maintenance instead of a deficit. "
                    + "Talk to a doctor or dietitian for a personal plan.";
        } else if (adjust < 0 && bmi < 18.5) {
            adjust = 0;
            note = "Your weight looks low for your height, so Aura keeps the target at "
                    + "maintenance instead of a deficit.";
        }

        double target = maintenance + adjust;
        // never suggest a very low intake
        double floor = "Male".equals(sex) ? 1500 : 1200;
        if (target < floor) {
            target = floor;
            if (note.isEmpty()) note = "Kept at a safe minimum. Eating below this needs medical guidance.";
        }
        int kcal = (int) (Math.round(target / 10) * 10);
        int protein = (int) Math.round(kg * GOAL_PROTEIN[goal]);
        return new Result(true, kcal, protein, (int) Math.round(bmr),
                (int) (Math.round(maintenance / 10) * 10), "", note);
    }

    private static double number(String s) {
        try { return Double.parseDouble(s.trim().replace(',', '.')); }
        catch (RuntimeException e) { return 0; }
    }

    /** "1,240 of 2,100 kcal" style helpers for the screens. */
    static String kcalLine(double eaten, Result t) {
        return String.format(Locale.US, "%,.0f of %,d kcal", eaten, t.kcal);
    }

    static String proteinLine(double eaten, Result t) {
        return String.format(Locale.US, "%.0f of %d g protein", eaten, t.protein);
    }

    static String remaining(double eaten, Result t) {
        double left = t.kcal - eaten;
        return left >= 0
                ? String.format(Locale.US, "%,.0f kcal left today", left)
                : String.format(Locale.US, "%,.0f kcal over target", -left);
    }
}
