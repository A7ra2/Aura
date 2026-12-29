package com.aura.app;

import android.content.SharedPreferences;
import android.text.InputType;
import android.view.Gravity;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** What the AI remembers about the user. Kept in the app's own storage, visible and removable. */
final class Memory {
    private static final int MOST = 40;

    static boolean on(SharedPreferences prefs) { return prefs.getBoolean("remember", true); }

    static List<String> facts(SharedPreferences prefs) {
        List<String> list = new ArrayList<>();
        try {
            JSONArray all = new JSONArray(prefs.getString("aiMemory", "[]"));
            for (int i = 0; i < all.length(); i++) list.add(all.getString(i));
        } catch (JSONException e) {
            android.util.Log.w("HydrateMemory", "Could not read memory", e);
        }
        return list;
    }

    private static void store(SharedPreferences prefs, List<String> facts) {
        JSONArray all = new JSONArray();
        for (String f : facts) all.put(f);
        prefs.edit().putString("aiMemory", all.toString()).apply();
    }

    /** Adds a short fact once. A new goal replaces the old one. */
    static boolean add(SharedPreferences prefs, String fact) {
        String f = fact.trim().replaceAll("\\s+", " ");
        if (f.length() < 3 || f.length() > 140) return false;
        List<String> list = facts(prefs);
        for (String old : list) if (old.equalsIgnoreCase(f)) return false;
        if (f.startsWith("Goal: ")) for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).startsWith("Goal: ")) list.remove(i);
        list.add(f);
        while (list.size() > MOST) list.remove(0);
        store(prefs, list);
        return true;
    }

    static void remove(SharedPreferences prefs, String fact) {
        List<String> list = facts(prefs);
        list.remove(fact);
        store(prefs, list);
    }

    /** Saves the weight and keeps one entry per day, so change over time can be seen. */
    static void setWeight(SharedPreferences prefs, double kg) {
        String today = DB.day(0), value = number(kg);
        List<String> rows = new ArrayList<>();
        for (String row : prefs.getString("weights", "").split("\n"))
            if (!row.isEmpty() && !row.startsWith(today + "|")) rows.add(row);
        rows.add(today + "|" + value);
        while (rows.size() > 200) rows.remove(0);
        prefs.edit().putString("kg", value).putString("weights", android.text.TextUtils.join("\n", rows)).apply();
    }

    /** Oldest first: {date, kg}. */
    static List<String[]> weights(SharedPreferences prefs) {
        List<String[]> list = new ArrayList<>();
        for (String row : prefs.getString("weights", "").split("\n")) {
            String[] p = row.split("\\|");
            if (p.length == 2) list.add(p);
        }
        return list;
    }

    static String number(double n) {
        return n == Math.rint(n) ? String.format(Locale.US, "%.0f", n) : String.format(Locale.US, "%.1f", n);
    }

    private static final String I_AM = "\\b(?:i am|i'm|im)\\s+(?:now |about |around |currently )?";
    private static final Pattern WEIGHT = Pattern.compile("(?:\\bi (?:now )?weigh|\\bmy (?:current )?weight is(?: now)?|^weight:?)\\s*"
            + "(?:about |around )?(\\d{2,3}(?:\\.\\d+)?)\\s*(kgs?|kilos?|kilograms?|lbs?|pounds)?\\b");
    private static final Pattern WEIGHT_AM = Pattern.compile(I_AM + "(\\d{2,3}(?:\\.\\d+)?)\\s*(kgs?|kilos?|kilograms?|lbs?|pounds)\\b"
            + "(?!\\s*(?:over|more|heavier|lighter|under|less|away))");
    private static final Pattern HEIGHT = Pattern.compile("(?:" + I_AM + "|\\bmy height is\\s+|^height:?\\s*)(\\d{3}(?:\\.\\d+)?)\\s*(?:cm|centimet)");
    private static final Pattern FEET = Pattern.compile("(?:" + I_AM + "|\\bmy height is\\s+)([4-7])\\s*(?:'|ft|feet|foot)\\s*(1[01]|\\d)?(?!\\d)");
    private static final Pattern AGE = Pattern.compile(I_AM + "(\\d{1,2})\\s*(?:years? old|yrs? old|y/o)|\\bmy age is (\\d{1,2})");
    private static final Pattern GOAL = Pattern.compile("\\bi(?:'m| am)? (?:want|need|trying|would like|plan)(?:ning)? (?:to )?"
            + "(lose|gain|maintain|build)\\s+(?:some |my |more )?(weight|muscle|\\d+ ?(?:kg|kilos?|lbs?|pounds))");
    private static final Pattern ALLERGY = Pattern.compile("(?:" + I_AM + "allergic to|\\bi have an? (?=[a-z ]+ allergy))\\s*(.+)");
    private static final Pattern DIET = Pattern.compile(I_AM + "(?:a )?(vegetarian|vegan|pescatarian)\\b");
    private static final Pattern AVOID = Pattern.compile("\\bi (?:don't|do not|can't|cannot) eat (.+)");
    private static final Pattern REMEMBER = Pattern.compile("(?i)^\\s*(?:please\\s+)?remember(?:\\s+that)?\\s+(.+)$");

    /** Picks up details the user states about themselves. Returns what was newly saved. */
    static List<String> learn(SharedPreferences prefs, String message) {
        List<String> saved = new ArrayList<>();
        if (!on(prefs) || Safety.reply(message) != null) return saved;
        String s = message.toLowerCase(Locale.US).replace('\u2019', '\'');
        boolean matched = false;
        for (String clause : s.split("[;!?\\n]+|[.,](?!\\d)|\\band\\b|\\bbut\\b")) {
            String c = clause.trim();
            if (c.matches("^(if|should|can|do|does|am|is|what|how|would)\\b.*")) continue;
            Matcher m = WEIGHT.matcher(c);
            boolean weight = m.find();
            if (!weight) { m = WEIGHT_AM.matcher(c); weight = m.find(); }
            if (weight) {
                double kg = Double.parseDouble(m.group(1));
                if (m.group(2) != null && (m.group(2).startsWith("lb") || m.group(2).startsWith("pound"))) kg *= 0.45359237;
                if (kg >= 30 && kg <= 250) {
                    matched = true;
                    if (!number(kg).equals(prefs.getString("kg", ""))) saved.add("Weight " + number(kg) + " kg");
                    setWeight(prefs, Double.parseDouble(number(kg)));
                }
            }
            double cm = 0;
            m = HEIGHT.matcher(c);
            if (m.find()) cm = Double.parseDouble(m.group(1));
            m = FEET.matcher(c);
            if (cm == 0 && m.find()) cm = Math.round(Integer.parseInt(m.group(1)) * 30.48
                    + (m.group(2) == null ? 0 : Integer.parseInt(m.group(2)) * 2.54));
            if (cm >= 100 && cm <= 230) {
                matched = true;
                if (!number(cm).equals(prefs.getString("cm", ""))) saved.add("Height " + number(cm) + " cm");
                prefs.edit().putString("cm", number(cm)).apply();
            }
            m = AGE.matcher(c);
            if (m.find()) {
                String age = m.group(1) != null ? m.group(1) : m.group(2);
                matched = true;
                if (!age.equals(prefs.getString("age", ""))) saved.add("Age " + age);
                prefs.edit().putString("age", age).apply();
            }
            m = GOAL.matcher(c);
            if (m.find()) {
                String what = m.group(2).equals("muscle") ? "build muscle"
                        : (m.group(1).equals("build") ? "gain" : m.group(1)) + " weight";
                matched = true;
                if (add(prefs, "Goal: " + what)) saved.add("Goal: " + what);
            }
        }
        // whole sentences, so that a list such as "eggs and milk" stays together
        for (String sentence : s.split("[;!?\\n]+|\\.(?!\\d)")) {
            String c = sentence.trim().replaceAll(",? (?:but|so|what|how|can|should|could)\\b.*$", "");
            if (c.startsWith("if ")) continue;
            String fact = null;
            Matcher m = ALLERGY.matcher(c);
            if (m.find()) fact = "Allergic to " + m.group(1).replaceAll(" allergy$", "");
            m = DIET.matcher(c);
            if (m.find()) fact = "Eats " + m.group(1);
            m = AVOID.matcher(c);
            if (m.find() && !m.group(1).matches(".*\\b(yet|today|now|anything)\\b.*")) fact = "Doesn't eat " + m.group(1);
            if (fact != null) {
                matched = true;
                if (add(prefs, fact)) saved.add(fact);
            }
        }
        Matcher m = REMEMBER.matcher(message.trim());
        if (!matched && m.find() && !message.trim().endsWith("?")) {
            String fact = m.group(1).replaceAll("[.!]+$", "");
            if (add(prefs, fact)) saved.add(fact);
        }
        return saved;
    }

    /** Short description for the AI, or empty. */
    static String about(SharedPreferences prefs) {
        if (!on(prefs)) return "";
        StringBuilder s = new StringBuilder();
        String kg = prefs.getString("kg", ""), cm = prefs.getString("cm", ""), age = prefs.getString("age", "");
        if (!kg.isEmpty()) s.append("- Weight: ").append(kg).append(" kg\n");
        if (!cm.isEmpty()) s.append("- Height: ").append(cm).append(" cm\n");
        if (!age.isEmpty()) s.append("- Age: ").append(age).append('\n');
        String sex = prefs.getString("sex", "");
        if (!sex.isEmpty()) s.append("- Gender: ").append(sex).append('\n');
        Targets.Result target = Targets.of(prefs);
        if (target.ready) s.append("- Daily target: ").append(target.kcal).append(" kcal, ")
                .append(target.protein).append(" g protein (goal: ")
                .append(Targets.GOAL[Targets.goal(prefs)].toLowerCase(Locale.US))
                .append(", activity: ").append(Targets.ACTIVITY[Targets.activity(prefs)]
                        .toLowerCase(Locale.US)).append(")\n");
        for (String f : facts(prefs)) s.append("- ").append(f).append('\n');
        return s.toString();
    }

    /** See, add and remove what is remembered. */
    static void sheet(MainActivity a) {
        a.hideKeyboard();
        Sheet sheet = new Sheet(a, "AI memory", "Saved in this app. Included in your backups.", false);
        sheet.toggle("Remember things about me", "Also lets the AI use what is saved", "remember", true, a::render);
        String kg = a.prefs.getString("kg", ""), cm = a.prefs.getString("cm", ""), age = a.prefs.getString("age", "");
        Targets.Result target = Targets.of(a.prefs);
        sheet.option(R.drawable.ic_coach, "My details", "Weight " + (kg.isEmpty() ? "–" : kg + " kg")
                + "  •  Height " + (cm.isEmpty() ? "–" : cm + " cm") + "  •  Age " + (age.isEmpty() ? "–" : age)
                + (target.ready ? "\nDaily target: " + target.kcal + " kcal  •  " + target.protein + " g protein"
                        : "\nAdd " + target.missing + " for a daily target"), () -> details(a));
        List<String> facts = facts(a.prefs);
        if (facts.isEmpty()) a.put(sheet.content, a.text("Nothing else saved yet. Tell Aura something like "
                + "\"I'm allergic to peanuts\".", 13, a.muted(), false), 10);
        for (String fact : facts) {
            LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(a.shape(a.tint(), 16));
            row.setPadding(a.dp(14), a.dp(2), a.dp(2), a.dp(2));
            row.addView(a.text(fact, 14, a.ink(), false), new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(a.iconButton(R.drawable.ic_close, "Forget " + fact, a.tint(), a.muted(), () -> {
                remove(a.prefs, fact);
                sheet.dismiss();
                sheet(a);
                a.render();
            }), new LinearLayout.LayoutParams(a.dp(44), a.dp(44)));
            a.put(sheet.content, row, 8);
        }
        sheet.option(R.drawable.ic_coach, "Organize memory", "Remove duplicates and stale facts", () -> {
            a.toast(Brain.consolidate(a.prefs)); sheet.dismiss(); sheet(a); a.render();
        });
        sheet.option(R.drawable.ic_coach, "AI self-check", Brain.eval(), () -> a.toast(Brain.eval()));
        EditText more = a.labelled(sheet.content, "Add something to remember", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        sheet.button("Save", () -> {
            if (!add(a.prefs, more.getText().toString())) { a.toast("Write something new, up to 140 letters"); return; }
            sheet.dismiss();
            sheet(a);
            a.render();
        });
        sheet.show();
    }

    static void details(MainActivity a) {
        a.hideKeyboard();
        Sheet sheet = new Sheet(a, "My details", "Used for your daily target and advice. "
                + "Leave blank what you don't want saved.", true);
        int decimal = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        EditText kg = a.labelled(sheet.content, "Weight (kg)", a.prefs.getString("kg", ""), decimal);
        EditText cm = a.labelled(sheet.content, "Height (cm)", a.prefs.getString("cm", ""), decimal);
        EditText age = a.labelled(sheet.content, "Age", a.prefs.getString("age", ""), InputType.TYPE_CLASS_NUMBER);
        a.put(sheet.content, a.text("Gender, for the calorie calculation", 12, a.muted(), false), 10);
        String[] sexes = {"", "Female", "Male"};
        String[] sex = {a.prefs.getString("sex", "")};
        sheet.choices(new String[]{"Not set", "Female", "Male"}, sex[0].equals("Female") ? 1 : sex[0].equals("Male") ? 2 : 0,
                i -> sex[0] = sexes[i]);
        a.put(sheet.content, a.text("Activity level", 12, a.muted(), false), 14);
        int[] activity = {Targets.activity(a.prefs)};
        sheet.choices(Targets.ACTIVITY, activity[0], i -> activity[0] = i);
        a.put(sheet.content, a.text("Low: desk work  •  Light: exercise 1-3 days  •  "
                + "Moderate: 3-5 days  •  High: 6-7 days", 12, a.muted(), false), 6);
        a.put(sheet.content, a.text("Goal", 12, a.muted(), false), 14);
        int[] goal = {Targets.goal(a.prefs)};
        sheet.choices(Targets.GOAL, goal[0], i -> goal[0] = i);
        sheet.button("Save", () -> {
            double w = value(kg, 30, 250), h = value(cm, 100, 230), y = value(age, 5, 110);
            if (w < 0 || h < 0 || y < 0) { a.toast("Weight 30–250 kg, height 100–230 cm, age 5–110"); return; }
            if (w > 0) setWeight(a.prefs, w);
            SharedPreferences.Editor edit = a.prefs.edit();
            if (w == 0) edit.remove("kg").remove("weights");
            if (h == 0) edit.remove("cm"); else edit.putString("cm", number(h));
            if (y == 0) edit.remove("age"); else edit.putString("age", number(y));
            edit.putString("sex", sex[0]);
            edit.putInt("activity", activity[0]).putInt("targetGoal", goal[0]);
            edit.apply();
            sheet.dismiss();
            a.render();
        });
        sheet.show();
    }

    /** 0 when blank, -1 when outside the range. */
    private static double value(EditText e, double min, double max) {
        String s = e.getText().toString().trim().replace(',', '.');
        if (s.isEmpty()) return 0;
        try {
            double n = Double.parseDouble(s);
            return n >= min && n <= max ? n : -1;
        } catch (NumberFormatException x) { return -1; }
    }
}
