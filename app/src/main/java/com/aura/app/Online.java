package com.aura.app;

import android.content.SharedPreferences;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Food databases (USDA, Open Food Facts) and web search (Tavily). Call from a background thread. */
final class Online {
    static final class Match {
        final String source, name; final double kcal, protein;
        Match(String source, String name, double kcal, double protein) {
            this.source = source; this.name = name; this.kcal = kcal; this.protein = protein;
        }
    }
    static final class Page {
        final String title, url, text;
        Page(String title, String url, String text) { this.title = title; this.url = url; this.text = text; }
    }

    /** Up to five possible matches per 100 g. Empty if nothing was found or there is no connection. */
    static List<Match> foods(SharedPreferences prefs, String query) {
        List<Match> list = new ArrayList<>();
        try {
            String key = prefs.getString("usdaKey", "").trim();
            String url = "https://api.nal.usda.gov/fdc/v1/foods/search?api_key=" + enc(key.isEmpty() ? "DEMO_KEY" : key)
                    + "&pageSize=5&dataType=" + enc("Survey (FNDDS),SR Legacy,Foundation") + "&query=" + enc(query);
            JSONArray found = new JSONObject(read(open(url))).optJSONArray("foods");
            for (int i = 0; found != null && i < found.length(); i++) {
                JSONObject food = found.getJSONObject(i);
                JSONArray nutrients = food.optJSONArray("foodNutrients");
                double kcal = -1, protein = -1;
                for (int n = 0; nutrients != null && n < nutrients.length(); n++) {
                    JSONObject x = nutrients.getJSONObject(n);
                    int id = x.optInt("nutrientId");
                    if (id == 1003) protein = x.optDouble("value", -1);
                    if (id == 1008 || (kcal < 0 && (id == 2047 || id == 2048))) kcal = x.optDouble("value", -1);
                }
                add(list, "USDA", food.optString("description"), kcal, protein);
            }
        } catch (IOException | JSONException e) {
            android.util.Log.w("HydrateOnline", "USDA search failed", e);
        }
        if (list.size() >= 3) return list;
        try {
            String url = "https://world.openfoodfacts.org/cgi/search.pl?search_simple=1&action=process&json=1&page_size=5"
                    + "&fields=product_name,nutriments&search_terms=" + enc(query);
            JSONArray found = new JSONObject(read(open(url))).optJSONArray("products");
            for (int i = 0; found != null && i < found.length(); i++) {
                JSONObject food = found.getJSONObject(i), n = food.optJSONObject("nutriments");
                if (n != null) add(list, "Open Food Facts", food.optString("product_name"),
                        n.optDouble("energy-kcal_100g", -1), n.optDouble("proteins_100g", -1));
            }
        } catch (IOException | JSONException e) {
            android.util.Log.w("HydrateOnline", "Open Food Facts search failed", e);
        }
        return list;
    }

    private static void add(List<Match> list, String source, String name, double kcal, double protein) {
        // entries with practically the same numbers would only repeat each other
        for (Match m : list)
            if (m.source.equals(source) && Math.abs(m.kcal - kcal) <= 3 && Math.abs(m.protein - protein) <= 0.7) return;
        if (!name.trim().isEmpty() && kcal >= 0 && kcal <= 900 && protein >= 0 && protein <= 100)
            list.add(new Match(source, MyFoods.clean(name), kcal, protein));
    }

    /** Top web results. Works without a key (rate limited). */
    static List<Page> web(SharedPreferences prefs, String query) throws IOException, JSONException {
        String exa = prefs.getString("exaKey", "").trim();
        if (!exa.isEmpty()) {
            try { return exa(exa, query); } catch (Exception e) { }
        }
        HttpURLConnection c = open("https://api.tavily.com/search");
        String key = prefs.getString("tavilyKey", "").trim();
        if (key.isEmpty()) c.setRequestProperty("X-Tavily-Access-Mode", "keyless");
        else c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        try (OutputStream out = c.getOutputStream()) {
            out.write(new JSONObject().put("query", query).put("max_results", 2).toString().getBytes(StandardCharsets.UTF_8));
        }
        JSONArray results = new JSONObject(read(c)).optJSONArray("results");
        List<Page> pages = new ArrayList<>();
        for (int i = 0; results != null && i < results.length() && pages.size() < 3; i++) {
            JSONObject r = results.getJSONObject(i);
            String url = r.optString("url"), text = r.optString("content");
            if (url.startsWith("https://") || url.startsWith("http://"))
                pages.add(new Page(r.optString("title", url), url, text.length() > 500 ? text.substring(0, 500) : text));
        }
        return pages;
    }

    private static List<Page> exa(String key, String query) throws IOException, JSONException {
        HttpURLConnection c = open("https://api.exa.ai/search");
        c.setRequestProperty("x-api-key", key);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestMethod("POST"); c.setDoOutput(true);
        try (OutputStream out = c.getOutputStream()) {
            out.write(new JSONObject().put("query", query).put("numResults", 3)
                .put("contents", new JSONObject().put("text", true)).toString().getBytes(StandardCharsets.UTF_8));
        }
        JSONArray results = new JSONObject(read(c)).optJSONArray("results");
        List<Page> pages = new ArrayList<>();
        for (int i = 0; results != null && i < results.length(); i++) {
            JSONObject r = results.getJSONObject(i);
            String text = r.optString("text");
            pages.add(new Page(r.optString("title", r.optString("url")), r.optString("url"),
                text.length() > 500 ? text.substring(0, 500) : text));
        }
        return pages;
    }
    private static String enc(String s) throws UnsupportedEncodingException { return URLEncoder.encode(s, "UTF-8"); }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(6000);
        c.setRequestProperty("User-Agent", "Aura/4.1 (Android personal app)");
        return c;
    }

    private static String read(HttpURLConnection c) throws IOException {
        try {
            if (c.getResponseCode() != 200) throw new IOException("Server answered " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    if (out.size() > 4000000) throw new IOException("Answer too large");
                    out.write(buffer, 0, n);
                }
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            c.disconnect();
        }
    }
}
