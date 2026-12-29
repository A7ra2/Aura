package com.aura.app;

import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.widget.*;

final class SettingsScreen {
    static void show(MainActivity a) {
        a.title("Settings", "Customize your Aura experience.");

        LinearLayout help = a.row(2);
        a.addSide(help, a.iconPill(R.drawable.ic_book, "How to use", a.card(), a.accent(), () -> Guide.show(a, false)));
        a.addSide(help, a.iconPill(R.drawable.ic_chip, "AI memory", a.card(), a.accent(), () -> Memory.sheet(a)));

        LinearLayout model = a.iconPill(R.drawable.ic_spark, "AI model: " + Models.NAMES[Models.selected(a)],
                a.accent(), a.ink(), () -> Models.sheet(a, true));
        model.setBackground(a.gradient(0xFF7C3AED, 0xFF5B21B6, 26));
        a.put(a.body, model, 12);

        Targets.Result target = Targets.of(a.prefs);
        if (section(a, "target", R.drawable.ic_target, "Daily target", target.ready
                ? target.kcal + " kcal  •  " + target.protein + " g protein"
                : "Add your weight, height, age, gender")) dailyTarget(a, target);
        if (section(a, "profile", R.drawable.ic_bell, "Goals and reminders", "Name, water goal, quiet hours")) profile(a);
        if (section(a, "calc", R.drawable.ic_calculator, "Water calculator", "Suggest a goal from your weight")) calculator(a);
        if (section(a, "foods", R.drawable.ic_food, "My foods", "Foods you saved")) myFoods(a);
        if (section(a, "online", R.drawable.ic_search, "Online search", "Optional keys")) online(a);
        if (section(a, "backup", R.drawable.ic_cloud, "Backup", "Save or restore your data")) backup(a);
        if (section(a, "theme", R.drawable.ic_palette, "Theme", MainActivity.NAMES[a.theme])) themes(a);
        reset(a);
    }

    /** A row that opens or closes its section. Returns true while open. */
    private static boolean section(MainActivity a, String key, int icon, String title, String summary) {
        boolean open = a.openSetting.equals(key);
        LinearLayout row = a.panel(10);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(a.icon(icon, a.accent()), new LinearLayout.LayoutParams(a.dp(30), a.dp(30)));
        LinearLayout text = a.column();
        a.put(text, a.text(title, 17, open ? a.accent() : a.ink(), true), 0);
        a.put(text, a.text(summary, 13, a.muted(), false), 2);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.leftMargin = a.dp(16);
        row.addView(text, tp);
        row.addView(a.text(open ? "▾" : "›", 22, a.accent(), false));
        a.clickable(row, () -> { a.openSetting = open ? "" : key; a.render(); });
        return open;
    }

    private static void dailyTarget(MainActivity a, Targets.Result target) {
        LinearLayout panel = a.panel(8);
        if (target.ready) {
            a.put(panel, a.text(target.kcal + " kcal  •  " + target.protein + " g protein a day",
                    18, a.ink(), true), 0);
            a.put(panel, a.text("Resting energy about " + target.bmr + " kcal. With "
                    + Targets.ACTIVITY[Targets.activity(a.prefs)].toLowerCase(java.util.Locale.US)
                    + " activity, maintenance is about " + target.maintenance + " kcal. "
                    + "Goal: " + Targets.GOAL[Targets.goal(a.prefs)] + ".", 13, a.muted(), false), 6);
            if (!target.note.isEmpty())
                a.put(panel, a.text(target.note, 13, a.muted(), false), 6);
        } else {
            a.put(panel, a.text("Aura can work out a daily calorie and protein target from your "
                    + "weight, height, age and gender. Still needed: " + target.missing + ".",
                    14, a.ink(), false), 0);
        }
        a.put(panel, a.text("An estimate from the Mifflin-St Jeor equation, not medical advice. "
                + "It updates when your weight changes.", 12, a.muted(), false), 8);
        a.put(panel, a.pill(target.ready ? "Edit my details" : "Set up daily target",
                a.tint(), a.accent(), () -> Memory.details(a)), 12);
    }

