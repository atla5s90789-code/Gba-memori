package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.io.File;

/**
 * Pratinjau bergerak di daftar game: cuplikan permainan terakhir, atau demo dari awal
 * bila belum ada cuplikan. Tanpa suara dan tanpa kontrol.
 */
final class PreviewView extends View {
    private final Paint paint = new Paint(); // tanpa filter agar piksel tetap tajam
    private final Rect source = new Rect();
    private final RectF target = new RectF();
    private Bitmap shown;
    private int row;
    private Thread thread;
    private volatile boolean running;

    PreviewView(Context context) {
        super(context);
        setBackgroundColor(0xFF000000);
    }

    /** Gambar diam, misalnya cover, selagi ROM disiapkan. */
    void showStill(Bitmap bitmap) {
        stop();
        shown = bitmap;
        row = -1;
        invalidate();
    }

    void playClip(final Bitmap sheet) {
        stop();
        final int count = sheet.getHeight() / 160;
        start(new Runnable() {
            @Override public void run() {
                for (int i = 0; running; i = (i + 1) % count) {
                    publish(sheet, i);
                    // berhenti sebentar di layar terakhir
                    pause(i == count - 1 ? 1500 : 100);
                }
            }
        });
    }

    /** Menjalankan ROM di emulator terpisah yang tidak membaca atau menulis save. */
    void playDemo(final File rom) {
        stop();
        start(new Runnable() {
            @Override public void run() {
                if (!Native.previewOpen(rom.getPath())) return;
                Bitmap[] frames = {
                    Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888),
                    Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888),
                };
                try {
                    long due = SystemClock.uptimeMillis();
                    for (int i = 0; running; i ^= 1) {
                        Native.previewFrames(2, frames[i]); // 2 frame GBA, digambar 30 kali per detik
                        publish(frames[i], 0);
                        due += 33;
                        long wait = due - SystemClock.uptimeMillis();
                        if (wait > 0) pause(wait);
                        else due = SystemClock.uptimeMillis();
                    }
                } finally {
                    Native.previewClose();
                }
            }
        });
    }

    /** Jeda yang langsung berakhir saat stop() dipanggil. */
    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            running = false;
        }
    }

    private void start(Runnable body) {
        running = true;
        thread = new Thread(body, "pratinjau");
        thread.start();
    }

    private void publish(final Bitmap bitmap, final int index) {
        final Thread from = Thread.currentThread();
        post(new Runnable() {
            @Override public void run() {
                if (thread != from) return; // sudah diganti pratinjau lain
                shown = bitmap;
                row = index;
                invalidate();
            }
        });
    }

    /** Menunggu thread pratinjau selesai. Hanya dipanggil dari thread UI. */
    void stop() {
        running = false;
        if (thread == null) return;
        thread.interrupt();
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        thread = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (shown == null) return;
        if (row < 0) source.set(0, 0, shown.getWidth(), shown.getHeight());
        else source.set(0, row * 160, 240, row * 160 + 160);
        float scale = Math.min(getWidth() / (float) source.width(), getHeight() / (float) source.height());
        float w = source.width() * scale, h = source.height() * scale;
        float x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
        target.set(x, y, x + w, y + h);
        canvas.drawBitmap(shown, source, target, paint);
    }
}
