package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/**
 * Gambar per game: cover pilihan sendiri, layar terakhir dimainkan, dan cuplikan
 * bergerak (frame 240x160 disusun ke bawah dalam satu PNG).
 */
final class Covers {
    private static final int MAX_SIDE = 720;

    private final Context context;
    private final File dir;

    Covers(Context context) {
        this.context = context.getApplicationContext();
        dir = new File(context.getFilesDir(), "covers");
        if (!dir.isDirectory()) dir.mkdirs();
    }

    private File custom(String game) {
        return new File(dir, game + ".cover.png");
    }

    private File last(String game) {
        return new File(dir, game + ".last.png");
    }

    private File clip(String game) {
        return new File(dir, game + ".clip.png");
    }

    boolean hasCustom(String game) {
        return custom(game).isFile();
    }

    boolean hasLast(String game) {
        return last(game).isFile();
    }

    /** Cover pilihan, atau layar terakhir; null bila belum ada keduanya. */
    File file(String game) {
        if (custom(game).isFile()) return custom(game);
        return last(game).isFile() ? last(game) : null;
    }

    boolean set(String game, Bitmap bitmap) {
        return write(bitmap, custom(game));
    }

    /** Menjadikan layar terakhir saat ini sebagai cover tetap. */
    boolean pinLast(String game) {
        Bitmap image = BitmapFactory.decodeFile(last(game).getPath());
        return image != null && set(game, image);
    }

    void reset(String game) {
        custom(game).delete();
    }

    /** Dari galeri; gambar besar diperkecil. Jangan dipanggil di thread UI. */
    void set(String game, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        decode(uri, options);
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("bukan file gambar");
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_SIDE) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        Bitmap image = decode(uri, options);
        if (image == null || !set(game, image)) throw new IOException("gambar tidak bisa disimpan");
    }

    private Bitmap decode(Uri uri, BitmapFactory.Options options) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("gambar tidak bisa dibuka");
            return BitmapFactory.decodeStream(in, null, options);
        } catch (SecurityException e) {
            throw new IOException("tidak ada izin membaca gambar");
        }
    }

    /** Menyimpan layar terakhir dan cuplikan dari satu sesi bermain; frame berurutan, tidak kosong. */
    void saveSession(String game, List<Bitmap> frames) {
        write(frames.get(frames.size() - 1), last(game));
        Bitmap sheet = Bitmap.createBitmap(240, 160 * frames.size(), Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(sheet);
        for (int i = 0; i < frames.size(); ++i) canvas.drawBitmap(frames.get(i), 0, 160 * i, null);
        write(sheet, clip(game));
        sheet.recycle();
    }

    /** Lembar cuplikan, atau null. */
    Bitmap clipSheet(String game) {
        if (!clip(game).isFile()) return null;
        Bitmap sheet = BitmapFactory.decodeFile(clip(game).getPath());
        return sheet != null && sheet.getWidth() == 240 && sheet.getHeight() >= 160 ? sheet : null;
    }

    private static boolean write(Bitmap bitmap, File file) {
        File temp = new File(file.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(temp)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return false;
        } catch (IOException e) {
            temp.delete();
            return false;
        }
        return temp.renameTo(file);
    }
}
