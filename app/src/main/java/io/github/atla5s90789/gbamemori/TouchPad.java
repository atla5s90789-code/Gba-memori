package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Tombol di layar dengan multi-touch; jari bisa digeser antar tombol. */
final class TouchPad extends View {
    // bit tombol sesuai urutan GBA
    static final int A = 1, B = 2, SELECT = 4, START = 8, RIGHT = 16, LEFT = 32,
            UP = 64, DOWN = 128, R = 256, L = 512;
    // bukan tombol GBA: diubah menjadi tekan-lepas oleh applyTurbo
    static final int TURBO_A = 1024, TURBO_B = 2048;
    static final int SAVE = 2, LOAD = 3, FAST = 4, REWIND = 5, MENU = 6;

    interface Listener {
        void onKeys(int keys);
        void onCommand(int command);
    }

    private static final int ROUND = 0, PILL = 1, COMMAND = 2;

    private static final class Key {
        final String label;
        final int bits, command, shape;
        final RectF area = new RectF();
        Key(String label, int bits, int command, int shape) {
            this.label = label;
            this.bits = bits;
            this.command = command;
            this.shape = shape;
        }
    }

    /** Warna satu tema: isi tombol (atas, bawah), garis tepi, tulisan, dan tombol yang ditekan. */
    private static final class Theme {
        final int top, bottom, rim, text, active;
        Theme(int top, int bottom, int rim, int text, int active) {
            this.top = top;
            this.bottom = bottom;
            this.rim = rim;
            this.text = text;
            this.active = active;
        }
    }

    // urutan sama dengan pilihan di Settings
    private static final Theme[] THEMES = {
        new Theme(0xFF4A545C, 0xFF22282D, 0xFF8A969E, 0xFFF5F7F8, 0xFF26A69A), // genggam gelap
        new Theme(0xFFF4F6F7, 0xFFB4BCC2, 0xFF7C868D, 0xFF273238, 0xFF4DD0C0), // genggam perak
        null,                                                                  // klasik
    };

    private final Listener listener;
    private final List<Key> keys = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private float unit, dpadX, dpadY;
    private boolean turbo;
    private int pressed;
    private int theme;
    private float opacity = 0.65f;

    TouchPad(Context context, Listener listener) {
        super(context);
        this.listener = listener;
    }

    /** Tombol turbo menekan dan melepas A atau B bergantian tiap 2 frame (sekitar 15 kali per detik). */
    static int applyTurbo(int keys, int frame) {
        int out = keys & 0x3FF;
        if ((frame & 3) < 2) {
            if ((keys & TURBO_A) != 0) out |= A;
            if ((keys & TURBO_B) != 0) out |= B;
        }
        return out;
    }

