package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Penampil memori 8 kolom x 8 baris. Ketuk satu byte untuk mengubahnya. */
final class HexView {
    interface Listener {
        void onPick(long address, Runnable changed);
        void onClose(long address);
    }

    private static final int COLUMNS = 8, ROWS = 8, BYTES = COLUMNS * ROWS;

    private final Activity activity;
    private final Ui ui;
    private final Listener listener;
    private long start;
    private LinearLayout grid;
    private EditText jump;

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

    void show(long address) {
        start = address - address % COLUMNS;
        if (Native.read(start, 1) < 0) start = 0x02000000L;
        LinearLayout root = ui.column();
        jump = ui.field("Alamat", "");
        root.addView(ui.row(jump, ui.button("Lompat", new Runnable() {
            public void run() {
                Long target = parseAddress(jump.getText().toString());
                if (target == null || Native.read(target, 1) < 0) {
                    ui.toast("Alamat di luar RAM");
                    return;
                }
                start = target - target % COLUMNS;
                fill();
            }
        })));
        root.addView(ui.row(
                ui.button("▲ Sebelumnya", new Runnable() { public void run() { move(-BYTES); } }),
                ui.button("Berikutnya ▼", new Runnable() { public void run() { move(BYTES); } })));
        grid = ui.column();
        root.addView(grid);
        fill();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Penampil hex")
                .setView(ui.scroll(root)).setPositiveButton("Tutup", null).create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { listener.onClose(start); }
        });
        dialog.show();
    }

    private void move(int delta) {
        if (Native.read(start + delta, 1) < 0) {
            ui.toast("Sudah di ujung area memori");
            return;
        }
        start += delta;
        fill();
    }

    private void fill() {
        grid.removeAllViews();
        for (int r = 0; r < ROWS; ++r) {
            long base = start + (long) r * COLUMNS;
            LinearLayout line = new LinearLayout(activity);
            line.addView(cell(String.format(Locale.US, "%08X", base)),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2.4f));
            for (int c = 0; c < COLUMNS; ++c) {
                final long address = base + c;
                long value = Native.read(address, 1);
                TextView t = cell(value < 0 ? "--" : String.format(Locale.US, "%02X", value));
                if (value >= 0) {
                    t.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            listener.onPick(address, new Runnable() {
                                public void run() { fill(); }
                            });
                        }
                    });
                }
                line.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            }
            grid.addView(line);
        }
    }

    private TextView cell(String value) {
        TextView t = ui.text(value);
        t.setTypeface(Typeface.MONOSPACE);
        t.setGravity(Gravity.CENTER);
        int pad = (int) (7 * activity.getResources().getDisplayMetrics().density);
        t.setPadding(0, pad, 0, pad);
        return t;
    }
}
