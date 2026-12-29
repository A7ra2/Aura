package com.aura.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Water log. Same file and table as version 1, so existing history is kept. */
final class DB extends SQLiteOpenHelper {
    DB(Context c) { super(c, "hydrate.db", null, 1); }
    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE IF NOT EXISTS drinks(id INTEGER PRIMARY KEY AUTOINCREMENT, day TEXT, ml INTEGER, type TEXT, time INTEGER)");
    }
    @Override public void onUpgrade(SQLiteDatabase d, int from, int to) {}

    static String day(int offset) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, offset);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }
    /** Daily goal in ml, including 12 ml per minute of exercise logged that day. */
    static int goalFor(SharedPreferences prefs, int offset) {
        return prefs.getInt("goal", 2000) + prefs.getInt("ex" + day(offset), 0) * 12;
    }

    static final String[] DRINKS = {"Water", "Coffee", "Tea", "Milk", "Juice"};

    void add(int ml) { add(ml, "Water", 0); }
    void add(int ml, String type, int offset) {
        long time = System.currentTimeMillis() + offset * 86400000L;
        getWritableDatabase().execSQL("INSERT INTO drinks(day,ml,type,time) VALUES(?,?,?,?)",
                new Object[]{day(offset), ml, type, time});
    }
    int total(String d) { return (int) one("SELECT COALESCE(SUM(ml),0) FROM drinks WHERE day=?", new String[]{d}, 0); }
    long latest(String d) { return one("SELECT id FROM drinks WHERE day=? ORDER BY time DESC LIMIT 1", new String[]{d}, -1); }
    boolean any() { return one("SELECT COUNT(*) FROM drinks", new String[0], 0) > 0; }
    private long one(String sql, String[] args, long fallback) {
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        long n = c.moveToFirst() ? c.getLong(0) : fallback;
        c.close();
        return n;
    }
    Cursor entries(String d) {
        return getReadableDatabase().rawQuery("SELECT id,ml,type,time FROM drinks WHERE day=? ORDER BY time DESC", new String[]{d});
    }
    void delete(long id) { getWritableDatabase().delete("drinks", "id=?", new String[]{"" + id}); }
    Cursor all() { return getReadableDatabase().rawQuery("SELECT day,ml,type,time FROM drinks", new String[0]); }
    void insert(String day, int ml, String type, long time) {
        getWritableDatabase().execSQL("INSERT INTO drinks(day,ml,type,time) VALUES(?,?,?,?)", new Object[]{day, ml, type, time});
    }
    void clear() { getWritableDatabase().delete("drinks", null, null); }
}
