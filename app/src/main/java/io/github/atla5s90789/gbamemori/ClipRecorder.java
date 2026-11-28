package io.github.atla5s90789.gbamemori;

import android.graphics.Bitmap;

import java.util.ArrayList;
import java.util.List;

/** Menyimpan beberapa detik terakhir permainan di memori untuk cuplikan di daftar game. */
final class ClipRecorder {
    static final int EVERY = 6;      // satu gambar tiap 6 frame GBA (sekitar 10 per detik)
    private static final int SIZE = 32;
    private static final int MINIMUM = 30; // sekitar 3 detik, agar layar hitam saat boot tidak tersimpan

    private final Bitmap[] ring = new Bitmap[SIZE];
    private int frames, taken;

    /** Dipanggil thread emulator setelah setiap frame. */
    synchronized void frame() {
        if (++frames % EVERY != 0) return;
        int i = taken % SIZE;
        if (ring[i] == null) ring[i] = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888);
        Native.copyVideo(ring[i]);
        ++taken;
    }

    synchronized void save(Covers covers, String game) {
        if (taken < MINIMUM) return;
        List<Bitmap> ordered = new ArrayList<>();
        for (int i = Math.max(0, taken - SIZE); i < taken; ++i) ordered.add(ring[i % SIZE]);
        covers.saveSession(game, ordered);
    }
}
