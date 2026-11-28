package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** File save state per game: 10 slot dan satu slot otomatis, masing-masing dengan gambar. */
final class StateStore {
    static final int SLOTS = 10;
    static final int AUTO = -1;

    private final File dir;
    private final String rom;

    StateStore(Context context, String romName) {
        dir = new File(context.getFilesDir(), "states");
        if (!dir.isDirectory()) dir.mkdirs();
        rom = romName;
        // state satu slot dari versi lama dipindahkan ke slot 1
        File old = new File(dir, rom + ".ss");
        if (old.isFile() && !stateFile(0).exists()) old.renameTo(stateFile(0));
    }

    static String name(int slot) {
        return slot == AUTO ? "Otomatis" : "Slot " + (slot + 1);
    }

    private String base(int slot) {
        return rom + (slot == AUTO ? ".auto" : ".slot" + (slot + 1));
    }

    private File stateFile(int slot) {
        return new File(dir, base(slot) + ".ss");
    }

    private File imageFile(int slot) {
        return new File(dir, base(slot) + ".png");
    }

    boolean exists(int slot) {
        return stateFile(slot).isFile();
    }

    String time(int slot) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US)
                .format(new Date(stateFile(slot).lastModified()));
    }

    /** null bila belum ada gambar (misalnya state dari versi lama). */
    Bitmap image(int slot) {
        return imageFile(slot).isFile() ? BitmapFactory.decodeFile(imageFile(slot).getPath()) : null;
    }

    boolean save(int slot) {
        Bitmap shot = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888);
        Native.copyVideo(shot);
        if (!Native.saveState(stateFile(slot).getPath())) return false;
        File image = imageFile(slot);
        try (OutputStream out = new FileOutputStream(image)) {
            shot.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException e) {
            image.delete(); // lebih baik tanpa gambar daripada gambar yang salah
        }
        return true;
    }

    boolean load(int slot) {
        return exists(slot) && Native.loadState(stateFile(slot).getPath());
    }

    void delete(int slot) {
        stateFile(slot).delete();
        imageFile(slot).delete();
    }
}
