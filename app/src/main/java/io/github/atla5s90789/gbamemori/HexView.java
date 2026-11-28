package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Isi tab Memori: 8 byte per baris. Ketuk satu byte untuk mengubahnya. */
final class HexView {
    interface Listener {
        void onPick(long address);
    }

    private static final int COLUMNS = 8, ROWS = 16, BYTES = COLUMNS * ROWS;

    private final Activity activity;
    private final Ui ui;
    private final Listener listener;
    private long start = 0x02000000L;
    private LinearLayout grid;

    HexView(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        ui = new Ui(activity);
    }

    /** Menerima "02001A3C" atau "0x02001A3C"; null bila tidak sah. */
    static Long parseAddress(String text) {
        String s = text.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        if (!s.matches("[0-9a-fA-F]{1,8}")) return null;
        return Long.parseLong(s, 16);
    }

    void jumpTo(long address) {
        if (Native.read(address, 1) >= 0) start = address - address % COLUMNS;
    }

    View create() {
        LinearLayout root = ui.column();
        final EditText jump = ui.field("Alamat, contoh 02000000", "");
        LinearLayout bar = ui.line();
        bar.addView(jump, ui.weight(3));
        bar.addView(ui.button("Lompat", new Runnable() {
            public void run() {
                Long target = parseAddress(jump.getText().toString());
                if (target == null || Native.read(target, 1) < 0) {
                    ui.toast("Alamat di luar RAM");
                    return;
                }
                jumpTo(target);
                fill();
            }
        }), ui.weight(1));
        bar.addView(ui.button("▲", new Runnable() { public void run() { move(-BYTES); } }), ui.weight(1));
        bar.addView(ui.button("▼", new Runnable() { public void run() { move(BYTES); } }), ui.weight(1));
        bar.addView(ui.button("EWRAM", new Runnable() {
            public void run() { start = 0x02000000L; fill(); }
        }), ui.weight(1));
        bar.addView(ui.button("IWRAM", new Runnable() {
            public void run() { start = 0x03000000L; fill(); }
        }), ui.weight(1));
        root.addView(bar);
        grid = ui.column();
        root.addView(ui.scroll(grid), ui.fill());
        fill();
        return root;
    }

    private void move(int delta) {
        if (Native.read(start + delta, 1) < 0) {
            ui.toast("Sudah di ujung area memori");
            return;
        }
        start += delta;
        fill();
    }

    void fill() {
        if (grid == null) return;
        grid.removeAllViews();
        for (int r = 0; r < ROWS; ++r) {
            long base = start + (long) r * COLUMNS;
            LinearLayout line = ui.line();
            if (r % 2 == 1) line.setBackgroundColor(Ui.BAR);
            TextView head = cell(String.format(Locale.US, "%08X", base));
            head.setTextColor(Ui.ACCENT);
            line.addView(head, ui.weight(2.4f));
            for (int c = 0; c < COLUMNS; ++c) {
                final long address = base + c;
                long value = Native.read(address, 1);
                TextView t = cell(value < 0 ? "--" : String.format(Locale.US, "%02X", value));
                if (value == 0) t.setTextColor(Ui.DIM);
                if (value >= 0) {
                    t.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { listener.onPick(address); }
                    });
                }
                line.addView(t, ui.weight(1));
            }
            grid.addView(line);
        }
    }

    private TextView cell(String value) {
        TextView t = ui.text(value);
        t.setTypeface(Typeface.MONOSPACE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, ui.dp(7), 0, ui.dp(7));
        return t;
    }
}
