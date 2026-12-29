package com.aura.app;

import android.content.SharedPreferences;
import java.util.*;
import java.util.regex.*;

/**
 * Aura 5.5 "organized brain": structured memory + retrieval, correction
 * learning, deterministic tool-calling, memory consolidation, prompt
 * templates with output repair, model routing, personal food vocabulary,
 * uncertainty questions, rules-engine insights and a built-in eval set.
 * Everything here is deterministic app code; the model only interprets
 * and words things. Nothing leaves the phone.
 */
final class Brain {
    private Brain() {}

    // ---------- 1. Structured memory + retrieval ----------
    static String category(String fact) {
        String f = fact.toLowerCase(Locale.US);
        if (f.contains("allerg") || f.contains("doesn't eat") || f.contains("eats ")
                || f.contains("vegetarian") || f.contains("vegan")) return "Food rules";
        if (f.startsWith("goal")) return "Goal";
        if (f.contains("sleep") || f.contains("wake") || f.contains("night")) return "Sleep";
        if (f.contains("run") || f.contains("gym") || f.contains("exercise")
                || f.contains("walk") || f.contains("train")) return "Activity";
        if (f.contains("like") || f.contains("love") || f.contains("favorite")
                || f.contains("favourite") || f.contains("hate")) return "Preferences";
        if (f.contains("kg") || f.contains("cm") || f.contains("weight")
                || f.contains("height") || f.contains("age")) return "Body";
        return "Life";
    }

    private static final String[][] TOPICS = {
        {"protein", "muscle", "egg", "chicken", "meat", "fish"},
        {"sleep", "tired", "wake", "night", "rest"},
        {"water", "drink", "thirst", "hydrat"},
        {"weight", "lose", "gain", "fat", "scale", "kg"},
        {"run", "gym", "exercise", "walk", "workout", "train"},
        {"allerg", "eat", "food", "meal", "diet", "vegetarian", "vegan"},
        {"calorie", "kcal", "target", "deficit", "surplus"},
    };

    /** Only the facts relevant to this question (max 8), grouped by category. */
    static List<String> relevant(SharedPreferences prefs, String question) {
        List<String> facts = Memory.facts(prefs);
        if (facts.size() <= 8) return facts;
        String q = question.toLowerCase(Locale.US);
        Set<String> wanted = new HashSet<>();
        for (String[] topic : TOPICS) {
            boolean hit = false;
            for (String w : topic) if (q.contains(w)) hit = true;
            if (hit) for (String w : topic) wanted.add(w);
        }
        List<String> scored = new ArrayList<>(), rest = new ArrayList<>();
        for (String f : facts) {
            String low = f.toLowerCase(Locale.US);
            boolean match = f.startsWith("Goal:") || low.contains("allerg");
            for (String w : wanted) if (low.contains(w)) match = true;
            for (String word : q.split("[^a-z]+"))
                if (word.length() > 3 && low.contains(word)) match = true;
            (match ? scored : rest).add(f);
        }
        scored.addAll(rest.subList(0, Math.min(rest.size(), Math.max(0, 8 - scored.size()))));
        return scored.subList(0, Math.min(8, scored.size()));
    }

    /** Profile + relevant facts only, instead of dumping all memory. */
    static String about(SharedPreferences prefs, String question) {
        if (!Memory.on(prefs)) return "";
        StringBuilder s = new StringBuilder();
        String kg = prefs.getString("kg", ""), cm = prefs.getString("cm", ""),
                age = prefs.getString("age", ""), sex = prefs.getString("sex", "");
        if (!kg.isEmpty()) s.append("- Weight: ").append(kg).append(" kg\n");
        if (!cm.isEmpty()) s.append("- Height: ").append(cm).append(" cm\n");
        if (!age.isEmpty()) s.append("- Age: ").append(age).append('\n');
        if (!sex.isEmpty()) s.append("- Gender: ").append(sex).append('\n');
        Targets.Result t = Targets.of(prefs);
        if (t.ready) s.append("- Daily target: ").append(t.kcal).append(" kcal, ")
                .append(t.protein).append(" g protein (goal: ")
                .append(Targets.GOAL[Targets.goal(prefs)].toLowerCase(Locale.US)).append(")\n");
        String summary = prefs.getString("profileSummary", "");
        if (!summary.isEmpty()) s.append("- Profile: ").append(summary).append('\n');
        Map<String, List<String>> byCat = new LinkedHashMap<>();
        for (String f : relevant(prefs, question))
            byCat.computeIfAbsent(category(f), k -> new ArrayList<>()).add(f);
        for (Map.Entry<String, List<String>> e : byCat.entrySet())
            for (String f : e.getValue())
                s.append("- [").append(e.getKey()).append("] ").append(f).append('\n');
        String usual = usualFoods(prefs);
        if (!usual.isEmpty()) s.append("- Usual foods/portions: ").append(usual).append('\n');
        return s.toString();
    }

