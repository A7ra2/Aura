package com.aura.app;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Saves all data to a file the user chooses, and reads it back. API keys are left out. */
final class Backup {
    static final int SAVE = 41, OPEN = 42;
    private static final List<String> SKIP = Arrays.asList("usdaKey", "tavilyKey", "modelDownload", "chat", "coach");

    static void start(MainActivity a, int request) {
        Intent i = new Intent(request == SAVE ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(request == SAVE ? "application/json" : "*/*");
        if (request == SAVE) i.putExtra(Intent.EXTRA_TITLE, "aura-backup-" + DB.day(0) + ".json");
        try { a.startActivityForResult(i, request); }
        catch (ActivityNotFoundException e) { a.toast("No file app found"); }
    }

    static void result(MainActivity a, int request, Intent data) {
        if (data == null || data.getData() == null) return;
        if (request == SAVE) save(a, data.getData()); else open(a, data.getData());
    }

    private static void save(MainActivity a, Uri uri) {
        try {
            JSONObject settings = new JSONObject();
            for (Map.Entry<String, ?> e : a.prefs.getAll().entrySet())
                if (!SKIP.contains(e.getKey())) settings.put(e.getKey(), e.getValue());
            JSONArray drinks = new JSONArray();
            try (Cursor c = a.db.all()) {
                while (c.moveToNext())
                    drinks.put(new JSONArray().put(c.getString(0)).put(c.getInt(1)).put(c.getString(2)).put(c.getLong(3)));
            }
            String json = new JSONObject().put("app", "hydrate").put("settings", settings).put("drinks", drinks).toString();
            try (OutputStream out = a.getContentResolver().openOutputStream(uri, "wt")) {
                out.write(json.getBytes(StandardCharsets.UTF_8));
            }
            a.toast("Backup saved");
        } catch (IOException | JSONException e) {
            a.toast("Could not save the backup");
        }
    }

    private static void open(MainActivity a, Uri uri) {
        try (InputStream in = a.getContentResolver().openInputStream(uri)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                if (out.size() > 10000000) throw new IOException("Too large");
                out.write(buffer, 0, n);
            }
            JSONObject all = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            if (!"hydrate".equals(all.optString("app"))) throw new JSONException("Not a backup");
            JSONObject settings = all.getJSONObject("settings");
            JSONArray drinks = all.getJSONArray("drinks");
            for (int i = 0; i < drinks.length(); i++) {
                JSONArray d = drinks.getJSONArray(i);
                d.getString(0); d.getInt(1); d.getString(2); d.getLong(3); // check before deleting anything
            }
            a.round(new AlertDialog.Builder(a).setTitle("Restore this backup?")
                    .setMessage("It replaces the data now in the app.").setNegativeButton("Cancel", null)
                    .setPositiveButton("Restore", (x, w) -> apply(a, settings, drinks)));
        } catch (IOException | JSONException e) {
            a.toast("That file is not an Aura backup");
        }
    }

    private static void apply(MainActivity a, JSONObject settings, JSONArray drinks) {
        try {
            SharedPreferences.Editor edit = a.prefs.edit();
            for (String key : a.prefs.getAll().keySet()) if (!SKIP.contains(key)) edit.remove(key);
            for (Iterator<String> keys = settings.keys(); keys.hasNext(); ) {
                String key = keys.next();
                Object v = settings.get(key);
                if (SKIP.contains(key)) continue;
                if (v instanceof Boolean) edit.putBoolean(key, (Boolean) v);
                else if (v instanceof Integer) edit.putInt(key, (Integer) v);
                else if (v instanceof Long) edit.putLong(key, (Long) v);
                else if (v instanceof String) edit.putString(key, (String) v);
            }
            edit.apply();
            a.db.clear();
            for (int i = 0; i < drinks.length(); i++) {
                JSONArray d = drinks.getJSONArray(i);
                a.db.insert(d.getString(0), d.getInt(1), d.getString(2), d.getLong(3));
            }
            ReminderReceiver.schedule(a);
            a.toast("Restored");
            a.changed();
            a.recreate();
        } catch (JSONException e) {
            a.toast("Could not restore");
        }
    }
}
