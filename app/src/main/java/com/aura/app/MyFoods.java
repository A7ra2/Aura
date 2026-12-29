package com.aura.app;

import android.content.SharedPreferences;
import java.util.*;

/**
 * Foods saved by the user ("myFoods") and online results remembered for reuse ("foodCache").
 * One food per line: name|kcal|protein|serving grams.
 */
final class MyFoods {
    static final String OWN = "myFoods", CACHE = "foodCache";

    static String clean(String name) { return name.replace('|', ' ').replace('\n', ' ').trim(); }

    static List<Foods.Food> load(SharedPreferences prefs, String key) {
        List<Foods.Food> list = new ArrayList<>();
        for (String row : prefs.getString(key, "").split("\n")) {
            String[] f = row.split("\\|");
            if (f.length < 4) continue;
            try {
                double serving = Double.parseDouble(f[3]);
                list.add(new Foods.Food(f[0], Double.parseDouble(f[1]), Double.parseDouble(f[2]), 0, 0, serving));
            } catch (NumberFormatException ignored) {}
        }
        return list;
    }
    /** Own foods first, then remembered results. */
    static List<Foods.Food> all(SharedPreferences prefs) {
        List<Foods.Food> list = load(prefs, OWN);
        list.addAll(load(prefs, CACHE));
        return list;
    }
    static void put(SharedPreferences prefs, String key, String name, double kcal, double protein, double serving) {
        List<Foods.Food> list = load(prefs, key);
        StringBuilder s = new StringBuilder(clean(name) + "|" + kcal + "|" + protein + "|" + serving);
        int kept = 1;
        for (Foods.Food f : list)
            if (!f.name.equalsIgnoreCase(clean(name)) && kept++ < 200) s.append('\n').append(row(f));
        prefs.edit().putString(key, s.toString()).apply();
    }
    static void remove(SharedPreferences prefs, String key, String name) {
        StringBuilder s = new StringBuilder();
        for (Foods.Food f : load(prefs, key))
            if (!f.name.equalsIgnoreCase(name)) s.append(s.length() > 0 ? "\n" : "").append(row(f));
        prefs.edit().putString(key, s.toString()).apply();
    }
    private static String row(Foods.Food f) { return f.name + "|" + f.kcal + "|" + f.protein + "|" + f.serving; }
}
