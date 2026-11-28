package io.github.atla5s90789.gbamemori;

import android.widget.EditText;
import android.widget.LinearLayout;

/** Keypad angka di dalam dialog, pengganti keyboard HP untuk kolom angka. */
final class NumberPad {
    private static final String DEL = "⌫", CLEAR = "Hapus";

    private EditText target;
    final LinearLayout view;

    NumberPad(final Ui ui) {
        view = ui.column();
        String[][] keys = {
            { "7", "8", "9", "A", "B" },
            { "4", "5", "6", "C", "D" },
            { "1", "2", "3", "E", "F" },
            { "0", "x", "-", ",", "?" },
            { DEL, CLEAR },
        };
        for (String[] line : keys) {
            android.view.View[] buttons = new android.view.View[line.length];
            for (int i = 0; i < line.length; ++i) {
                final String key = line[i];
                buttons[i] = ui.button(key, new Runnable() {
                    public void run() { press(key); }
                });
            }
            view.addView(ui.row(buttons));
        }
    }

    /** Kolom yang memakai keypad ini; kolom yang disentuh menjadi tujuan ketikan. */
    void bind(final EditText field) {
        field.setShowSoftInputOnFocus(false);
        field.setOnFocusChangeListener(new android.view.View.OnFocusChangeListener() {
            @Override public void onFocusChange(android.view.View v, boolean focused) {
                if (focused) target = field;
            }
        });
        if (target == null) {
            target = field;
            field.requestFocus();
            field.selectAll(); // ketikan pertama mengganti nilai lama
        }
    }

    private void press(String key) {
        if (target == null) return;
        int a = Math.max(0, Math.min(target.getSelectionStart(), target.getSelectionEnd()));
        int b = Math.max(0, Math.max(target.getSelectionStart(), target.getSelectionEnd()));
        if (key.equals(CLEAR)) {
            target.setText("");
        } else if (key.equals(DEL)) {
            if (a == b && a > 0) --a;
            target.getText().delete(a, b);
        } else {
            target.getText().replace(a, b, key);
        }
    }
}
