package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.content.SharedPreferences;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    // --- set skin: "none", paket bawaan (hanya dibaca), atau slot milik pengguna ---

    static final String NONE = "none";
    static final String[] PACKS = { "bahari", "antariksa", "rimba", "neon", "tionghoa" };
    static final String[] PACK_LABELS = { "Bahari (petualangan laut)", "Antariksa", "Rimba Senja", "Neon Kota", "Tionghoa (gadis hanfu & lampion)" };
    static final String[] OWN = { "slot1", "slot2", "slot3", "slot4", "slot5" };
    // tombol game dan tampilan aplikasi dipilih terpisah
    static final String PAD_KIND = "pad.", UI_KIND = "ui.";

    private static boolean checked;
    private static final Map<String, Set<String>> packFiles = new HashMap<>();

    static String label(String set) {
        for (int i = 0; i < PACKS.length; ++i) {
            if (PACKS[i].equals(set)) return PACK_LABELS[i];
        }
        for (int i = 0; i < OWN.length; ++i) {
            if (OWN[i].equals(set)) return "Slot Saya " + (i + 1);
        }
        return "Tanpa skin";
    }

    static boolean isPack(String set) {
        return Arrays.asList(PACKS).contains(set);
    }

    private static boolean isOwn(String set) {
        return Arrays.asList(OWN).contains(set);
    }

    private static String kindOf(String slot) {
        return slot.startsWith(PAD_KIND) ? PAD_KIND : UI_KIND;
    }

    private static File root(Context context) {
        return new File(context.getFilesDir(), "skins");
    }

    private static File ownDir(Context context, String set) {
        File dir = new File(root(context), set);
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    private static SharedPreferences prefs(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("skins", Context.MODE_PRIVATE);
        if (!checked) {
            checked = true;
            migrate(context, prefs);
        }
        return prefs;
    }

    /** Skin dari versi 0.9, yang belum memakai slot, dipindahkan ke Slot Saya 1. */
    private static synchronized void migrate(Context context, SharedPreferences prefs) {
        File[] old = root(context).listFiles();
        if (old == null) return;
        SharedPreferences.Editor edit = prefs.edit();
        for (File f : old) {
            String name = f.getName();
            if (!f.isFile() || !name.endsWith(".png")) continue;
            if (f.renameTo(new File(ownDir(context, OWN[0]), name))) edit.putString(kindOf(name), OWN[0]);
        }
        edit.apply();
    }

    static String active(Context context, String kind) {
        String set = prefs(context).getString(kind, NONE);
        return isPack(set) || isOwn(set) ? set : NONE;
    }

    static void use(Context context, String kind, String set) {
        prefs(context).edit().putString(kind, set).apply();
    }

    /** Nama tempat skin yang terisi pada satu set, hanya untuk satu jenis. */
    static List<String> contents(Context context, String set, String kind) {
        List<String> slots = new ArrayList<>();
        Iterable<String> names;
        if (isPack(set)) {
            names = packFiles(context, set);
        } else if (isOwn(set)) {
            prefs(context); // memastikan migrasi sudah jalan
            String[] list = ownDir(context, set).list();
            names = list == null ? new ArrayList<String>() : Arrays.asList(list);
        } else {
            return slots;
        }
        for (String name : names) {
            if (name.startsWith(kind) && name.endsWith(".png")) slots.add(name.substring(0, name.length() - 4));
        }
        return slots;
    }

    private static synchronized Set<String> packFiles(Context context, String pack) {
        Set<String> files = packFiles.get(pack);
        if (files == null) {
            files = new HashSet<>();
            try {
                String[] list = context.getAssets().list("skins/" + pack);
                if (list != null) files.addAll(Arrays.asList(list));
            } catch (IOException ignored) {
                // dianggap kosong
            }
            packFiles.put(pack, files);
        }
        return files;
    }

    static boolean has(Context context, String slot) {
        String set = active(context, kindOf(slot));
        if (isPack(set)) return packFiles(context, set).contains(slot + ".png");
        return isOwn(set) && new File(ownDir(context, set), slot + ".png").isFile();
    }

    /** null bila tidak ada skin. Bitmap dipakai bersama, jangan di-recycle. */
    static Bitmap load(Context context, String slot) {
        if (!has(context, slot)) return null;
        return loadFrom(context, active(context, kindOf(slot)), slot);
    }

    /** Gambar dari set tertentu, misalnya untuk pratinjau. */
    static Bitmap loadFrom(Context context, String set, String slot) {
        File file = isOwn(set) ? new File(ownDir(context, set), slot + ".png") : null;
        String key = set + "/" + slot + (file == null ? "" : ":" + file.lastModified() + ":" + file.length());
        Bitmap image = cache.get(key);
        if (image == null) {
            if (file != null) {
                image = BitmapFactory.decodeFile(file.getPath());
            } else if (isPack(set)) {
                try (InputStream in = context.getAssets().open("skins/" + set + "/" + slot + ".png")) {
                    image = BitmapFactory.decodeStream(in);
                } catch (IOException e) {
                    return null;
                }
            }
            if (image != null) cache.put(key, image);
        }
        return image;
    }

    /**
     * Memastikan skin jenis ini bisa diubah. Paket bawaan atau "tanpa skin" disalin dulu ke
     * Slot Saya yang masih kosong, lalu slot itu dipakai. Mengembalikan nama slot.
     */
    static synchronized String editable(Context context, String kind) throws IOException {
        String set = active(context, kind);
        if (isOwn(set)) return set;
        for (String own : OWN) {
            if (!contents(context, own, kind).isEmpty()) continue;
            for (String slot : contents(context, set, kind)) {
                try (InputStream in = context.getAssets().open("skins/" + set + "/" + slot + ".png");
                     OutputStream out = new FileOutputStream(new File(ownDir(context, own), slot + ".png"))) {
                    byte[] buffer = new byte[65536];
                    int n;
                    while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                }
            }
            use(context, kind, own);
            return own;
        }
        throw new IOException("semua Slot Saya terisi. Pilih salah satu dulu lewat Paket dan slot skin");
    }

    static void delete(Context context, String slot) throws IOException {
        if (!has(context, slot)) return;
        new File(ownDir(context, editable(context, kindOf(slot))), slot + ".png").delete();
    }

    /** Mengosongkan satu jenis skin pada Slot Saya. */
    static void clear(Context context, String set, String kind) {
        if (!isOwn(set)) return;
        for (String slot : contents(context, set, kind)) {
            new File(ownDir(context, set), slot + ".png").delete();
        }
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
        File target = new File(ownDir(context, editable(context, kindOf(slot))), slot + ".png"), temp = new File(target.getPath() + ".tmp");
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
        private final boolean slices;

        /** slices: sudut dijaga proporsinya, hanya bagian tengah yang diregangkan. */
        Stretch(Resources resources, Bitmap image, boolean slices) {
            super(resources, image);
            this.slices = slices;
        }

        @Override public void draw(Canvas canvas) {
            if (!slices) {
                super.draw(canvas);
                return;
            }
            Bitmap image = getBitmap();
            Rect b = getBounds();
            int from = Math.min(image.getWidth(), image.getHeight()) / 4;
            int to = Math.min(b.width(), b.height()) / 4;
            int[] sx = { 0, from, image.getWidth() - from, image.getWidth() };
            int[] sy = { 0, from, image.getHeight() - from, image.getHeight() };
            int[] dx = { b.left, b.left + to, b.right - to, b.right };
            int[] dy = { b.top, b.top + to, b.bottom - to, b.bottom };
            Rect source = new Rect(), target = new Rect();
            for (int y = 0; y < 3; ++y) {
                for (int x = 0; x < 3; ++x) {
                    source.set(sx[x], sy[y], sx[x + 1], sy[y + 1]);
                    target.set(dx[x], dy[y], dx[x + 1], dy[y + 1]);
                    canvas.drawBitmap(image, source, target, getPaint());
                }
            }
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
