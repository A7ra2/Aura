package com.aura.app;
import java.util.*;
import java.util.regex.*;
/** Smart chat commands: add/rename/delete foods, log, water, targets. */
final class Commands {
    static String run(MainActivity a, String q) {
        String s = q.trim();
        boolean slash = s.startsWith("/");
        if (slash) s = s.substring(1).trim();
        String low = s.toLowerCase(Locale.US);
        if (low.equals("help") || low.isEmpty())
            return "Commands:\n/plan\n/grocery\n/my usual\n/help\n/add food called [name], [kcal] kcal, [protein] protein\n/rename [old] to [new]\n/list my foods\n/delete food [name]\n/add [amount] ml water";
        if (low.equals("plan"))
            return "Meal plan (tap + Commands to log):\n• Breakfast: 2 eggs + pandesal\n• Lunch: rice + century tuna\n• Dinner: rice + chicken\n• Snack: banana\nAsk Aura coach to adjust for budget/protein.";
        if (low.equals("grocery"))
            return "Grocery list:\n• Eggs\n• Rice\n• Century tuna\n• Chicken\n• Banana\n• Pandesal";
        if (low.equals("my usual"))
            return "Your usual: " + (Brain.usualFoods(a.prefs).isEmpty() ? "log foods a few times and I will learn it." : Brain.usualFoods(a.prefs));
        Matcher m;
        // add food called ham ... 200 kcal and 40 protein (per 100g)
        m = Pattern.compile("(?:add|save|create)(?: a)? food (?:called |named )?(.+?)(?: it has| on a canned| per 100|,).*?(\\d+(?:\\.\\d+)?) ?kcal.*?(\\d+(?:\\.\\d+)?) ?(?:g )?protein", Pattern.CASE_INSENSITIVE).matcher(s);
        if (m.find()) {
            String name = clean(m.group(1));
            double kcal = num(m.group(2)), pro = num(m.group(3));
            if (kcal > 0 && kcal <= 900 && pro >= 0 && pro <= 100) {
                MyFoods.put(a.prefs, MyFoods.OWN, cap(name), kcal, pro, 100);
                return "Saved " + cap(name) + ": " + Math.round(kcal) + " kcal, " + pro + " g protein per 100 g. Say \"100 g " + name + "\" to log it.";
            }
        }
        // rename X to Y
        m = Pattern.compile("rename (.+?) to (.+)", Pattern.CASE_INSENSITIVE).matcher(s);
        if (m.find()) {
            String from = clean(m.group(1)), to = cap(clean(m.group(2)));
            for (String key : new String[]{MyFoods.OWN, MyFoods.CACHE})
                for (Foods.Food f : MyFoods.load(a.prefs, key))
                    if (f.name.equalsIgnoreCase(from)) {
                        MyFoods.remove(a.prefs, key, f.name);
                        MyFoods.put(a.prefs, MyFoods.OWN, to, f.kcal, f.protein, f.serving);
                        return "Renamed " + f.name + " to " + to + ".";
                    }
            return "I don't have a saved food called " + from + ".";
        }
        // delete/remove my food X
        m = Pattern.compile("(?:delete|remove) (?:my )?food (.+)", Pattern.CASE_INSENSITIVE).matcher(s);
        if (m.find()) {
            String name = clean(m.group(1));
            MyFoods.remove(a.prefs, MyFoods.OWN, name);
            MyFoods.remove(a.prefs, MyFoods.CACHE, name);
            return "Deleted " + name + ".";
        }
        // list my foods
        if (low.matches(".*(list|show) my foods?.*")) {
            List<Foods.Food> own = MyFoods.load(a.prefs, MyFoods.OWN);
            if (own.isEmpty()) return "No saved foods yet. Say: add food called [name], [kcal] kcal, [protein] protein.";
            StringBuilder b = new StringBuilder("Your foods:");
            for (Foods.Food f : own) b.append("\n• ").append(f.name).append(" — ")
                .append(Math.round(f.kcal)).append(" kcal, ").append(f.protein).append(" g protein /100 g");
            return b.toString();
        }
        // water
        m = Pattern.compile("(?:add|drink|drank|water) (\\d{1,4}) ?ml(?: water)?", Pattern.CASE_INSENSITIVE).matcher(s);
        if (m.find()) {
            int ml = Integer.parseInt(m.group(1));
            if (ml < 1 || ml > 3000) return "Water amount must be 1-3000 ml.";
            a.add(ml, "Water", 0);
            return "Added " + ml + " ml water.";
        }
        if (slash) return "Unknown command. Type /help";
        return null;
    }
    private static String clean(String s){return s.replaceAll("(?i)\\b(on a canned|per 100.*|it has.*)$","").trim();}
    private static String cap(String s){return s.isEmpty()?s:Character.toUpperCase(s.charAt(0))+s.substring(1);}
    private static double num(String s){try{return Double.parseDouble(s);}catch(Exception e){return -1;}}
}
