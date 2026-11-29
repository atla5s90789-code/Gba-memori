package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.graphics.Bitmap;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    private static final int ROUND = 0, PILL = 1, COMMAND = 2, CROSS = 3;
    static final String DPAD = "ARAH";
    // semua tombol yang bisa diatur; juga nama tempat skin
    static final String[] IDS = { DPAD, "A", "B", "L", "R", "SELECT", "START", "TURBO_A", "TURBO_B",
            "CEPAT", "REWIND", "SIMPAN", "MUAT", "MENU" };

    interface EditListener {
        /** Tombol dipilih, atau selesai digeser. */
        void onEdit(String id, boolean moved);
    }

    private static final class Key {
        final String label;
        final int bits, command, shape;
        final RectF area = new RectF();
        String id;
        boolean hidden;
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
    private float unit;
    private Key dpad;
    private PadLayout layout = new PadLayout();
    private final Map<String, Bitmap> skins = new HashMap<>(), downSkins = new HashMap<>();
    private final Paint skinPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF skinArea = new RectF();
    private EditListener editor;
    private String chosen;
    private float grabX, grabY;
    private boolean moved;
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
        // tombol arah: satu salib selebar 4,5 satuan
        dpad = new Key("", 0, 0, CROSS);
        place(dpad, DPAD, 0.2f * u, h - 4.9f * u, 4.5f * u, 4.5f * u, w, h);
        add("A", "A", A, ROUND, w - 1.9f * u, h - 4.1f * u, 1.7f * u, 1.7f * u, w, h);
        add("B", "B", B, ROUND, w - 3.8f * u, h - 2.7f * u, 1.7f * u, 1.7f * u, w, h);
        if (turbo) {
            add("TURBO_A", "A»", TURBO_A, ROUND, w - 1.65f * u, h - 5.45f * u, 1.2f * u, 1.2f * u, w, h);
            add("TURBO_B", "B»", TURBO_B, ROUND, w - 3.55f * u, h - 4.15f * u, 1.2f * u, 1.2f * u, w, h);
        }
        add("L", "L", L, PILL, 0.2f * u, h - 6.8f * u, 2.4f * u, 1.2f * u, w, h);
        add("R", "R", R, PILL, w - 2.6f * u, h - 6.8f * u, 2.4f * u, 1.2f * u, w, h);
        add("SELECT", "SELECT", SELECT, PILL, w / 2f - 2.5f * u, h - 1.0f * u, 2.3f * u, 0.8f * u, w, h);
        add("START", "START", START, PILL, w / 2f + 0.2f * u, h - 1.0f * u, 2.3f * u, 0.8f * u, w, h);
        // baris teratas kiri dibiarkan untuk ikon melayang; semua berakhir di atas tombol L dan R
        command("CEPAT", FAST, 0.2f * u, 1.35f * u, 2.4f * u, 0.85f * u, w, h);
        command("REWIND", REWIND, 0.2f * u, 2.28f * u, 2.4f * u, 0.85f * u, w, h);
        command("SIMPAN", SAVE, w - 2.6f * u, 0.15f * u, 2.4f * u, 0.9f * u, w, h);
        command("MUAT", LOAD, w - 2.6f * u, 1.18f * u, 2.4f * u, 0.9f * u, w, h);
        command("MENU", MENU, w - 2.6f * u, 2.21f * u, 2.4f * u, 0.9f * u, w, h);
    }

    /** Menaruh tombol di posisi bawaan (x, y, bw, bh) yang diubah oleh pengaturan pengguna. */
    private void place(Key k, String id, float x, float y, float bw, float bh, int w, int h) {
        k.id = id;
        float cx = x + bw / 2, cy = y + bh / 2;
        PadLayout.Spot spot = layout.find(id);
        if (spot != null) {
            bw *= spot.scale;
            bh *= spot.scale;
            if (spot.x >= 0 && spot.y >= 0) {
                cx = spot.x * w;
                cy = spot.y * h;
            }
            // MENU tidak boleh disembunyikan agar menu tetap bisa dibuka
            k.hidden = spot.hidden && !id.equals("MENU");
            // tetap di dalam layar
            cx = Math.max(bw / 2, Math.min(w - bw / 2, cx));
            cy = Math.max(bh / 2, Math.min(h - bh / 2, cy));
        }
        k.area.set(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2);
    }

    private void add(String id, String label, int bits, int shape, float x, float y, float bw, float bh,
                     int w, int h) {
        Key k = new Key(label, bits, 0, shape);
        place(k, id, x, y, bw, bh, w, h);
        keys.add(k);
    }

    private void command(String label, int command, float x, float y, float bw, float bh, int w, int h) {
        Key k = new Key(label, 0, command, COMMAND);
        place(k, label, x, y, bw, bh, w, h);
        keys.add(k);
    }

    // --- pengaturan tata letak dan skin ---

    void setPadLayout(PadLayout newLayout) {
        layout = newLayout;
        refreshLayout();
    }

    void refreshLayout() {
        if (getWidth() > 0) layoutKeys(getWidth(), getHeight());
        invalidate();
    }

    /** Gambar pengganti tombol; down boleh null. */
    void setSkin(String id, Bitmap normal, Bitmap down) {
        if (normal == null) skins.remove(id);
        else skins.put(id, normal);
        if (down == null) downSkins.remove(id);
        else downSkins.put(id, down);
        invalidate();
    }

    /** Mode editor: sentuhan menggeser tombol dan tidak menekan apa pun. */
    void setEditor(EditListener listener) {
        editor = listener;
    }

    void choose(String id) {
        chosen = id;
        invalidate();
    }

    /** Skin digambar utuh di dalam daerah tombol dengan rasio asli. */
    private boolean drawSkin(Canvas canvas, Key k, boolean down) {
        Bitmap image = down && downSkins.containsKey(k.id) ? downSkins.get(k.id) : skins.get(k.id);
        if (image == null) return false;
        float scale = Math.min(k.area.width() / image.getWidth(), k.area.height() / image.getHeight());
        // tanpa gambar "ditekan", tombol mengecil sedikit saat ditekan
        if (down && !downSkins.containsKey(k.id)) scale *= 0.9f;
        float w = image.getWidth() * scale, h = image.getHeight() * scale;
        skinArea.set(k.area.centerX() - w / 2, k.area.centerY() - h / 2,
                k.area.centerX() + w / 2, k.area.centerY() + h / 2);
        skinPaint.setAlpha(Math.round(255 * (down ? 1 : opacity)));
        canvas.drawBitmap(image, null, skinArea, skinPaint);
        return true;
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
        float u = dpad.area.width() / 4.5f, half = 0.75f * u, reach = 2.25f * u;
        float dpadX = dpad.area.centerX(), dpadY = dpad.area.centerY();
        if (!drawSkin(canvas, dpad, false)) drawCross(canvas, u, half, reach, dpadX, dpadY);
        drawArrows(canvas, u, dpadX, dpadY, !skins.containsKey(DPAD));
    }

    private void drawCross(Canvas canvas, float u, float half, float reach, float dpadX, float dpadY) {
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
    }

    /** Panah (kecuali pada skin) dan sorotan arah yang ditekan. */
    private void drawArrows(Canvas canvas, float u, float dpadX, float dpadY, boolean arrows) {
        int[] bits = { UP, DOWN, LEFT, RIGHT };
        int[][] direction = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };
        for (int i = 0; i < bits.length; ++i) {
            float dx = direction[i][0], dy = direction[i][1];
            float cx = dpadX + dx * 1.5f * u, cy = dpadY + dy * 1.5f * u;
            if ((pressed & bits[i]) != 0) {
                paint.setColor(fade(THEMES[theme] == null ? 0xFF26A69A : THEMES[theme].active));
                canvas.drawCircle(cx, cy, 0.62f * u, paint);
            }
            if (!arrows) continue;
            paint.setColor(textColor());
            float s = 0.34f * u;
            triangle(canvas, cx + dx * s, cy + dy * s,
                    cx - dx * s * 0.6f + dy * s, cy - dy * s * 0.6f + dx * s,
                    cx - dx * s * 0.6f - dy * s, cy - dy * s * 0.6f - dx * s);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (dpad == null) return;
        drawItem(canvas, dpad);
        for (Key k : keys) drawItem(canvas, k);
    }

    private void drawItem(Canvas canvas, Key k) {
        if (k.hidden && editor == null) return;
        float keep = opacity;
        if (k.hidden) opacity = 0.18f; // di editor tetap terlihat samar agar bisa dipilih
        if (k == dpad) drawDpad(canvas);
        else if (!drawSkin(canvas, k, (k.bits & pressed) != 0)) drawKey(canvas, k);
        opacity = keep;
        if (editor != null && k.id.equals(chosen)) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(4, unit * 0.09f));
            paint.setColor(0xFFFFD54F);
            canvas.drawRect(k.area, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    // --- sentuhan ---

    /** Arah dari posisi jari terhadap tengah salib; sudutnya memberi arah diagonal. */
    private int dpadBits(float x, float y) {
        if (dpad == null || dpad.hidden) return 0;
        float u = dpad.area.width() / 4.5f;
        float dx = x - dpad.area.centerX(), dy = y - dpad.area.centerY(), limit = 2.4f * u, dead = 0.5f * u;
        if (Math.abs(dx) > limit || Math.abs(dy) > limit) return 0;
        int bits = 0;
        if (dx < -dead) bits |= LEFT;
        if (dx > dead) bits |= RIGHT;
        if (dy < -dead) bits |= UP;
        if (dy > dead) bits |= DOWN;
        return bits;
    }

    private boolean editTouch(MotionEvent event) {
        float x = event.getX(0), y = event.getY(0);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                // yang digambar paling atas diperiksa lebih dulu
                Key hit = dpad != null && dpad.area.contains(x, y) ? dpad : null;
                for (Key k : keys) {
                    if (k.area.contains(x, y)) hit = k;
                }
                moved = false;
                if (hit == null) {
                    chosen = null;
                } else {
                    chosen = hit.id;
                    grabX = hit.area.centerX() - x;
                    grabY = hit.area.centerY() - y;
                }
                editor.onEdit(chosen, false);
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                Key k = chosen == null ? null : key(chosen);
                if (k == null) break;
                float cx = x + grabX, cy = y + grabY;
                // geseran kecil diabaikan agar ketukan tidak memindahkan tombol
                if (!moved && Math.hypot(cx - k.area.centerX(), cy - k.area.centerY()) < unit * 0.15f) break;
                moved = true;
                float halfW = k.area.width() / 2, halfH = k.area.height() / 2;
                PadLayout.Spot spot = layout.edit(chosen);
                spot.x = Math.max(halfW, Math.min(getWidth() - halfW, cx)) / getWidth();
                spot.y = Math.max(halfH, Math.min(getHeight() - halfH, cy)) / getHeight();
                layoutKeys(getWidth(), getHeight());
                break;
            }
            case MotionEvent.ACTION_UP:
                if (moved) editor.onEdit(chosen, true);
                break;
        }
        invalidate();
        return true;
    }

    private Key key(String id) {
        if (id.equals(DPAD)) return dpad;
        for (Key k : keys) {
            if (k.id.equals(id)) return k;
        }
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (editor != null) return editTouch(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int i = event.getActionIndex();
            for (Key k : keys) {
                if (k.command != 0 && !k.hidden && k.area.contains(event.getX(i), event.getY(i))) {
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
                    if (!k.hidden && k.area.contains(event.getX(i), event.getY(i))) now |= k.bits;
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
