package com.aura.app;

import android.app.ActivityManager;
import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.widget.Toast;
import java.io.File;

/** The AI models that can be downloaded, and which one is in use. */
final class Models {
    // Indices 0/1 keep their old meaning so existing installs keep their model.
    static final String[] NAMES = {"Pro • Gemma 4 E2B", "Max • Qwen3.8 4B",
            "Lite • Qwen3 0.6B", "Balanced • Qwen3 1.7B"};
    static final String[] NOTES = {"2.6 GB • best answers, reads photos",
            "2.8 GB • text only, slower, experimental",
            "0.6 GB • low-end phones, text only, fastest",
            "1.0 GB • mid phones, text only"};
    static final String[] FILES = {Chat.FILE, "Qwen3.8-4B-Q4_K_M.gguf",
            "Qwen3-0.6B.litertlm", "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm"};
    static final String[] URLS = {Chat.URL,
            "https://huggingface.co/empero-ai/Qwen3.8-4B-GGUF/resolve/main/Qwen3.8-4B-Q4_K_M.gguf",
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm",
            "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm"};
    private static final String[] KEYS = {"modelDownload", "qwenDownload", "liteDownload", "balancedDownload"};
    private static final int[] ORDER = {2, 3, 0, 1}; // Lite, Balanced, Pro, Max

    static int selected(MainActivity a) {
        int i = a.prefs.getInt("aiModel", 0);
        return i >= 0 && i < NAMES.length ? i : 0;
    }

    /** Tier that fits this phone: Lite under 4 GB RAM, Balanced under 6, else Pro. */
    static int recommended(MainActivity a) {
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        ((ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(info);
        double gb = info.totalMem / 1e9;
        return gb < 4 ? 2 : gb < 6 ? 3 : 0;
    }

    /** -1 when ready, -2 when not downloaded, otherwise percent done. */
    static int state(MainActivity a, int i) {
        File dir = a.getExternalFilesDir(null);
        if (dir == null) return -2;
        long id = a.prefs.getLong(KEYS[i], -1);
        if (id >= 0) {
            DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
            try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                if (c != null && c.moveToFirst()) {
                    int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    if (status != DownloadManager.STATUS_SUCCESSFUL && status != DownloadManager.STATUS_FAILED) {
                        long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        long all = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                        return all > 0 ? (int) (done * 100 / all) : 0;
                    }
                    if (status == DownloadManager.STATUS_FAILED) dm.remove(id);
                }
            }
            a.prefs.edit().remove(KEYS[i]).apply();
        }
        return new File(dir, FILES[i]).exists() ? -1 : -2;
    }

    static void sheet(MainActivity a) { sheet(a, false); }

    static void sheet(MainActivity a, boolean fromSettings) {
        a.hideKeyboard();
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        ((ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(info);
        Sheet sheet = new Sheet(a, "AI model", "This phone has about " + Math.round(info.totalMem / 1e9)
                + " GB of RAM. Download on Wi-Fi. Photo meals need Pro.", false);
        for (int index : ORDER) {
            final int i = index;
            final int n = i;
            int state = state(a, i);
            String status = state >= 0 ? "Downloading " + state + "% (tap to refresh)"
                    : state == -2 ? "Tap to download" : selected(a) == i ? "✓ In use" : "Tap to use";
            sheet.option(R.drawable.ic_coach, NAMES[i] + (recommended(a) == i ? "  ★" : ""),
                    NOTES[i] + (recommended(a) == i ? " • recommended for this phone" : "")
                            + " • " + status, () -> {
                int now = state(a, n);
                if (now == -1) {
                    a.prefs.edit().putInt("aiModel", n).apply();
                    Toast.makeText(a, "Using " + NAMES[n], Toast.LENGTH_SHORT).show();
                    a.render();
                    return;
                }
                File dir = a.getExternalFilesDir(null);
                if (now == -2 && dir != null) {
                    DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
                    long id = dm.enqueue(new DownloadManager.Request(Uri.parse(URLS[n])).setTitle(NAMES[n])
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalFilesDir(a, null, FILES[n]));
                    a.prefs.edit().putLong(KEYS[n], id).apply();
                }
                sheet(a, fromSettings);
            });
        }
        for (int index : ORDER) {
            final int n = index;
            if (fromSettings && state(a, n) == -1 && selected(a) != n) {
                File dir = a.getExternalFilesDir(null);
                sheet.option(R.drawable.ic_close, "Delete " + NAMES[n],
                        "Free storage; you can download it again", () -> a.round(
                                new android.app.AlertDialog.Builder(a)
                                        .setTitle("Delete " + NAMES[n] + "?")
                                        .setMessage("This frees storage. You can download it again later on Wi-Fi.")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Delete", (d, w) -> {
                                            if (dir != null) new File(dir, FILES[n]).delete();
                                            sheet(a, true);
                                        })));
            }
        }
        sheet.show();
    }
}