    private static void profile(MainActivity a) {
        LinearLayout you = a.panel(8);
        EditText name = a.labelled(you, "Name", a.prefs.getString("name", "there"), InputType.TYPE_CLASS_TEXT);
        EditText goal = a.labelled(you, "Daily water goal (ml)", "" + a.goal, InputType.TYPE_CLASS_NUMBER);
        Switch oz = new Switch(a);
        oz.setText("Show ounces");
        oz.setTextColor(a.ink());
        oz.setChecked(a.unit.equals("oz"));
        a.put(you, oz, 12);

        LinearLayout rem = a.panel(8);
        EditText every = a.labelled(rem, "Remind me every (minutes)", "" + a.prefs.getInt("interval", 60), InputType.TYPE_CLASS_NUMBER);
        EditText from = time(a, rem, "Quiet from", a.prefs.getString("quietStart", "22:00"));
        EditText to = time(a, rem, "Quiet until", a.prefs.getString("quietEnd", "07:00"));

        // Save sits with the fields it saves
        a.put(a.body, a.pill("Save changes", a.accent(), a.onAccent(), () -> {
            int ng, iv;
            try { ng = Integer.parseInt(goal.getText().toString()); iv = Integer.parseInt(every.getText().toString()); }
            catch (NumberFormatException x) { a.toast("Goal and interval must be numbers"); return; }
            String start = from.getText().toString(), end = to.getText().toString(), time = "([01][0-9]|2[0-3]):[0-5][0-9]";
            if (ng < 250 || ng > 10000 || iv < 15 || iv > 720) { a.toast("Goal 250–10000 ml, interval 15–720 min"); return; }
            if (!start.matches(time) || !end.matches(time)) { a.toast("Use HH:mm, like 22:00"); return; }
            String n = name.getText().toString().trim();
            a.prefs.edit().putString("name", n.isEmpty() ? "there" : n).putInt("goal", ng)
                    .putString("unit", oz.isChecked() ? "oz" : "ml").putInt("interval", iv)
                    .putString("quietStart", start).putString("quietEnd", end).apply();
            ReminderReceiver.schedule(a);
            a.toast("Saved");
            a.changed();
        }), 12);

    }