    // ---------- 2. Correction learning + 7. personal vocabulary ----------
    /** Learns the user's real portion for a food (running average). */
    static void learnPortion(SharedPreferences prefs, String name, double grams) {
        if (name == null || grams < 5 || grams > 3000) return;
        String key = "portion|" + name.toLowerCase(Locale.US).trim();
        String old = prefs.getString(key, "");
        double avg = grams; int n = 1;
        try {
            String[] p = old.split("\\|");
            if (p.length == 2) { n = Integer.parseInt(p[1]) + 1;
                avg = (Double.parseDouble(p[0]) * (n - 1) + grams) / n; }
        } catch (NumberFormatException ignored) {}
        prefs.edit().putString(key, Math.round(avg) + "|" + Math.min(n, 20)).apply();
    }

    static double usualPortion(SharedPreferences prefs, String name) {
        String old = prefs.getString("portion|" + name.toLowerCase(Locale.US).trim(), "");
        try { return Double.parseDouble(old.split("\\|")[0]); }
        catch (Exception e) { return -1; }
    }

    /** Most-logged foods in the last 30 days with learned portions. */
    static String usualFoods(SharedPreferences prefs) {
        Map<String, int[]> count = new HashMap<>();
        Map<String, Double> grams = new HashMap<>();
        for (int i = -29; i <= 0; i++)
            for (FoodLog.Entry e : FoodLog.load(prefs, i)) {
                count.computeIfAbsent(e.name, k -> new int[1])[0]++;
                grams.merge(e.name, e.grams, Double::sum);
            }
        List<String> names = new ArrayList<>(count.keySet());
        names.sort((x, y) -> count.get(y)[0] - count.get(x)[0]);
        StringBuilder s = new StringBuilder();
        for (String name : names.subList(0, Math.min(6, names.size()))) {
            if (count.get(name)[0] < 2) continue;
            double learned = usualPortion(prefs, name);
            double g = learned > 0 ? learned : grams.get(name) / count.get(name)[0];
            if (s.length() > 0) s.append("; ");
            s.append(name).append(" ~").append(Math.round(g)).append(" g");
        }
        return s.toString();
    }

    // ---------- 3. Deterministic tool-calling ----------
    /** Exact actions by chat. Returns the reply, or null to use the model. */
    static String tool(MainActivity a, String message) {
        String q = message.trim().toLowerCase(Locale.US);
        Matcher water = Pattern.compile(
                "(?:log|add|drank|drink)?\\s*(\\d{2,4})\\s*(ml|l|liters?|litres?)\\b.*\\b(water|drink)?").matcher(q);
        if ((q.contains("water") || q.startsWith("log") || q.startsWith("add") || q.contains("drank"))
                && water.find() && !q.contains("?")) {
            double amount = Double.parseDouble(water.group(1));
            int ml = (int) Math.round(water.group(2).startsWith("l") ? amount * 1000 : amount);
            if (ml >= 30 && ml <= 3000) {
                a.db.add(ml);
                return "Logged " + ml + " ml of water.\n" + chart(a);
            }
        }
        if (q.matches(".*\\b(how much|total|today).*(protein|calorie|kcal|water|drank).*")
                || q.matches(".*\\b(protein|calories|kcal|water) (today|so far)\\b.*")) {
            List<FoodLog.Entry> food = FoodLog.load(a.prefs, 0);
            Targets.Result t = Targets.of(a.prefs);
            return chart(a);
        }
        if (q.startsWith("log ") || q.startsWith("add ") || q.startsWith("ate ")) {
            String food = message.trim().substring(message.trim().indexOf(' ') + 1);
            List<FoodLog.Entry> known = QuickParse.parse(food, MyFoods.all(a.prefs));
            if (known != null && !known.isEmpty()) {
                List<FoodLog.Entry> log = FoodLog.load(a.prefs, 0);
                StringBuilder names = new StringBuilder();
                for (FoodLog.Entry e : known) {
                    log.add(e.at(System.currentTimeMillis()));
                    learnPortion(a.prefs, e.name, e.grams);
                    if (names.length() > 0) names.append(", ");
                    names.append(e.name).append(" (").append(Math.round(e.kcal)).append(" kcal)");
                }
                FoodLog.save(a.prefs, 0, log);
                return "Logged " + names + ".\n" + chart(a);
            }
        }
        return null;
    }