    void setStyle(int theme, float opacity, boolean turbo) {
        this.theme = theme >= 0 && theme < THEMES.length ? theme : 0;
        this.opacity = opacity;
        if (this.turbo != turbo) {
            this.turbo = turbo;
            if (getWidth() > 0) layoutKeys(getWidth(), getHeight());
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        layoutKeys(w, h);
    }

    private void layoutKeys(int w, int h) {
        keys.clear();
        float u = h / 10f; // satuan ukuran
        unit = u;
        // tombol arah: satu salib, dihitung dari titik tengahnya
        dpadX = 2.45f * u;
        dpadY = h - 2.65f * u;
        add("A", A, ROUND, w - 1.9f * u, h - 4.1f * u, 1.7f * u, 1.7f * u);
        add("B", B, ROUND, w - 3.8f * u, h - 2.7f * u, 1.7f * u, 1.7f * u);
        if (turbo) {
            add("A»", TURBO_A, ROUND, w - 1.65f * u, h - 5.45f * u, 1.2f * u, 1.2f * u);
            add("B»", TURBO_B, ROUND, w - 3.55f * u, h - 4.15f * u, 1.2f * u, 1.2f * u);
        }
        add("L", L, PILL, 0.2f * u, h - 6.8f * u, 2.4f * u, 1.2f * u);
        add("R", R, PILL, w - 2.6f * u, h - 6.8f * u, 2.4f * u, 1.2f * u);
        add("SELECT", SELECT, PILL, w / 2f - 2.5f * u, h - 1.0f * u, 2.3f * u, 0.8f * u);
        add("START", START, PILL, w / 2f + 0.2f * u, h - 1.0f * u, 2.3f * u, 0.8f * u);
        // baris teratas kiri dibiarkan untuk ikon melayang; semua berakhir di atas tombol L dan R
        command("CEPAT", FAST, 0.2f * u, 1.35f * u, 2.4f * u, 0.85f * u);
        command("REWIND", REWIND, 0.2f * u, 2.28f * u, 2.4f * u, 0.85f * u);
        command("SIMPAN", SAVE, w - 2.6f * u, 0.15f * u, 2.4f * u, 0.9f * u);
        command("MUAT", LOAD, w - 2.6f * u, 1.18f * u, 2.4f * u, 0.9f * u);
        command("MENU", MENU, w - 2.6f * u, 2.21f * u, 2.4f * u, 0.9f * u);
    }

    private void add(String label, int bits, int shape, float x, float y, float w, float h) {
        Key k = new Key(label, bits, 0, shape);
        k.area.set(x, y, x + w, y + h);
        keys.add(k);
    }

    private void command(String label, int command, float x, float y, float w, float h) {
        Key k = new Key(label, 0, command, COMMAND);
        k.area.set(x, y, x + w, y + h);
        keys.add(k);
    }

    // --- gambar ---

    /** Warna dengan alpha dikalikan transparansi pilihan. */
    private int fade(int color) {
        int alpha = Math.round((color >>> 24) * opacity);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private void fillShape(Canvas canvas, Path shape, RectF bounds, boolean down) {
        Theme t = THEMES[theme];
        paint.setStyle(Paint.Style.FILL);
        if (t == null) {
            paint.setColor(fade(down ? 0xFFFFFFFF : 0x70FFFFFF));
            canvas.drawPath(shape, paint);
            return;
        }
        // bayangan, isi bergradasi, lalu garis tepi
        if (!down) {
            canvas.save();
            canvas.translate(0, unit * 0.09f);
            paint.setColor(fade(0x80000000));
            canvas.drawPath(shape, paint);
            canvas.restore();
        }
        paint.setColor(0xFF000000);
        paint.setAlpha(Math.round(255 * opacity));
        paint.setShader(new LinearGradient(0, bounds.top, 0, bounds.bottom,
                down ? t.active : t.top, down ? t.active : t.bottom, Shader.TileMode.CLAMP));
        canvas.drawPath(shape, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2, unit * 0.04f));
        paint.setColor(fade(t.rim));
        canvas.drawPath(shape, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private int textColor() {
        return fade(THEMES[theme] == null ? 0xFFFFFFFF : THEMES[theme].text);
    }

    private void label(Canvas canvas, String text, float x, float y, float size) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(textColor());
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size);
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private void triangle(Canvas canvas, float x1, float y1, float x2, float y2, float x3, float y3) {
        path.reset();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        path.lineTo(x3, y3);
        path.close();
        canvas.drawPath(path, paint);
    }

    /** Ikon tombol perintah, digambar dalam kotak berjari-jari r. */
    private void icon(Canvas canvas, int command, float x, float y, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(textColor());
        switch (command) {
            case FAST:
                triangle(canvas, x - r, y - r, x, y, x - r, y + r);
                triangle(canvas, x, y - r, x + r, y, x, y + r);
                break;
            case REWIND:
                triangle(canvas, x + r, y - r, x, y, x + r, y + r);
                triangle(canvas, x, y - r, x - r, y, x, y + r);
                break;
            case SAVE:
            case LOAD:
                // panah ke wadah (simpan) atau keluar dari wadah (muat)
                canvas.drawRect(x - r, y + r * 0.65f, x + r, y + r, paint);
                canvas.drawRect(x - r * 0.22f, y - r * (command == SAVE ? 1f : 0.45f),
                        x + r * 0.22f, y + r * (command == SAVE ? -0.1f : 0.45f), paint);
                if (command == SAVE) triangle(canvas, x - r * 0.7f, y - r * 0.15f, x + r * 0.7f, y - r * 0.15f, x, y + r * 0.5f);
                else triangle(canvas, x - r * 0.7f, y - r * 0.35f, x + r * 0.7f, y - r * 0.35f, x, y - r);
                break;
            default: // menu: tiga garis
                for (int i = -1; i <= 1; ++i) {
                    canvas.drawRect(x - r, y + i * r * 0.7f - r * 0.16f, x + r, y + i * r * 0.7f + r * 0.16f, paint);
                }
        }
    }

    private void drawKey(Canvas canvas, Key k) {
        boolean down = (k.bits & pressed) != 0;
        path.reset();
        float corner = THEMES[theme] == null ? unit * 0.15f : k.area.height() / 2;
        if (THEMES[theme] != null && k.shape == ROUND) {
            path.addOval(k.area, Path.Direction.CW);
        } else {
            path.addRoundRect(k.area, corner, corner, Path.Direction.CW);
        }
        fillShape(canvas, path, k.area, down);
        if (k.shape == COMMAND) {
            icon(canvas, k.command, k.area.left + k.area.height() * 0.6f, k.area.centerY(), k.area.height() * 0.23f);
            // tulisan berada di ruang sisa di kanan ikon, dikecilkan bila tidak muat
            float start = k.area.left + k.area.height() * 1.08f;
            float end = k.area.right - k.area.height() * 0.2f;
            float size = k.area.height() * 0.4f;
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(size);
            float width = paint.measureText(k.label);
            if (width > end - start) size *= (end - start) / width;
            label(canvas, k.label, (start + end) / 2, k.area.centerY(), size);
        } else {
            float size = k.shape == ROUND ? k.area.height() * 0.42f
                    : Math.min(k.area.height() * 0.48f, k.area.width() * 0.2f);
            label(canvas, k.label, k.area.centerX(), k.area.centerY(), size);
        }
    }

    private void drawDpad(Canvas canvas) {
        float u = unit, half = 0.75f * u, reach = 2.25f * u;
        // salib sebagai satu bentuk
        path.reset();
        path.moveTo(dpadX - half, dpadY - reach);
        path.lineTo(dpadX + half, dpadY - reach);
        path.lineTo(dpadX + half, dpadY - half);
        path.lineTo(dpadX + reach, dpadY - half);
        path.lineTo(dpadX + reach, dpadY + half);
        path.lineTo(dpadX + half, dpadY + half);
        path.lineTo(dpadX + half, dpadY + reach);
        path.lineTo(dpadX - half, dpadY + reach);
        path.lineTo(dpadX - half, dpadY + half);
        path.lineTo(dpadX - reach, dpadY + half);
        path.lineTo(dpadX - reach, dpadY - half);
        path.lineTo(dpadX - half, dpadY - half);
        path.close();
        box.set(dpadX - reach, dpadY - reach, dpadX + reach, dpadY + reach);
        fillShape(canvas, path, box, false);
        // panah; yang ditekan diberi sorotan
        int[] bits = { UP, DOWN, LEFT, RIGHT };
        int[][] direction = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
        for (int i = 0; i < bits.length; ++i) {
            float dx = direction[i][0], dy = direction[i][1];
            float cx = dpadX + dx * 1.5f * u, cy = dpadY + dy * 1.5f * u;
            if ((pressed & bits[i]) != 0) {
                paint.setColor(fade(THEMES[theme] == null ? 0xFF26A69A : THEMES[theme].active));
                canvas.drawCircle(cx, cy, 0.62f * u, paint);
            }
            paint.setColor(textColor());
            float s = 0.34f * u;
            triangle(canvas, cx + dx * s, cy + dy * s,
                    cx - dx * s * 0.6f + dy * s, cy - dy * s * 0.6f + dx * s,
                    cx - dx * s * 0.6f - dy * s, cy - dy * s * 0.6f - dx * s);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        drawDpad(canvas);
        for (Key k : keys) drawKey(canvas, k);
    }

    // --- sentuhan ---

    /** Arah dari posisi jari terhadap tengah salib; sudutnya memberi arah diagonal. */
    private int dpadBits(float x, float y) {
        float dx = x - dpadX, dy = y - dpadY, limit = 2.4f * unit, dead = 0.5f * unit;
        if (Math.abs(dx) > limit || Math.abs(dy) > limit) return 0;
        int bits = 0;
        if (dx < -dead) bits |= LEFT;
        if (dx > dead) bits |= RIGHT;
        if (dy < -dead) bits |= UP;
        if (dy > dead) bits |= DOWN;
        return bits;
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
                now |= dpadBits(event.getX(i), event.getY(i));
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
