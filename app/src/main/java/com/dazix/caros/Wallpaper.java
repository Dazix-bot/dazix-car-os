package com.dazix.caros;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Built-in gradients, or one picture copied and downscaled into app storage. */
final class Wallpaper {
    static final String[] NAMES = {"Midnight Pink", "Violet Dusk", "Pure Black"};
    static final int CUSTOM = 3;
    private static Bitmap cached;

    private static File file(Context c) {
        return new File(c.getFilesDir(), "wallpaper.jpg");
    }

    static void apply(Context c, View root) {
        int choice = Prefs.get(c).getInt(Prefs.WALLPAPER, 0);
        int black = c.getColor(R.color.bg_primary);
        if (choice == CUSTOM) {
            if (cached == null && file(c).exists()) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                cached = BitmapFactory.decodeFile(file(c).getPath(), o);
            }
            if (cached != null) {
                root.setBackground(new BitmapDrawable(c.getResources(), cached));
                return;
            }
            choice = 0;
        }
        if (choice == 2) {
            root.setBackground(new ColorDrawable(black));
            return;
        }
        int middle = c.getColor(R.color.bg_secondary);
        int end = choice == 1 ? 0xFF24103A : 0xFF260C20;
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{black, middle, end}));
    }

    /** Returns false if the picture cannot be read. Crops to 1024x600. */
    static boolean save(Context c, Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            if (o.outWidth <= 0 || o.outHeight <= 0) return false;
            o.inSampleSize = 1;
            while (o.outWidth / (o.inSampleSize * 2) >= 1024
                    && o.outHeight / (o.inSampleSize * 2) >= 600) o.inSampleSize *= 2;
            o.inJustDecodeBounds = false;
            Bitmap src;
            try (InputStream in = c.getContentResolver().openInputStream(uri)) {
                src = BitmapFactory.decodeStream(in, null, o);
            }
            if (src == null) return false;
            float scale = Math.max(1024f / src.getWidth(), 600f / src.getHeight());
            Bitmap scaled = Bitmap.createScaledBitmap(src,
                    Math.max(1024, Math.round(src.getWidth() * scale)),
                    Math.max(600, Math.round(src.getHeight() * scale)), true);
            Bitmap out = Bitmap.createBitmap(scaled, (scaled.getWidth() - 1024) / 2,
                    (scaled.getHeight() - 600) / 2, 1024, 600);
            try (FileOutputStream os = new FileOutputStream(file(c))) {
                out.compress(Bitmap.CompressFormat.JPEG, 90, os);
            }
            cached = null;
            return true;
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return false;
        }
    }
}