    /** Encoded for Food.chartCard: CHART|kcal|kcalTarget|protein|proteinTarget|waterMl|waterGoal */
    static String chart(MainActivity a) {
        List<FoodLog.Entry> food = FoodLog.load(a.prefs, 0);
        Targets.Result t = Targets.of(a.prefs);
        return "CHART|" + Math.round(FoodLog.kcal(food)) + "|" + (t.ready ? t.kcal : 0)
                + "|" + Math.round(FoodLog.protein(food)) + "|" + (t.ready ? t.protein : 0)
                + "|" + a.db.total(DB.day(0)) + "|" + a.goalFor(0);
    }

    // ---------- 4. Memory consolidation ----------
    /** Dedupes, drops stale body facts, rebuilds the profile summary. */
    static String consolidate(SharedPreferences prefs) {
        List<String> facts = Memory.facts(prefs);
        Set<String> seen = new HashSet<>();
        List<String> kept = new ArrayList<>();
        int removed = 0;
        for (String f : facts) {
            String low = f.toLowerCase(Locale.US).trim();
            boolean stale = low.matches(".*\\b(weight|height|age)\\b.*\\d.*")
                    && (low.contains("kg") || low.contains("cm") || low.contains("years"));
            if (stale || !seen.add(low)) { removed++; continue; }
            kept.add(f);
        }
        boolean goalSeen = false;
        for (int i = kept.size() - 1; i >= 0; i--)
            if (kept.get(i).startsWith("Goal:")) {
                if (goalSeen) { kept.remove(i); removed++; } else goalSeen = true;
            }
        JSONArrayWrap.store(prefs, kept);
        Map<String, Integer> cats = new LinkedHashMap<>();
        for (String f : kept) cats.merge(category(f), 1, Integer::sum);
        StringBuilder summary = new StringBuilder();
        for (Map.Entry<String, Integer> e : cats.entrySet()) {
            if (summary.length() > 0) summary.append(", ");
            summary.append(e.getKey().toLowerCase(Locale.US)).append(" (").append(e.getValue()).append(")");
        }
        prefs.edit().putString("profileSummary", summary.toString())
                .putLong("lastConsolidate", System.currentTimeMillis()).apply();
        return "Memory organized: " + kept.size() + " facts kept"
                + (removed > 0 ? ", " + removed + " duplicate/stale removed" : "")
                + (summary.length() > 0 ? ". Categories: " + summary : "") + ".";
    }

    static void consolidateWeekly(SharedPreferences prefs) {
        long last = prefs.getLong("lastConsolidate", 0);
        if (System.currentTimeMillis() - last > 7L * 86400000L) consolidate(prefs);
    }

    /** Small wrapper so Brain does not duplicate Memory's storage format. */
    private static final class JSONArrayWrap {
        static void store(SharedPreferences prefs, List<String> facts) {
            org.json.JSONArray all = new org.json.JSONArray();
            for (String f : facts) all.put(f);
            prefs.edit().putString("aiMemory", all.toString()).apply();
        }
    }

    // ---------- 5. Prompt templates + output repair ----------
    static final String FOOD_TEMPLATE =
            "Reply ONLY with one line per food, exact form:\n"
            + "FOOD|name|grams|kcal per 100 g|protein g per 100 g\n"
            + "Then one last line: CONFIDENCE|high or low\n"
            + "If unsure about a food or portion, add: QUESTION|one short question\n";

