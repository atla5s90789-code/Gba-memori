package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Tombol di layar dengan multi-touch; jari bisa digeser antar tombol. */
final class TouchPad extends View {
    // bit tombol sesuai urutan GBA
    static final int A = 1, B = 2, SELECT = 4, START = 8, RIGHT = 16, LEFT = 32,
            UP = 64, DOWN = 128, R = 256, L = 512;
    static final int SAVE = 2, LOAD = 3, FAST = 4, REWIND = 5, MENU = 6;

    interface Listener {
        void onKeys(int keys);
        void onCommand(int command);
    }

    private static final class Key {
        final String label;
        final int bits, command;
        final RectF area = new RectF();
        Key(String label, int bits, int command) {
            this.label = label;
            this.bits = bits;
            this.command = command;
        }
    }

    private final Listener listener;
    private final List<Key> keys = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int pressed;

    TouchPad(Context context, Listener listener) {
        super(context);
        this.listener = listener;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        keys.clear();
        float u = h / 10f; // satuan ukuran
        // arah
        add("▲", UP, 1.7f * u, h - 4.9f * u, 1.5f * u, 1.5f * u);
        add("▼", DOWN, 1.7f * u, h - 1.9f * u, 1.5f * u, 1.5f * u);
        add("◀", LEFT, 0.2f * u, h - 3.4f * u, 1.5f * u, 1.5f * u);
        add("▶", RIGHT, 3.2f * u, h - 3.4f * u, 1.5f * u, 1.5f * u);
        add("A", A, w - 1.9f * u, h - 4.1f * u, 1.7f * u, 1.7f * u);
        add("B", B, w - 3.8f * u, h - 2.7f * u, 1.7f * u, 1.7f * u);
        add("L", L, 0.2f * u, h - 6.8f * u, 2.4f * u, 1.2f * u);
        add("R", R, w - 2.6f * u, h - 6.8f * u, 2.4f * u, 1.2f * u);
        add("SELECT", SELECT, w / 2f - 2.5f * u, h - 1.1f * u, 2.3f * u, 0.9f * u);
        add("START", START, w / 2f + 0.2f * u, h - 1.1f * u, 2.3f * u, 0.9f * u);
        // baris teratas kiri dibiarkan untuk ikon melayang; semua berakhir di atas tombol L dan R
        command("CEPAT", FAST, 0.2f * u, 1.35f * u, 2.4f * u, 0.85f * u);
        command("REWIND", REWIND, 0.2f * u, 2.28f * u, 2.4f * u, 0.85f * u);
        command("SIMPAN", SAVE, w - 2.6f * u, 0.15f * u, 2.4f * u, 0.9f * u);
        command("MUAT", LOAD, w - 2.6f * u, 1.18f * u, 2.4f * u, 0.9f * u);
        command("MENU", MENU, w - 2.6f * u, 2.21f * u, 2.4f * u, 0.9f * u);
    }

    private void add(String label, int bits, float x, float y, float w, float h) {
        Key k = new Key(label, bits, 0);
        k.area.set(x, y, x + w, y + h);
        keys.add(k);
    }

    private void command(String label, int command, float x, float y, float w, float h) {
        Key k = new Key(label, 0, command);
        k.area.set(x, y, x + w, y + h);
        keys.add(k);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (Key k : keys) {
            paint.setColor((k.bits & pressed) != 0 ? 0x99FFFFFF : 0x44FFFFFF);
            canvas.drawRoundRect(k.area, 16, 16, paint);
            paint.setColor(0xDDFFFFFF);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(Math.min(k.area.height() * 0.4f, k.area.width() * 0.24f));
            canvas.drawText(k.label, k.area.centerX(),
                    k.area.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int i = event.getActionIndex();
            for (Key k : keys) {
                if (k.command != 0 && k.area.contains(event.getX(i), event.getY(i))) {
                    listener.onCommand(k.command);
                }
            }
        }
        int now = 0;
        if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
            for (int i = 0; i < event.getPointerCount(); ++i) {
                if (action == MotionEvent.ACTION_POINTER_UP && i == event.getActionIndex()) continue;
                for (Key k : keys) {
                    if (k.area.contains(event.getX(i), event.getY(i))) now |= k.bits;
                }
            }
        }
        if (now != pressed) {
            pressed = now;
            listener.onKeys(now);
            invalidate();
        }
        return true;
    }
}