    private static void calculator(MainActivity a) {
        LinearLayout calc = a.panel(8);
        EditText kg = a.labelled(calc, "Weight (kg)", a.prefs.getString("kg", ""), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText cm = a.labelled(calc, "Height (cm)", a.prefs.getString("cm", ""), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        a.put(calc, a.text("The suggestion is based on weight. Height is saved but does not change it.", 12, a.muted(), false), 6);
        a.put(calc, a.pill("Suggest a goal", a.tint(), a.accent(), () -> {
            double w;
            try { w = Double.parseDouble(kg.getText().toString().replace(',', '.')); }
            catch (NumberFormatException x) { a.toast("Enter your weight"); return; }
            if (!(w >= 30 && w <= 250)) { a.toast("Weight should be 30–250 kg"); return; }
            int ml = Math.max(1500, Math.min(4000, (int) Math.round(w * 35 / 50) * 50));
            Memory.setWeight(a.prefs, w);
            a.prefs.edit().putString("cm", cm.getText().toString().trim()).apply();
            a.round(new AlertDialog.Builder(a).setTitle("Suggested: " + a.amount(ml))
                    .setMessage("A rough estimate based on weight. Exercise is added separately. If you have a kidney or heart condition, are pregnant, or were told to limit fluids, ask a doctor.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Use it", (d, q) -> { a.prefs.edit().putInt("goal", ml).apply(); a.changed(); }));
        }), 12);

    }

    private static void online(MainActivity a) {
        LinearLayout online = a.panel(8);
        a.put(online, a.text("API keys live only here in Settings. Web search can only turn on when a Tavily or USDA key is saved. Without a key, Aura answers from the model only (faster).", 12, a.muted(), false), 0);
        a.put(online, a.pill("Get a free Tavily key — tavily.com", a.tint(), a.accent(), () -> {
            try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://tavily.com"))); }
            catch (Exception e) { a.toast("Open tavily.com in your browser"); }
        }), 8);
        a.put(online, a.pill("Get a free USDA FoodData key", a.tint(), a.accent(), () -> {
            try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://fdc.nal.usda.gov/api-key-signup"))); }
            catch (Exception e) { a.toast("Open fdc.nal.usda.gov in your browser"); }
        }), 8);
        a.put(online, a.pill("Get a free Exa key", a.tint(), a.accent(), () -> {
            try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://exa.ai"))); }
            catch (Exception e) { a.toast("Open exa.ai in your browser"); }
        }), 8);
        EditText exa = a.labelled(online, "Exa key (optional)", a.prefs.getString("exaKey", ""), InputType.TYPE_CLASS_TEXT);
        EditText usda = a.labelled(online, "USDA FoodData key (optional)", a.prefs.getString("usdaKey", ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText tavily = a.labelled(online, "Tavily web search key (optional)", a.prefs.getString("tavilyKey", ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        a.put(online, a.pill("Save keys", a.tint(), a.accent(), () -> {
            a.prefs.edit().putString("usdaKey", usda.getText().toString().trim())
                    .putString("tavilyKey", tavily.getText().toString().trim()).putString("exaKey", exa.getText().toString().trim()).apply();
            a.toast("Saved");
        }), 12);

    }

    static void onlineSheet(MainActivity a) {
        a.hideKeyboard();
        Sheet sheet = new Sheet(a, "Web search API key",
                "Web search needs a Tavily API key. Without it Aura skips search and answers faster from the model only. Get a free key at tavily.com, then paste it here.", true);
        EditText tavily = a.labelled(sheet.content, "Tavily API key", a.prefs.getString("tavilyKey", ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        sheet.link("Get a free key at tavily.com", () -> {
            try { a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://tavily.com"))); }
            catch (Exception e) { a.toast("Open tavily.com in your browser"); }
        });
        sheet.button("Save key", () -> {
            a.prefs.edit().putString("tavilyKey", tavily.getText().toString().trim()).apply();
            a.toast("Saved — web search is on");
            sheet.dismiss();
        });
        sheet.show();
    }

    private static void myFoods(MainActivity a) {
        LinearLayout mine = a.panel(8);
        java.util.List<Foods.Food> foods = MyFoods.load(a.prefs, MyFoods.OWN);
        a.put(mine, a.text(foods.isEmpty() ? "None yet. Add one with + on the Food page." : "Tap a food to remove it.", 12, a.muted(), false), 0);
        for (Foods.Food food : foods) {
            TextView t = a.text("★ " + food.name, 15, a.ink(), false);
            t.setPadding(0, a.dp(10), 0, a.dp(10));
            a.clickable(t, () -> a.round(new AlertDialog.Builder(a).setTitle("Remove " + food.name + "?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove", (d, w) -> { MyFoods.remove(a.prefs, MyFoods.OWN, food.name); a.render(); })));
            a.put(mine, t, 0);
        }

    }

    private static void backup(MainActivity a) {
        LinearLayout backup = a.row(8);
        a.addSide(backup, a.pill("Save backup", a.card(), a.ink(), () -> Backup.start(a, Backup.SAVE)));
        a.addSide(backup, a.pill("Restore", a.card(), a.ink(), () -> Backup.start(a, Backup.OPEN)));

    }

    private static void themes(MainActivity a) {
        LinearLayout line = null;
        for (int i = 0; i < MainActivity.NAMES.length; i++) {
            if (i % 3 == 0) line = a.row(8);
            final int n = i;
            int[] c = MainActivity.COLORS[i];
            TextView t = a.text((i == a.theme ? "✓ " : "") + MainActivity.NAMES[i], 13, c[5], true);
            t.setGravity(Gravity.CENTER);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c[1], c[6]});
            d.setCornerRadius(a.dp(18));
            d.setStroke(a.dp(i == a.theme ? 3 : 1), c[2]);
            t.setBackground(d);
            t.setMinHeight(a.dp(64));
            t.setOnClickListener(v -> { a.prefs.edit().putInt("theme", n).apply(); a.recreate(); });
            a.addSide(line, t);
        }

    }

    private static void reset(MainActivity a) {
        TextView reset = a.text("Reset all data", 14, a.dark ? 0xFFFF8A80 : 0xFFC62828, false);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, a.dp(20), 0, a.dp(8));
        reset.setOnClickListener(v -> a.round(new AlertDialog.Builder(a).setTitle("Reset everything?")
                .setMessage("This deletes your water history, food log, saved foods, AI memory, chats and settings.").setNegativeButton("Cancel", null)
                .setPositiveButton("Reset", (d, w) -> {
                    ReminderReceiver.cancel(a);
                    a.db.clear();
                    long download = a.prefs.getLong("modelDownload", -1);
                    a.prefs.edit().clear().apply();
                    if (download >= 0) a.prefs.edit().putLong("modelDownload", download).apply(); // keep a download in progress
                    Chat.reset(a.prefs);
                    Coach.reset(a.prefs);
                    a.composer.setText("");
                    a.page = "home";
                    a.changed();
                    a.recreate();
                })));
        a.put(a.body, reset, 0);
    }

    /** A time that is chosen with the system clock instead of typed. */
    private static EditText time(MainActivity a, LinearLayout parent, String label, String value) {
        EditText e = a.labelled(parent, label, value, InputType.TYPE_NULL);
        e.setFocusable(false);
        e.setOnClickListener(v -> {
            String[] t = e.getText().toString().split(":");
            int hour = 0, minute = 0;
            try { hour = Integer.parseInt(t[0]); minute = Integer.parseInt(t[1]); }
            catch (RuntimeException ignored) {}
            new android.app.TimePickerDialog(a, (picker, h, m) -> e.setText(String.format(java.util.Locale.US, "%02d:%02d", h, m)),
                    hour, minute, true).show();
        });
        return e;
    }
}
