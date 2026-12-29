package com.aura.app;

import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;

/** Guided tutorial: short pages, practice taps, finish checklist. */
final class Guide {
    private static final int PAGES = 7;

    static void show(MainActivity a, boolean firstTime) {
        Dialog dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(!firstTime);

        FrameLayout frame = new FrameLayout(a);
        frame.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{MainActivity.COLORS[a.theme][0], MainActivity.COLORS[a.theme][1]}));
        frame.addView(new Backdrop(a, a.theme, a.accent()), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout root = a.column();
        root.setPadding(a.dp(24), a.dp(16), a.dp(24), a.dp(20));
        frame.addView(root, new FrameLayout.LayoutParams(-1, -1));

        TextView skip = a.text(firstTime ? "Skip setup" : "Close", 14, a.muted(), true);
        skip.setGravity(Gravity.END);
        skip.setPadding(a.dp(12), a.dp(8), 0, a.dp(8));
        a.put(root, skip, 0);

        ScrollView scroll = new ScrollView(a);
        FrameLayout pages = new FrameLayout(a);
        scroll.addView(pages);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout[] page = new LinearLayout[PAGES];
        for (int i = 0; i < PAGES; i++) {
            page[i] = a.column();
            pages.addView(page[i], new FrameLayout.LayoutParams(-1, -2));
        }
        int[] at = {0};
        Runnable[] update = new Runnable[1];

        // 1 Welcome
        head(a, page[0], R.drawable.ic_drop, "Welcome to Aura", "Water, food, and a coach — on your phone.");
        EditText name = a.labelled(page[0], "Your name", firstTime ? "" : a.prefs.getString("name", ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText goal = a.labelled(page[0], "Daily water goal (ml)", "" + a.prefs.getInt("goal", 2000),
                InputType.TYPE_CLASS_NUMBER);
        note(a, page[0], "Change these later in Settings. Not sure? Settings has a water calculator.");

        // 2 Target
        head(a, page[1], R.drawable.ic_coach, "Your daily target", "Aura uses it for calories and protein.");
        TextView targetState = a.text("", 15, a.ink(), true);
        LinearLayout tBox = a.box();
        a.put(tBox, targetState, 0);
        a.put(tBox, a.text("Weight, height, age, activity and goal. Skip is fine — set it any time.", 13, a.muted(), false), 6);
        a.put(page[1], tBox, 16);
        Runnable refreshTarget = () -> {
            Targets.Result t = Targets.of(a.prefs);
            targetState.setText(t.ready ? "✓  " + t.kcal + " kcal  •  " + Math.round(t.protein) + " g protein"
                    : "○  Not set yet");
        };
        refreshTarget.run();
        a.put(page[1], a.pill("Set up daily target", a.accent(), a.onAccent(),
                () -> { Memory.details(a); page[1].postDelayed(refreshTarget, 600); }), 14);

        // 3 Water practice
        head(a, page[2], R.drawable.ic_drop, "Log your water", "Try it here — practice only, nothing is saved.");
        TextView ring = a.text("0%", 40, a.accent(), true);
        ring.setGravity(Gravity.CENTER);
        LinearLayout wBox = a.box();
        a.put(wBox, ring, 0);
        TextView wState = a.text("Tap Add drink, like on Today.", 13, a.muted(), false);
        wState.setGravity(Gravity.CENTER);
        a.put(wBox, wState, 4);
        a.put(page[2], wBox, 16);
        int[] pct = {0};
        LinearLayout wRow = new LinearLayout(a);
        a.addSide(wRow, a.pill("+  Add drink", a.accent(), a.onAccent(), () -> {
            pct[0] = Math.min(100, pct[0] + 25);
            ring.setText(pct[0] + "%");
            wState.setText(pct[0] >= 100 ? "✓ Goal complete. Nice!" : "✓ Logged. Undo removes the last drink.");
        }));
        a.addSide(wRow, a.pill("Undo", a.card(), a.ink(), () -> {
            pct[0] = Math.max(0, pct[0] - 25);
            ring.setText(pct[0] + "%");
            wState.setText("Undone. Easy to fix mistakes.");
        }));
        a.put(page[2], wRow, 12);
        note(a, page[2], "Exercise raises today's goal. Have a scale? Weigh in grams works too.");

        // 4 Food practice
        head(a, page[3], R.drawable.ic_food, "Log your food", "Type it like a message. Try the practice card.");
        LinearLayout composer = a.box();
        a.put(composer, a.text("[amount]  [food]", 15, a.muted(), false), 0);
        a.put(page[3], composer, 16);
        LinearLayout card = a.box();
        a.put(card, a.text("[food]", 17, a.ink(), true), 0);
        TextView nums = a.text("[kcal] kcal  •  [protein] g protein", 14, a.muted(), false);
        a.put(card, nums, 4);
        int[] servings = {1};
        LinearLayout adj = new LinearLayout(a);
        a.addSide(adj, a.pill("−", a.tint(), a.accent(), () -> {
            servings[0] = Math.max(1, servings[0] - 1);
            nums.setText(servings[0] + " ×  [kcal] kcal  •  [protein] g protein");
        }));
        a.addSide(adj, a.pill("+", a.tint(), a.accent(), () -> {
            servings[0]++;
            nums.setText(servings[0] + " ×  [kcal] kcal  •  [protein] g protein");
        }));
        a.put(card, adj, 10);
        TextView added = a.text("", 14, a.accent(), true);
        added.setGravity(Gravity.CENTER);
        a.put(card, a.pill("Add to today", a.accent(), a.onAccent(),
                () -> added.setText("✓ Added — find it in ☰ Meal log")), 10);
        a.put(card, added, 8);
        card.setVisibility(View.GONE);
        a.put(page[3], a.pill("Send", a.accent(), a.onAccent(), () -> card.setVisibility(View.VISIBLE)), 12);
        a.put(page[3], card, 12);
        note(a, page[3], "Check the numbers — photos and AI are estimates. Meal photos need the Pro model. The + button adds a food, photo, or saved meal.");

        // 5 Coach + commands
        head(a, page[4], R.drawable.ic_spark, "Ask Aura", "Simple questions answer fast. Hard ones think.");
        LinearLayout bubble = a.box();
        TextView ask = a.text("Ask about food, water, or your goal…", 15, a.muted(), false);
        a.put(bubble, ask, 0);
        a.put(page[4], bubble, 16);
        LinearLayout chips = new LinearLayout(a);
        for (String cmd : new String[]{"/help", "/plan", "/grocery", "/my usual"})
            a.addSide(chips, a.pill(cmd, a.tint(), a.accent(), () -> ask.setText(cmd)));
        a.put(page[4], chips, 12);
        note(a, page[4], "Tap a command to see it. /help lists everything, in Food and Aura chat.");
        note(a, page[4], "Aura remembers details you share — see or delete them in Memory. General advice, not medical advice.");
        note(a, page[4], "History shows your week, streaks, and the AI weekly report.");

        // 6 Model + online
        head(a, page[5], R.drawable.ic_settings, "AI model", "Tracking works now. AI answers need a model.");
        int rec = Models.recommended(a);
        int state = Models.state(a, Models.selected(a));
        LinearLayout mBox = a.box();
        a.put(mBox, a.text(Models.NAMES[rec] + "  ★", 16, a.ink(), true), 0);
        a.put(mBox, a.text(Models.NOTES[rec] + " • recommended for this phone", 13, a.muted(), false), 4);
        a.put(mBox, a.text(state == -1 ? "✓ Model ready" : state >= 0 ? "Downloading " + state + "%"
                : "Not downloaded yet — Wi-Fi is best.", 13, a.accent(), true), 8);
        a.put(page[5], mBox, 16);
        a.put(page[5], a.pill("Choose / download model", a.accent(), a.onAccent(), () -> Models.sheet(a)), 12);
        note(a, page[5], "Optional: web search keys (Exa, Tavily, USDA) live in Settings → Online search. Aura works without them.");

        // 7 Ready checklist
        head(a, page[6], R.drawable.ic_coach, "You are ready", "Your getting-started checklist:");
        LinearLayout list = a.box();
        check(a, list, Targets.of(a.prefs).ready, "Daily target set");
        check(a, list, a.db.total(DB.day(0)) > 0, "First drink logged");
        check(a, list, !FoodLog.load(a.prefs, 0).isEmpty(), "First food logged");
        check(a, list, Models.state(a, Models.selected(a)) == -1, "AI model ready");
        a.put(page[6], list, 16);
        note(a, page[6], "This checklist stays on Today until done. Reopen this guide in Settings → How to use.");

        // dots + buttons
        LinearLayout dots = new LinearLayout(a);
        dots.setGravity(Gravity.CENTER);
        TextView[] dot = new TextView[PAGES];
        for (int i = 0; i < PAGES; i++) {
            final int n = i;
            dot[i] = a.text("●", 11, a.muted(), true);
            dot[i].setPadding(a.dp(5), a.dp(6), a.dp(5), a.dp(6));
            dot[i].setContentDescription("Page " + (i + 1));
            a.clickable(dot[i], () -> { at[0] = n; update[0].run(); });
            dots.addView(dot[i]);
        }
        a.put(root, dots, 8);

        Runnable finish = () -> {
            if (firstTime) {
                int ml = 2000;
                try { ml = Integer.parseInt(goal.getText().toString()); } catch (NumberFormatException ignored) {}
                if (ml < 250 || ml > 10000) ml = 2000;
                String n = name.getText().toString().trim();
                a.prefs.edit().putString("name", n.isEmpty() ? "there" : n).putInt("goal", ml)
                        .putBoolean("setup", true).apply();
                ReminderReceiver.schedule(a);
            }
            dialog.dismiss();
            a.changed();
        };
        LinearLayout buttons = new LinearLayout(a);
        TextView back = a.pill("Back", a.card(), a.ink(), () -> { at[0]--; update[0].run(); });
        TextView next = a.pill("Next", a.accent(), a.onAccent(), () -> {
            if (at[0] == PAGES - 1) finish.run(); else { at[0]++; update[0].run(); }
        });
        a.addSide(buttons, back);
        a.addSide(buttons, next);
        a.put(root, buttons, 8);
        if (firstTime) {
            LinearLayout first = new LinearLayout(a);
            a.addSide(first, a.pill("Log my first drink", a.tint(), a.accent(),
                    () -> { finish.run(); a.go("home"); Water.add(a, 0); }));
            a.addSide(first, a.pill("Log food", a.tint(), a.accent(),
                    () -> { finish.run(); a.foodDay = 0; a.go("food"); }));
            first.setVisibility(View.GONE);
            a.put(root, first, 8);
            page[6].addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                    first.setVisibility(at[0] == PAGES - 1 ? View.VISIBLE : View.GONE));
        }
        update[0] = () -> {
            for (int i = 0; i < PAGES; i++) {
                page[i].setVisibility(i == at[0] ? View.VISIBLE : View.GONE);
                dot[i].setTextColor(i == at[0] ? a.accent() : a.muted());
            }
            back.setVisibility(at[0] == 0 ? View.INVISIBLE : View.VISIBLE);
            next.setText(at[0] == PAGES - 1 ? (firstTime ? "Start using Aura" : "Done") : "Next");
            scroll.scrollTo(0, 0);
            refreshTarget.run();
        };
        update[0].run();
        a.clickable(skip, finish::run);

        dialog.setContentView(frame);
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(MainActivity.COLORS[a.theme][0]));
        w.setLayout(-1, -1);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private static void check(MainActivity a, LinearLayout box, boolean done, String label) {
        a.put(box, a.text((done ? "✓  " : "○  ") + label, 15, done ? a.accent() : a.ink(), done), 6);
    }

    private static void note(MainActivity a, LinearLayout page, String words) {
        a.put(page, a.text(words, 13, a.muted(), false), 14);
    }

    private static void head(MainActivity a, LinearLayout page, int icon, String title, String subtitle) {
        FrameLayout tile = new FrameLayout(a);
        tile.setBackground(a.shape(a.tint(), 24));
        tile.addView(a.icon(icon, a.accent()), new FrameLayout.LayoutParams(a.dp(34), a.dp(34), Gravity.CENTER));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(a.dp(72), a.dp(72));
        p.topMargin = a.dp(12);
        page.addView(tile, p);
        a.put(page, a.text(title, 28, a.ink(), true), 18);
        a.put(page, a.text(subtitle, 15, a.muted(), false), 6);
    }
}
