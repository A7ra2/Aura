package com.aura.app;

import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** The drink and exercise panels. */
final class Water {
    /** Rough weight of 1 ml in grams. */
    static double density(String drink) {
        return drink.equals("Milk") ? 1.03 : drink.equals("Juice") ? 1.05 : 1.0;
    }

    /** Millilitres in a typed amount. unit is "ml", "oz" or "g"; container is the empty glass in grams. */
    static int toMl(double amount, double container, String unit, String drink) {
        if (unit.equals("g")) return (int) Math.round((amount - container) / density(drink));
        return (int) Math.round(unit.equals("oz") ? amount * MainActivity.OZ : amount);
    }

    /** One free amount for any drink, typed in ml (or oz) or weighed in grams. */
    static void add(MainActivity a, int offset) {
        final String[] drink = {a.prefs.getString("drink", "Water")};
        final String[] unit = {a.prefs.getBoolean("weigh", false) ? "g" : a.unit};
        Sheet sheet = new Sheet(a, "Add a drink", Food.dayLabel(offset), false);

        int chosen = 0;
        for (int i = 0; i < DB.DRINKS.length; i++) if (DB.DRINKS[i].equals(drink[0])) chosen = i;

        EditText amount = bigNumber(a, "");
        amount.setHint("0");
        TextView unitName = a.text("", 13, a.muted(), false);
        unitName.setGravity(Gravity.CENTER);
        TextView preview = a.text("", 15, a.accent(), true);
        preview.setGravity(Gravity.CENTER);

        LinearLayout weighing = a.column();
        EditText container = a.labelled(weighing, "Empty glass or bottle in grams (optional)",
                a.prefs.getString("containerG", ""), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        a.put(weighing, a.text("Put the full glass on a kitchen scale, type the weight above, and the empty weight here. "
                + "1 g of water is 1 ml.", 12, a.muted(), false), 6);

        Runnable update = () -> {
            boolean grams = unit[0].equals("g");
            unitName.setText(grams ? "grams" : unit[0]);
            weighing.setVisibility(grams ? View.VISIBLE : View.GONE);
            double n = number(amount), empty = grams ? Math.max(0, number(container)) : 0;
            int ml = n < 0 ? 0 : toMl(n, empty, unit[0], drink[0]);
            preview.setText(ml <= 0 ? " " : grams ? String.format(Locale.US, "= %s of %s", a.amount(ml), drink[0].toLowerCase(Locale.US))
                    : unit[0].equals("oz") ? "= " + ml + " ml" : " ");
        };

        sheet.choices(DB.DRINKS, chosen, i -> { drink[0] = DB.DRINKS[i]; update.run(); });
        sheet.choices(new String[]{a.unit.equals("oz") ? "Ounces" : "Millilitres", "Weigh in grams"},
                unit[0].equals("g") ? 1 : 0, i -> { unit[0] = i == 1 ? "g" : a.unit; update.run(); });
        a.put(sheet.content, amount, 8);
        a.put(sheet.content, unitName, 0);
        a.put(sheet.content, preview, 6);
        a.put(sheet.content, weighing, 0);
        amount.addTextChangedListener(new SimpleWatcher(s -> update.run()));
        container.addTextChangedListener(new SimpleWatcher(s -> update.run()));
        update.run();

        sheet.button("Add drink", () -> {
            double n = number(amount);
            boolean grams = unit[0].equals("g");
            double empty = grams ? Math.max(0, number(container)) : 0;
            int ml = n < 0 ? 0 : toMl(n, empty, unit[0], drink[0]);
            if (ml <= 0 || ml > 5000) { a.toast(n < 0 ? "Enter an amount" : "The drink should be 1 to 5000 ml"); return; }
            a.prefs.edit().putString("drink", drink[0]).putBoolean("weigh", grams)
                    .putString("containerG", container.getText().toString().trim()).apply();
            sheet.dismiss();
            a.add(ml, drink[0], offset);
        });
        sheet.show();
        amount.requestFocus();
    }

    static void exercise(MainActivity a) {
        Sheet sheet = new Sheet(a, "Exercise today", "Each minute adds 12 ml to today's goal", false);
        int now = a.prefs.getInt("ex" + DB.day(0), 0);
        int[] minutes = {15, 30, 45, 60, 90, 120};
        LinearLayout line = null;
        for (int i = 0; i < minutes.length; i++) {
            if (i % 3 == 0) {
                line = new LinearLayout(a);
                a.put(sheet.content, line, 8);
            }
            int m = minutes[i];
            boolean on = m == now;
            LinearLayout tile = a.column();
            tile.setBackground(a.shape(on ? a.accent() : a.tint(), 18));
            tile.setPadding(0, a.dp(12), 0, a.dp(12));
            TextView value = a.text(m + " min", 17, on ? a.onAccent() : a.ink(), true);
            value.setGravity(Gravity.CENTER);
            a.put(tile, value, 0);
            TextView extra = a.text("+" + a.amount(m * 12), 11, on ? a.onAccent() : a.muted(), false);
            extra.setGravity(Gravity.CENTER);
            a.put(tile, extra, 2);
            a.clickable(tile, () -> set(a, sheet, m));
            a.addSide(line, tile);
        }
        EditText other = a.labelled(sheet.content, "Other length in minutes", "", InputType.TYPE_CLASS_NUMBER);
        sheet.button("Save", () -> {
            double m = number(other);
            if (m < 1 || m > 600) { a.toast("Enter 1 to 600 minutes"); return; }
            set(a, sheet, (int) Math.round(m));
        });
        if (now > 0) sheet.link("No exercise today", () -> set(a, sheet, 0));
        sheet.show();
    }

    private static void set(MainActivity a, Sheet sheet, int minutes) {
        sheet.dismiss();
        a.prefs.edit().putInt("ex" + DB.day(0), minutes).apply();
        a.changed();
    }

    static EditText bigNumber(MainActivity a, String value) {
        EditText e = a.field(value, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTextSize(44);
        e.setTextColor(a.ink());
        e.setHintTextColor(a.muted());
        e.setGravity(Gravity.CENTER);
        e.setBackground(null);
        return e;
    }

    private static double number(EditText e) {
        try {
            double n = Double.parseDouble(e.getText().toString().replace(',', '.'));
            return n >= 0 ? n : -1;
        } catch (NumberFormatException x) { return -1; }
    }
}
