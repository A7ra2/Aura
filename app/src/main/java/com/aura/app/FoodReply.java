package com.aura.app;

import java.util.*;

/** Turns the model's "FOOD|name|grams|kcal per 100 g|protein per 100 g" lines into numbers. */
final class FoodReply {
    static final class Item {
        final String name; final double grams, kcal, protein; final boolean estimate;
        Item(String name, double grams, double kcal, double protein, boolean estimate) {
            this.name = name; this.grams = grams; this.kcal = kcal; this.protein = protein; this.estimate = estimate;
        }
        String row() { return name + (estimate ? " (AI estimate)" : "") + "|" + grams + "|" + kcal + "|" + protein; }
    }

    static List<Item> parse(String reply) {
        List<Item> items = new ArrayList<>();
        for (String line : reply.split("\n")) {
            String clean = line.replace("`", "").replace("*", "").trim();
            int at = clean.indexOf("FOOD|");
            String[] f = clean.substring(Math.max(0, at)).split("\\|");
            if (at < 0) {
                // the model sometimes writes "Egg|Egg, whole|100|157|12" without the FOOD tag
                if (f.length < 4) continue;
                if (f.length > 4) f = java.util.Arrays.copyOfRange(f, f.length - 5, f.length);
                else f = new String[]{"", f[0], f[1], f[2], f[3]};
            }
            if (f.length < 3) continue;
            String name = f[1].trim();
            double grams = number(f[2]);
            if (name.isEmpty() || !(grams > 0 && grams <= 3000)) continue;
            double per = f.length > 3 ? number(f[3]) : -1, pro = f.length > 4 ? number(f[4]) : -1;
            boolean estimate = true;
            Foods.Food known = Foods.find(name, Collections.<Foods.Food>emptyList());
            if (known != null) { name = known.name; per = known.kcal; pro = known.protein; estimate = false; }
            // nothing edible goes above 900 kcal or 100 g protein per 100 g
            if (!(per >= 0 && per <= 900 && pro >= 0 && pro <= 100)) continue;
            items.add(new Item(name, grams, per * grams / 100, pro * grams / 100, estimate));
        }
        return items;
    }

    private static double number(String s) {
        try { return Double.parseDouble(s.replaceAll("[^0-9.]", "")); }
        catch (NumberFormatException e) { return -1; }
    }
}