    /** Repairs common model output slips before parsing. */
    static String repair(String text) {
        if (text == null) return "";
        String s = text.replace("```", "").replace("**", "");
        s = s.replaceAll("(?im)^\\s*[-*]\\s*(FOOD\\|)", "$1");
        s = s.replaceAll("(?i)FOOD\\s*\\|\\s*", "FOOD|");
        s = s.replaceAll("(\\d),(\\d)", "$1.$2");
        return s.trim();
    }

    // ---------- 8. Uncertainty ----------
    /** The clarifying question the model asked, or empty. */
    static String question(String text) {
        for (String line : repair(text).split("\\n")) {
            String t = line.trim();
            if (t.toUpperCase(Locale.US).startsWith("QUESTION|"))
                return t.substring(9).trim();
            if (t.toUpperCase(Locale.US).startsWith("CONFIDENCE|")
                    && t.toLowerCase(Locale.US).contains("low"))
                return "I'm not fully sure about these portions — check them before adding.";
        }
        return "";
    }

    // ---------- 6. Model routing ----------
    /** Fast (no thinking) for parsing/small talk; thinking for real advice. */
    static boolean thinkFor(String task, String question, boolean userSetting) {
        if ("photo".equals(task) || "food".equals(task) || "report".equals(task)) return false;
        if (Coach.smallTalk(question)) return false;
        String q = question.toLowerCase(Locale.US);
        boolean deep = q.length() > 140 && (q.contains("why") || q.contains("plan")
                || q.contains("should") || q.contains("how can"));
        return userSetting && deep;
    }

    // ---------- 9. Rules-engine insights ----------
    /** Deterministic pattern detection; returns one insight or empty. */
    static String insight(MainActivity a) {
        Targets.Result t = Targets.of(a.prefs);
        int lowProtein = 0, lowWater = 0, logged = 0;
        for (int i = -3; i < 0; i++) {
            List<FoodLog.Entry> food = FoodLog.load(a.prefs, i);
            if (!food.isEmpty()) {
                logged++;
                if (t.ready && FoodLog.protein(food) < t.protein * 0.7) lowProtein++;
            }
            int ml = a.db.total(DB.day(i));
            if (ml > 0 && ml < a.goalFor(i) * 0.6) lowWater++;
        }
        if (logged >= 2 && lowProtein >= 2)
            return "Protein was under 70% of target on " + lowProtein
                    + " of the last 3 logged days. One protein-rich snack could close the gap.";
        if (lowWater >= 2)
            return "Water was under 60% of goal on " + lowWater
                    + " of the last 3 days. A glass now is an easy start.";
        List<FoodLog.Entry> today = FoodLog.load(a.prefs, 0);
        if (t.ready && !today.isEmpty()) {
            double left = t.protein - FoodLog.protein(today);
            if (left > 25) return Math.round(left) + " g protein left today — "
                    + "about " + Math.max(1, Math.round(left / 12)) + " eggs' worth.";
        }
        return "";
    }

    // ---------- 10. Eval set ----------
    /** Deterministic self-checks; returns "passed/total" plus failures. */
    static String eval() {
        int pass = 0, total = 0;
        StringBuilder fail = new StringBuilder();
        Object[][] checks = {
            {"category allergy", category("Allergic to peanuts"), "Food rules"},
            {"category goal", category("Goal: lose weight"), "Goal"},
            {"repair bullets", repair("- FOOD|Egg|100|157|12"), "FOOD|Egg|100|157|12"},
            {"repair decimals", repair("FOOD|Rice|150|130,5|2,7"), "FOOD|Rice|150|130.5|2.7"},
            {"uncertainty", question("FOOD|Soup|300|50|3\nQUESTION|Chicken or pork?"),
                    "Chicken or pork?"},
            {"food parse", FoodReply.parse(repair("**FOOD|Egg|100|157|12**")).size(), 1},
            {"routing photo fast", thinkFor("photo", "what is this", true), false},
            {"routing deep", thinkFor("coach", "Why am I not losing weight and how can I plan my meals for the whole week with my budget, schedule, allergies, and daily protein target in mind?", true), true},
            {"small talk fast", thinkFor("coach", "hello", true), false},
        };
        for (Object[] c : checks) {
            total++;
            if (String.valueOf(c[1]).equals(String.valueOf(c[2]))) pass++;
            else fail.append("\n• ").append(c[0]).append(": got ").append(c[1]);
        }
        return "AI self-check: " + pass + "/" + total + " passed." + fail;
    }
}
