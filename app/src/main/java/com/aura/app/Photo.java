package com.aura.app;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import java.io.*;

/** Takes or picks a meal photo and shrinks it for the model. */
final class Photo {
    static final int TAKE = 31, PICK = 32;

    private static File camera(MainActivity a) {
        File folder = new File(a.getCacheDir(), "camera");
        folder.mkdirs();
        return new File(folder, "meal.jpg");
    }

    static boolean forCoach;

    static void askCoach(MainActivity a) { forCoach = true; ask(a); }

    static void ask(MainActivity a) {
        if (!forCoach) forCoach = false;
        a.hideKeyboard();
        Sheet sheet = new Sheet(a, "Meal photo", "Experimental. Portions are a guess.", false);
        sheet.option(R.drawable.ic_camera, "Take a photo", "Use your camera", () -> open(a, true));
        sheet.option(R.drawable.ic_image, "Choose from gallery", "Pick a picture you already have", () -> open(a, false));
        sheet.show();
    }

    private static void open(MainActivity a, boolean camera) {
        try {
            if (camera) {
                Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".files", camera(a));
                Intent take = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri);
                take.setClipData(ClipData.newRawUri("photo", uri));
                take.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                a.startActivityForResult(take, TAKE);
            } else {
                a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
                        .addCategory(Intent.CATEGORY_OPENABLE), PICK);
            }
        } catch (ActivityNotFoundException e) {
            a.toast("No app can do that on this phone");
        } catch (RuntimeException e) {
            android.util.Log.e("HydratePhoto", "Could not open the camera or gallery", e);
            a.toast("Could not open it: " + e.getMessage());
        }
    }

    static void result(MainActivity a, int request, Intent data) {
        try {
            File source = camera(a);
            if (request == PICK) {
                if (data == null || data.getData() == null) return;
                source = new File(a.getCacheDir(), "picked.jpg");
                try (InputStream in = a.getContentResolver().openInputStream(data.getData());
                     OutputStream out = new FileOutputStream(source)) {
                    byte[] buffer = new byte[8192];
                    for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                }
            }
            File shrunk = shrink(a, source);
            if (forCoach) { forCoach = false; Coach.photo(a, shrunk); } else Chat.photo(a, shrunk);
            source.delete();
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            android.util.Log.e("HydratePhoto", "Could not read the photo", e);
            a.toast("Could not read the photo");
        }
    }

    private static File shrink(MainActivity a, File source) throws IOException {
        BitmapFactory.Options size = new BitmapFactory.Options();
        size.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(source.getPath(), size);
        BitmapFactory.Options load = new BitmapFactory.Options();
        load.inSampleSize = 1;
        while (Math.max(size.outWidth, size.outHeight) / load.inSampleSize > 1536) load.inSampleSize *= 2;
        Bitmap b = BitmapFactory.decodeFile(source.getPath(), load);
        if (b == null) throw new IOException("Not a picture");
        int turn = new ExifInterface(source.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        Matrix m = new Matrix();
        float scale = Math.min(1f, 768f / Math.max(b.getWidth(), b.getHeight()));
        m.postScale(scale, scale);
        if (turn == ExifInterface.ORIENTATION_ROTATE_90) m.postRotate(90);
        else if (turn == ExifInterface.ORIENTATION_ROTATE_180) m.postRotate(180);
        else if (turn == ExifInterface.ORIENTATION_ROTATE_270) m.postRotate(270);
        Bitmap small = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        File out = new File(a.getFilesDir(), "meal-" + System.currentTimeMillis() + ".jpg");
        try (OutputStream stream = new FileOutputStream(out)) {
            small.compress(Bitmap.CompressFormat.JPEG, 90, stream);
        }
        // keep only the last few photos
        File[] old = a.getFilesDir().listFiles((dir, name) -> name.startsWith("meal-"));
        if (old != null && old.length > 8) {
            java.util.Arrays.sort(old);
            for (int i = 0; i < old.length - 8; i++) old[i].delete();
        }
        return out;
    }
}
