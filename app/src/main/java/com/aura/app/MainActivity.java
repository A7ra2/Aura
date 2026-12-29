package com.aura.app;

import android.Manifest;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import java.util.Locale;

/** App shell: theme, bottom navigation, the chat bar and shared view helpers. */
public class MainActivity extends AppCompatActivity {
    static final double OZ = 29.5735;
    static final String[] NAMES = {"Ocean", "Sunset", "Forest", "Lavender", "Sakura", "Midnight", "Dark", "Galaxy"};
    // background top, background bottom, accent, water, card, text, soft fill
    static final int[][] COLORS = {
        {0xFFF2FAFF, 0xFFDDF1FB, 0xFF0077B6, 0xFF00A8CC, 0xFFFFFFFF, 0xFF03304A, 0xFFE0F3FB},
        {0xFFFFF8F2, 0xFFFFE8DC, 0xFFC94A28, 0xFFFF9A6C, 0xFFFFFFFF, 0xFF4A1F14, 0xFFFFE9DD},
        {0xFFF6FAF4, 0xFFE3F0DD, 0xFF2D7D46, 0xFF6FBF73, 0xFFFFFFFF, 0xFF15351F, 0xFFE4F2DE},
        {0xFFF9F6FF, 0xFFEBE3FC, 0xFF6C4AB6, 0xFF9B7EDE, 0xFFFFFFFF, 0xFF2A1B4D, 0xFFEEE7FD},
        {0xFFFFF8FA, 0xFFFFE6ED, 0xFFC0356A, 0xFFF48FB1, 0xFFFFFFFF, 0xFF4A1830, 0xFFFFE8EF},
        {0xFF0B1026, 0xFF141C3D, 0xFF8AA6FF, 0xFF3A56C5, 0xFF1C2547, 0xFFF4F6FF, 0xFF2A376B},
        {0xFF000000, 0xFF0A0A0A, 0xFF6EA8FE, 0xFF3B76D6, 0xFF1A1A1C, 0xFFF2F2F2, 0xFF2A2A2E},
        {0xFF0D0221, 0xFF2A0A5E, 0xFFB794FF, 0xFF8B5CF6, 0xFF241452, 0xFFF7F3FF, 0xFF3D2473}};
    static final String[] PAGES = {"home", "food", "coach", "history", "settings"};
    static final String[] LABELS = {"Today", "Food", "Aura", "History", "Settings"};
    static final int[] NAV_ICONS = {R.drawable.ic_drop, R.drawable.ic_food, R.drawable.ic_coach, R.drawable.ic_chart, R.drawable.ic_settings};

    int theme;
    boolean dark;
    DB db;
    SharedPreferences prefs;
    LinearLayout header, body, nav, dock;
    ScrollView scroll;
    EditText composer;
    View sendButton, addButton;
    /** True while the message bar belongs to the Coach. */
    private boolean dockCoach;
    String page = "home", unit = "ml";
    int goal = 2000;
    float shown = 0;
    boolean foodHistory;
    boolean scrollToEnd;
    /** Selected bar in History, 6 is today. */
    int selectedDay = 6;
    /** Day shown on the Food page: 0 is today, -1 yesterday. */
    int foodDay = 0;
    /** Food page view: 0 meals, 1 chat. */
    int foodTab = 0;
    /** Open section in Settings, or empty. */
    String openSetting = "";

    @Override public void onCreate(Bundle state) {
        prefs = getSharedPreferences("hydrate", MODE_PRIVATE);
        theme = prefs.getInt("theme", 7);
        dark = theme >= 5;
        AppCompatDelegate.setDefaultNightMode(dark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(state);
        if (state != null) {
            page = state.getString("page", "home");
            foodHistory = state.getBoolean("foodHistory", false);
            foodDay = state.getInt("foodDay", 0);
            foodTab = state.getInt("foodTab", 0);
            openSetting = state.getString("openSetting", "");
        }
        db = new DB(this);
        watchForCrashes();
        Chat.restore(prefs);
        Coach.restore(prefs);

        LinearLayout root = column();
        // the animated backdrop sits behind everything
        getWindow().setStatusBarColor(COLORS[theme][0]);
        getWindow().setNavigationBarColor(card());
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));

