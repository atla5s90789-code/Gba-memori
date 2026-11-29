package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Gambar skin pilihan pengguna dan tata letak tombol layar. */
final class SkinStore {
    // skin tampilan aplikasi: nama tempat, keterangan, sisi terpanjang saat disimpan
    static final String HOME = "ui.home", HEADER = "ui.header", BUTTON = "ui.button", PRIMARY = "ui.play",
            MENU = "ui.menu", SEARCH = "ui.search", GAME = "ui.game";
    static final String[] UI_SLOTS = { HOME, HEADER, BUTTON, PRIMARY, MENU, SEARCH, GAME };
    static final String[] UI_LABELS = {
        "Latar beranda", "Bar atas beranda", "Tombol aplikasi", "Tombol utama (Mainkan, Lanjut main)",
        "Latar menu game dan panel memori", "Ikon pencarian memori", "Latar di sekitar layar game",
    };
    private static final int[] UI_SIDES = { 1600, 1280, 384, 512, 1600, 192, 1600 };
    private static final int PAD_SIDE = 384;

    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    private SkinStore() {}

    static String pad(String id, boolean down) {
        return "pad." + id + (down ? ".down" : "");
    }

    private static File file(Context context, String slot) {
        File dir = new File(context.getFilesDir(), "skins");
        if (!dir.isDirectory()) dir.mkdirs();
        return new File(dir, slot + ".png");
    }

    static boolean has(Context context, String slot) {
        return file(context, slot).isFile();
    }

    /** null bila tidak ada skin. Bitmap dipakai bersama, jangan di-recycle. */
    static Bitmap load(Context context, String slot) {
        File file = file(context, slot);
        if (!file.isFile()) return null;
        String key = slot + ":" + file.lastModified() + ":" + file.length();
        Bitmap image = cache.get(key);
        if (image == null) {
            image = BitmapFactory.decodeFile(file.getPath());
            if (image != null) cache.put(key, image);
        }
        return image;
    }

    static void delete(Context context, String slot) {
        file(context, slot).delete();
    }

    static int maxSide(String slot) {
        for (int i = 0; i < UI_SLOTS.length; ++i) {
            if (UI_SLOTS[i].equals(slot)) return UI_SIDES[i];
        }
        return PAD_SIDE;
    }

    /** Menyalin gambar pilihan sebagai PNG (transparansi tetap). Jangan dipanggil di thread UI. */
    static void importImage(Context context, String slot, Uri uri) throws IOException {
        int limit = maxSide(slot);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        decode(context, uri, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("bukan file gambar");
        int longest = Math.max(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (longest / (options.inSampleSize * 2) >= limit) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        Bitmap image = decode(context, uri, options);
        if (image == null) throw new IOException("gambar tidak bisa dibaca");
        float scale = limit / (float) Math.max(image.getWidth(), image.getHeight());
        if (scale < 1) {
            image = Bitmap.createScaledBitmap(image, Math.max(1, Math.round(image.getWidth() * scale)),
                    Math.max(1, Math.round(image.getHeight() * scale)), true);
        }
        File target = file(context, slot), temp = new File(target.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(temp)) {
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("gambar tidak bisa disimpan");
        }
        if (!temp.renameTo(target)) throw new IOException("gambar tidak bisa disimpan");
    }

    private static Bitmap decode(Context context, Uri uri, BitmapFactory.Options options) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("gambar tidak bisa dibuka");
            return BitmapFactory.decodeStream(in, null, options);
        } catch (SecurityException e) {
            throw new IOException("tidak ada izin membaca gambar");
        }
    }

    // --- tombol game ---

    static PadLayout padLayout(Context context) {
        return PadLayout.decode(context.getSharedPreferences("padlayout", Context.MODE_PRIVATE)
                .getString("spots", ""));
    }

    static void savePadLayout(Context context, PadLayout layout) {
        context.getSharedPreferences("padlayout", Context.MODE_PRIVATE).edit()
                .putString("spots", layout.encode()).apply();
    }

    static void applySkins(Context context, TouchPad pad) {
        for (String id : TouchPad.IDS) {
            pad.setSkin(id, load(context, pad(id, false)), load(context, pad(id, true)));
        }
    }

    /** Bagian tengah gambar yang rasionya sama dengan daerah width x height. */
    static Rect centerCrop(Bitmap image, int width, int height) {
        int w = image.getWidth(), h = image.getHeight();
        if ((long) w * height > (long) h * width) {
            int cut = (int) Math.max(1, (long) h * width / Math.max(1, height));
            return new Rect((w - cut) / 2, 0, (w + cut) / 2, h);
        }
        int cut = (int) Math.max(1, (long) w * height / Math.max(1, width));
        return new Rect(0, (h - cut) / 2, w, (h + cut) / 2);
    }

    /** Gambar yang diregangkan tanpa memaksakan ukurannya pada tombol. */
    static final class Stretch extends BitmapDrawable {
        Stretch(Resources resources, Bitmap image) {
            super(resources, image);
        }
        @Override public int getIntrinsicWidth() { return -1; }
        @Override public int getIntrinsicHeight() { return -1; }
        @Override public int getMinimumWidth() { return 0; }
        @Override public int getMinimumHeight() { return 0; }
    }

    /** Latar yang memenuhi daerahnya tanpa melar, dengan lapisan warna agar tulisan terbaca. */
    static final class Backdrop extends Drawable {
        private final Bitmap image;
        private final int shade;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

        Backdrop(Bitmap image, int shade) {
            this.image = image;
            this.shade = shade;
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            canvas.drawBitmap(image, centerCrop(image, bounds.width(), bounds.height()), bounds, paint);
            Paint over = new Paint();
            over.setColor(shade);
            canvas.drawRect(bounds, over);
        }

        // ukuran gambar tidak boleh memengaruhi tata letak
        @Override public int getIntrinsicWidth() { return -1; }
        @Override public int getIntrinsicHeight() { return -1; }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
