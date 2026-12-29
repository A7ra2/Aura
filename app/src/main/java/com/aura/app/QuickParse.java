package com.aura.app;

import java.util.*;
import java.util.regex.*;

/** Splits messages such as "I ate 2 eggs and 1 cup of rice" into foods and amounts. */
final class QuickParse {
    static final class Part {
        final String count, unit, name;
        Part(String count, String unit, String name) { this.count = count; this.unit = unit; this.name = name; }
    }

    private static final Pattern LEAD = Pattern.compile(
            "^(?:(?:today|for (?:breakfast|lunch|dinner|a snack))[, ]+)?(?:i(?:'ve| have)? (?:just )?(?:ate|eat|eaten|had|drank|drink)|ate|eat|had|add|log|"
            + "(?:how (?:much|many) )?(?:protein|calories|kcal)(?: and (?:protein|calories))? (?:is |are )?(?:in|of))\\s+");
    private static final Pattern TAIL = Pattern.compile("\\s+(?:today|for (?:breakfast|lunch|dinner|a snack))$");
    private static final Pattern PART = Pattern.compile(
            "^(?:((?:half an?|half|an?|one|two|three|four|five|six)(?![a-z])|\\d+/\\d+|\\d+(?:\\.\\d+)?)\\s*)?"
            + "(?:(kg|gram+m?s?|g|cups?|slices?|pieces?|pcs?|glass(?:es)?|cans?|ml|bowls?|servings?)(?![a-z])\\s*(?:of\\s+)?)?(.+)$");
    private static final Pattern NOT_FOOD = Pattern.compile(
            "\\b(how|what|why|when|should|can|is|are|do|does|hours?|minutes?|days?|weeks?|years?|sleep|water|steps?|times?|not|no)\\b");

    /** The foods in a message, or null if it does not look like a list of food. */
    static List<Part> split(String message, List<Foods.Food> own) {
        String s = message.toLowerCase(Locale.US).trim().replace('\u2019', '\'');
        boolean question = s.endsWith("?");
        s = s.replaceAll("[.!?]+$", "");
        Matcher lead = LEAD.matcher(s);
        boolean led = lead.find();
        if (led) s = s.substring(lead.end());
        s = TAIL.matcher(s).replaceFirst("");
        List<Part> parts = new ArrayList<>();
        for (String piece : s.split("\\s*(?:,|\\+|&|\\band\\b|\\bwith\\b)\\s*")) {
            if (piece.isEmpty()) continue;
            Matcher m = PART.matcher(piece.trim());
            if (!m.matches()) return null;
            Part p = new Part(m.group(1), m.group(2), m.group(3).trim());
            if (Foods.find(p.name, own) == null) {
                // an unknown name counts as food only when the sentence clearly says so
                boolean amount = p.unit != null || (p.count != null && Character.isDigit(p.count.charAt(0)));
                if (!(led || (amount && !question)) || p.name.split("\\s+").length > 4 || NOT_FOOD.matcher(p.name).find()) return null;
            }
            parts.add(p);
        }
        return parts.isEmpty() ? null : parts;
    }

    /** Grams for one part, or -1 if the amount is unclear. Pass null for a food that is not in the lists. */
    static double grams(Part p, Foods.Food food) {
        double piece = food == null ? 100 : food.piece, cup = food == null ? 240 : food.cup, serving = food == null ? 100 : food.serving;
        double n = p.count == null ? 1 : number(p.count), grams;
        String u = p.unit;
        if (u == null) {
            if (p.count == null) grams = serving;
            else if (piece > 0) grams = n * piece;
            else if (n == 1) grams = serving;
            else return -1;                       // "2 rice" is unclear
        } else if (u.equals("kg")) grams = n * 1000;
        else if (u.equals("g") || u.startsWith("gram")) grams = n;
        else if (u.startsWith("cup") || u.startsWith("glass")) grams = n * cup;
        else if (u.startsWith("bowl")) grams = n * (cup > 0 ? cup * 1.5 : serving);
        else if (u.startsWith("serving")) grams = n * serving;
        else if (u.startsWith("slice") || u.startsWith("p")) grams = n * piece;
        else if (u.startsWith("can")) grams = n * serving;
        else grams = n * 1.03;                    // ml
        return grams >= 1 && grams <= 3000 ? grams : -1;
    }

    /** All foods from the built-in and own lists, or null if any part is unknown. */
    static List<FoodLog.Entry> parse(String message, List<Foods.Food> own) {
        List<Part> parts = split(message, own);
        if (parts == null) return null;
        List<FoodLog.Entry> list = new ArrayList<>();
        for (Part p : parts) {
            Foods.Food food = Foods.find(p.name, own);
            double grams = food == null ? -1 : grams(p, food);
            if (grams < 0) return null;
            list.add(food.entry(grams));
        }
        return list;
    }

    private static double number(String s) {
        if (s.startsWith("half")) return .5;
        String[] words = {"one", "two", "three", "four", "five", "six"};
        for (int i = 0; i < words.length; i++) if (words[i].equals(s)) return i + 1;
        if (s.equals("a") || s.equals("an")) return 1;
        int slash = s.indexOf('/');
        if (slash < 0) return Double.parseDouble(s);
        double below = Double.parseDouble(s.substring(slash + 1));
        return below == 0 ? 0 : Double.parseDouble(s.substring(0, slash)) / below;
    }
}