        header = column();
        header.setPadding(dp(20), dp(14), dp(20), dp(8));
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));
        body = column();
        body.setPadding(dp(20), dp(8), dp(20), dp(16));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        dock = buildDock();
        root.addView(dock, new LinearLayout.LayoutParams(-1, -2));
        nav = new LinearLayout(this);
        nav.setBackground(glassTop());
        nav.setElevation(dp(8));
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(76)));
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{COLORS[theme][0], COLORS[theme][1]}));
        frame.addView(new Backdrop(this, theme, accent()), new android.widget.FrameLayout.LayoutParams(-1, -1));
        frame.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));
        // targetSdk 36 is edge-to-edge: keep header/nav clear of system bars
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(), 0,
                    insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(frame);

        Chat.screen = this;
        render();
        if (!prefs.getBoolean("setup", false)) Guide.show(this, true);
        else { ReminderReceiver.schedule(this); showLastCrash(); }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 21);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("page", page);
        state.putBoolean("foodHistory", foodHistory);
        state.putInt("foodDay", foodDay);
        state.putInt("foodTab", foodTab);
        state.putString("openSetting", openSetting);
    }
    @Override protected void onResume() { super.onResume(); Chat.screen = this; render(); }
    @Override protected void onDestroy() { if (Chat.screen == this) Chat.screen = null; super.onDestroy(); }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK) return;
        if (request == Photo.TAKE || request == Photo.PICK) Photo.result(this, request, data);
        else if (request == Backup.SAVE || request == Backup.OPEN) Backup.result(this, request, data);
    }

    /** The message bar on the Food page. Built once so the keyboard stays open. */
    private LinearLayout buildDock() {
        LinearLayout dock = column();
        dock.setPadding(dp(14), dp(6), dp(14), dp(10));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(shape(card(), 30));
        bar.setPadding(dp(6), dp(6), dp(6), dp(6));
        addButton = iconButton(R.drawable.ic_add, "Add food or photo", tint(), accent(), () -> { if (dockCoach) Photo.askCoach(this); else Food.addMenu(this); });
        bar.addView(addButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
        composer = field(Chat.draft, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        composer.setHint("What did you eat?");
        composer.setTextColor(ink());
        composer.setHintTextColor(muted());
        composer.setBackground(null);
        composer.setPadding(dp(12), dp(10), dp(12), dp(10));
        composer.setSingleLine(false);
        composer.setMaxLines(5);
        composer.setMinLines(1);
        composer.setGravity(android.view.Gravity.CENTER_VERTICAL);
        composer.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        composer.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEND) return false;
            sendMessage();
            return true;
        });
        sendButton = iconButton(R.drawable.ic_send, "Send", accent(), onAccent(), this::sendMessage);
        composer.addTextChangedListener(new SimpleWatcher(s -> { if (dockCoach) Coach.draft = s; else Chat.draft = s; dimSend(); }));
        bar.addView(composer, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(iconButton(R.drawable.ic_settings, "Chat settings", card(), muted(), () -> { if (dockCoach) Coach.settings(this); else Food.chatSettings(this); }),
                new LinearLayout.LayoutParams(dp(40), dp(44)));
        bar.addView(sendButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
        put(dock, bar, 0);
        dimSend();
        return dock;
    }

    /** Keeps the details of a crash so they can be copied the next time the app opens. */
    private void watchForCrashes() {
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        if (before instanceof CrashSaver) return;
        Thread.setDefaultUncaughtExceptionHandler(new CrashSaver(getApplicationContext(), before));
    }

    private static final class CrashSaver implements Thread.UncaughtExceptionHandler {
        private final Context app;
        private final Thread.UncaughtExceptionHandler next;
        CrashSaver(Context app, Thread.UncaughtExceptionHandler next) { this.app = app; this.next = next; }
        @Override public void uncaughtException(Thread thread, Throwable error) {
            java.io.StringWriter text = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(text));
            String report = text.toString();
            app.getSharedPreferences("hydrate", Context.MODE_PRIVATE).edit()
                    .putString("crash", report.length() > 3000 ? report.substring(0, 3000) : report).commit();
            if (next != null) next.uncaughtException(thread, error);
        }
    }

    private void showLastCrash() {
        String report = prefs.getString("crash", "");
        boolean photo = prefs.getBoolean("readingPhoto", false) && !Chat.busy;
        if (report.isEmpty() && !photo) return;
        prefs.edit().remove("crash").remove("readingPhoto").apply();
        if (report.isEmpty()) report = "The app closed while the AI model was reading a photo. "
                + "This phone may not have enough free memory for photos.";
        String details = report;
        round(new AlertDialog.Builder(this).setTitle("The app closed unexpectedly").setMessage(details)
                .setNegativeButton("Close", null).setPositiveButton("Copy", (d, w) -> {
                    ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                            .setPrimaryClip(ClipData.newPlainText("Crash details", details));
                    toast("Copied");
                }));
    }

    private void sendMessage() {
        if (composer.getText().toString().trim().isEmpty()) return;
        hideKeyboard();
        if (dockCoach) Coach.send(this); else Chat.send(this);
    }

    private void dimSend() {
        boolean waiting = dockCoach ? Coach.busy : Chat.busy;
        sendButton.setAlpha(waiting || (dockCoach ? Coach.draft : Chat.draft).trim().isEmpty() ? .4f : 1);
    }

    /** Points the message bar at the food chat or the Coach. */
    private void useDock(boolean coach) {
        if (coach == dockCoach) return;
        dockCoach = coach;
        composer.setText(coach ? Coach.draft : Chat.draft);
        composer.setHint(coach ? "Ask Aura" : "What did you eat?");
        addButton.setVisibility(View.VISIBLE);
    }

    void render() {
        if (body == null) return;
        goal = prefs.getInt("goal", 2000);
        unit = prefs.getString("unit", "ml");
        header.removeAllViews();
        header.setVisibility(View.GONE);
        body.removeAllViews();
        nav.removeAllViews();
        for (int i = 0; i < PAGES.length; i++) navItem(i);
        boolean coach = page.equals("coach"), talking = coach || page.equals("food");
        if (talking) useDock(coach);
        dock.setVisibility(talking ? View.VISIBLE : View.GONE);
        dimSend();
        if (page.equals("food") || page.equals("chat")) { page = "food"; Food.show(this); }
        else if (page.equals("saved")) Food.savedPage(this);
        else if (page.equals("log")) Food.logPage(this);
        else if (page.equals("coach")) Coach.show(this);
        else if (page.equals("weekly")) History.weeklyPage(this);
        else if (page.equals("history")) History.show(this);
        else if (page.equals("settings")) SettingsScreen.show(this);
        else Home.show(this);
        if (scrollToEnd && talking) {
            scrollToEnd = false;
            scroll.post(() -> scroll.smoothScrollTo(0, body.getHeight()));
        }
    }

    private void navItem(int i) {
        boolean on = page.equals(PAGES[i]) || ((page.equals("saved") || page.equals("log")) && PAGES[i].equals("food"));
        LinearLayout item = column();
        item.setGravity(Gravity.CENTER);
        FrameLayout chip = new FrameLayout(this);
        if (on) chip.setBackground(shape(theme == 7 ? 0xFF3B1D7A : tint(), 17));
        chip.addView(icon(NAV_ICONS[i], on ? accent() : muted()), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        item.addView(chip, new LinearLayout.LayoutParams(dp(64), dp(34)));
        TextView label = text(LABELS[i], 12, on ? accent() : muted(), on);
        label.setGravity(Gravity.CENTER);
        item.addView(label);
        View under = new View(this);
        under.setBackground(shape(on ? accent() : Color.TRANSPARENT, 2));
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(dp(56), dp(3));
        up.topMargin = dp(3);
        item.addView(under, up);
        item.setContentDescription(LABELS[i]);
        item.setOnClickListener(v -> { foodDay = 0; go(PAGES[i]); });
        nav.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
    }

    void go(String target) {
        if (!target.equals(page)) hideKeyboard();
        page = target;
        shown = 0;
        render();
        scroll.scrollTo(0, 0);
        body.setAlpha(0);
        body.animate().alpha(1).setDuration(200);
    }

    void hideKeyboard() {
        ((android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(composer.getWindowToken(), 0);
        composer.clearFocus();
    }

    // ---- colors ----
    int accent() { return COLORS[theme][2]; }
    int water() { return COLORS[theme][3]; }
    int card() { return COLORS[theme][4]; }
    int ink() { return COLORS[theme][5]; }
    int tint() { return COLORS[theme][6]; }
    int muted() { return theme == 7 ? 0xFFB9A8E6 : dark ? 0xFF98A6C6 : 0xFF5C6B7E; }
    int onAccent() { return dark ? 0xFF0B1026 : Color.WHITE; }

    // ---- views ----
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    ImageView icon(int res, int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setColorFilter(color);
        return v;
    }
    private void ripple(View v, int radius) {
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x22888888), null, shape(Color.WHITE, radius)));
    }
    View iconButton(int res, String description, int bg, int fg, Runnable action) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(shape(bg, 25));
        f.addView(icon(res, fg), new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        f.setContentDescription(description);
        ripple(f, 25);
        f.setOnClickListener(v -> action.run());
        return f;
    }
    TextView pill(String s, int bg, int fg, Runnable action) {
        TextView t = text(s, 15, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setBackground(shape(bg, 26));
        t.setMinHeight(dp(52));
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        ripple(t, 26);
        t.setOnClickListener(v -> action.run());
        return t;
    }
    void put(LinearLayout parent, View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        parent.addView(v, p);
    }
    void addSide(LinearLayout row, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(dp(4), 0, dp(4), 0);
        row.addView(v, p);
    }
    /** A row whose outer edges line up with the cards. */
    LinearLayout row(int top) {
        LinearLayout l = new LinearLayout(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(dp(-4), dp(top), dp(-4), 0);
        body.addView(l, p);
        return l;
    }
    GradientDrawable glass(int radius) {
        GradientDrawable d = theme == 7
            ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                  new int[]{0xE62E1A66, 0xCC1E0F45})
            : new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                  new int[]{card(), card()});
        d.setCornerRadius(dp(radius));
        if (theme == 7) d.setStroke(dp(1), 0x59B794FF);
        return d;
    }
    GradientDrawable glassTop() {
        GradientDrawable d = glass(0);
        float r = dp(24);
        d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return d;
    }
    GradientDrawable gradient(int c1, int c2, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{c1, c2});
        d.setCornerRadius(dp(radius));
        return d;
    }
    LinearLayout box() {
        LinearLayout l = column();
        l.setBackground(glass(28));
        l.setPadding(dp(20), dp(16), dp(20), dp(16));
        return l;
    }
    /** Pill with an icon left of the label, like the reference. */
    LinearLayout iconPill(int iconRes, String label, int bg, int fg, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setBackground(shape(bg, 26));
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.addView(icon(iconRes, fg), new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = text(label, 15, fg, true);
        t.setPadding(dp(10), 0, 0, 0);
        row.addView(t);
        clickable(row, action);
        return row;
    }
    LinearLayout panel(int top) {
        LinearLayout l = box();
        put(body, l, top);
        return l;
    }
    void clickable(View v, Runnable action) {
        ripple(v, 22);
        v.setOnClickListener(x -> action.run());
    }
    /** Page title that stays in place while the page scrolls. */
    void title(String title, String subtitle) { headerRow(subtitle, title, false); }
    void greeting(String small, String big) { headerRow(small, big, true); }
    private void headerRow(String small, String big, boolean smallFirst) {
        header.setVisibility(View.VISIBLE);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = column();
        if (smallFirst && small != null) put(texts, text(small, 16, accent(), false), 0);
        put(texts, text(big, 32, ink(), true), 0);
        if (!smallFirst && small != null) put(texts, text(small, 14, muted(), false), 2);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(planetPill(), new LinearLayout.LayoutParams(dp(84), dp(42)));
        put(header, row, 0);
    }
    private View planetPill() {
        LinearLayout pill = new LinearLayout(this);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(theme == 7 ? 0x332A165E : tint());
        bg.setCornerRadius(dp(21));
        if (theme == 7) bg.setStroke(dp(1), 0x66B794FF);
        pill.setBackground(bg);
        pill.setPadding(dp(14), dp(6), dp(10), dp(6));
        ImageView planet = new ImageView(this);
        planet.setImageResource(R.drawable.ic_planet);
        pill.addView(planet, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView chev = text("⌄", 16, accent(), true);
        chev.setPadding(dp(8), 0, 0, dp(5));
        pill.addView(chev);
        pill.setContentDescription("Theme: " + NAMES[theme]);
        clickable(pill, () -> { openSetting = "theme"; go("settings"); });
        return pill;
    }
    void heading(String s) { put(body, text(s, 17, ink(), true), 22); }
    void stat(LinearLayout row, String value, String label) {
        LinearLayout box = box();
        put(box, text(value, 26, ink(), true), 0);
        put(box, text(label, 13, muted(), false), 0);
        addSide(row, box);
    }
    EditText field(String value, int type) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(type);
        e.setText(value);
        return e;
    }
    EditText labelled(LinearLayout p, String label, String value, int type) {
        put(p, text(label, 12, muted(), false), 10);
        EditText e = field(value, type);
        e.setTextColor(ink());
        e.setBackground(shape(tint(), 14));
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        put(p, e, 4);
        return e;
    }
    /** Two or more choices in one rounded bar. */
    void segmented(LinearLayout parent, String[] labels, int selected, java.util.function.IntConsumer choose) {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackground(shape(card(), 24));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < labels.length; i++) {
            final int n = i;
            TextView t = text(labels[i], 14, i == selected ? onAccent() : muted(), true);
            t.setGravity(Gravity.CENTER);
            if (i == selected) t.setBackground(shape(accent(), 20));
            clickable(t, () -> choose.accept(n));
            bar.addView(t, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        put(parent, bar, 10);
    }
    /** Shows a dialog with rounded corners in the theme colors. */
    AlertDialog round(AlertDialog.Builder builder) {
        AlertDialog d = builder.show();
        d.getWindow().setBackgroundDrawable(new InsetDrawable(shape(card(), 28), dp(20)));
        for (int i : new int[]{DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL})
            if (d.getButton(i) != null) d.getButton(i).setTextColor(accent());
        return d;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---- water ----
    String amount(int ml) { return amount(ml, unit); }
    static String amount(int ml, String unit) {
        return unit.equals("oz") ? String.format(Locale.US, "%.1f oz", ml / OZ) : ml + " ml";
    }
    int goalFor(int offset) { return DB.goalFor(prefs, offset); }
    void add(int ml, String type, int offset) {
        int before = db.total(DB.day(offset));
        db.add(ml, type, offset);
        body.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        changed();
        if (offset == 0 && before < goalFor(0) && before + ml >= goalFor(0)) toast("Daily goal reached!");
    }
    void changed() {
        render();
        HydrateWidget.refresh(this);
    }
}
