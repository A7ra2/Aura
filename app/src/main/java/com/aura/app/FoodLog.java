package com.aura.app;

import android.content.SharedPreferences;
import java.util.*;

/** Food entries per day, stored as "name|grams|kcal|protein" lines (same format as version 1). */
final class FoodLog {
    static final class Entry {
        final String name; final double grams, kcal, protein;
        /** When it was logged, or 0 for entries saved by older versions. */
        final long time;
        Entry(String name, double grams, double kcal, double protein) { this(name, grams, kcal, protein, 0); }
        Entry(String name, double grams, double kcal, double protein, long time) {
            this.name = name; this.grams = grams; this.kcal = kcal; this.protein = protein; this.time = time;
        }
        String row() { return name + "|" + grams + "|" + kcal + "|" + protein + (time > 0 ? "|" + time : ""); }
        Entry at(long when) { return new Entry(name, grams, kcal, protein, when); }
        /** The same food at a different weight. */
        Entry resize(double newGrams) {
            double k = newGrams / grams;
            return new Entry(name, newGrams, kcal * k, protein * k, time);
        }
    }

    static List<Entry> parse(String log) {
        List<Entry> list = new ArrayList<>();
        for (String row : log.split("\n")) {
            String[] f = row.split("\\|");
            if (f.length < 4) continue;
            try {
                list.add(new Entry(f[0], Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                        f.length > 4 ? Long.parseLong(f[4]) : 0));
            } catch (NumberFormatException ignored) {}
        }
        return list;
    }
    static String format(List<Entry> list) {
        StringBuilder s = new StringBuilder();
        for (Entry e : list) { if (s.length() > 0) s.append('\n'); s.append(e.row()); }
        return s.toString();
    }
    static List<Entry> load(SharedPreferences prefs, int offset) {
        return parse(prefs.getString("food" + DB.day(offset), ""));
    }
    static void save(SharedPreferences prefs, int offset, List<Entry> list) {
        prefs.edit().putString("food" + DB.day(offset), format(list)).apply();
    }
    static double kcal(List<Entry> list) { double n = 0; for (Entry e : list) n += e.kcal; return n; }
    static double protein(List<Entry> list) { double n = 0; for (Entry e : list) n += e.protein; return n; }
}
