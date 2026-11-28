package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Dialog pencarian memori. Game dijeda selama dialog terbuka. */
final class SearchPanel {
    private static final int SHOWN = 50;
    private static final int[] WIDTHS = { 1, 2, 4 };
    // sama dengan MemSearch::Filter
    private static final int EQUAL = 0, CHANGED = 1, UNCHANGED = 2, INCREASED = 3, DECREASED = 4;

    private final Activity activity;
    private final SharedPreferences saved; // alamat tersimpan per game: "alamat" -> lebar
    private final Map<Long, Long> locked = new HashMap<>(); // kunci aktif selama game berjalan
    private int widthChoice = 1;
    private String lastValue = "";

    private Spinner width;
    private EditText input;
    private LinearLayout results;
    private TextView status;

    SearchPanel(Activity activity, String romName) {
        this.activity = activity;
        saved = activity.getSharedPreferences("addresses:" + romName, Context.MODE_PRIVATE);
    }

    void show(final Runnable onClose) {
        LinearLayout root = column();
        width = new Spinner(activity);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_dropdown_item,
                new String[] { "8 bit (0-255)", "16 bit (0-65535)", "32 bit" });
        width.setAdapter(adapter);
        width.setSelection(widthChoice);
        root.addView(width);

        input = numberField("Angka, contoh 100 atau 0x64");
        input.setText(lastValue);
        root.addView(input);

        root.addView(row(
                button("Cari angka (baru)", new Runnable() { public void run() { start(true); } }),
                button("Nilai tak diketahui (baru)", new Runnable() { public void run() { start(false); } })));
        TextView label = new TextView(activity);
        label.setText("Saring hasil, dibandingkan dengan saringan sebelumnya:");
        root.addView(label);
        root.addView(row(
                filterButton("= Angka", EQUAL), filterButton("Berubah", CHANGED),
                filterButton("Tetap", UNCHANGED)));
        root.addView(row(filterButton("Naik", INCREASED), filterButton("Turun", DECREASED),
                button("Daftar tersimpan", new Runnable() { public void run() { showSaved(); } })));

        status = new TextView(activity);
        root.addView(status);
        results = column();
        root.addView(results);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(root);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Pencarian memori")
                .setView(scroll)
                .setPositiveButton("Kembali ke game", null)
                .create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                widthChoice = width.getSelectedItemPosition();
                lastValue = input.getText().toString();
                onClose.run();
            }
        });
        dialog.show();
        showResults();
    }

    private void start(boolean known) {
        int bytes = WIDTHS[width.getSelectedItemPosition()];
        long value = 0;
        if (known) {
            value = parse(input, bytes);
            if (value < 0) return;
        }
        Native.searchStart(bytes, known, value);
        showResults();
    }

    private void filter(int op) {
        int bytes = Native.searchWidth();
        if (bytes == 0) {
            toast("Mulai pencarian baru dulu");
            return;
        }
        long value = 0;
        if (op == EQUAL) {
            value = parse(input, bytes);
            if (value < 0) return;
        }
        Native.searchFilter(op, value);
        showResults();
    }

    private void showResults() {
        results.removeAllViews();
        final int bytes = Native.searchWidth();
        if (bytes == 0) {
            status.setText("Belum ada pencarian.");
            return;
        }
        int count = Native.searchCount();
        status.setText(String.format(Locale.US, "%d hasil (%d bit)%s", count, bytes * 8,
                count > SHOWN ? ". Saring lagi; ditampilkan " + SHOWN + " pertama." : ""));
        for (final long address : Native.searchResults(SHOWN)) {
            results.addView(entry(address, bytes, new Runnable() {
                public void run() { showResults(); }
            }));
        }
    }

    private void showSaved() {
        final LinearLayout list = column();
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(list);
        final Runnable[] fill = new Runnable[1];
        fill[0] = new Runnable() {
            public void run() {
                list.removeAllViews();
                Map<String, ?> all = new TreeMap<>(saved.getAll());
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    list.addView(entry(Long.parseLong(e.getKey()), (Integer) e.getValue(), fill[0]));
                }
                if (all.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText("Belum ada alamat tersimpan untuk game ini.");
                    list.addView(empty);
                }
            }
        };
        fill[0].run();
        new AlertDialog.Builder(activity).setTitle("Daftar tersimpan").setView(scroll)
                .setPositiveButton("Tutup", null).show();
    }

    private Button entry(final long address, final int bytes, final Runnable changed) {
        long now = Native.read(address, bytes);
        String text = String.format(Locale.US, "0x%08X  =  %s  (%d bit)%s", address,
                now < 0 ? "?" : Long.toString(now), bytes * 8,
                locked.containsKey(address) ? "  [TERKUNCI]" : "");
        Button b = button(text, new Runnable() {
            public void run() { edit(address, bytes, changed); }
        });
        b.setAllCaps(false);
        return b;
    }

    private void edit(final long address, final int bytes, final Runnable changed) {
        LinearLayout root = column();
        final EditText field = numberField("Nilai baru");
        long now = Native.read(address, bytes);
        if (now >= 0) field.setText(Long.toString(now));
        root.addView(field);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(String.format(Locale.US, "0x%08X", address))
                .setView(root)
                .setNegativeButton("Tutup", null)
                .create();
        root.addView(row(
                button("Ubah", new Runnable() { public void run() {
                    long v = parse(field, bytes);
                    if (v < 0) return;
                    unlock(address);
                    Native.write(address, bytes, v);
                    dialog.dismiss();
                    changed.run();
                } }),
                button("Kunci", new Runnable() { public void run() {
                    long v = parse(field, bytes);
                    if (v < 0) return;
                    if (Native.freeze(address, bytes, v)) locked.put(address, v);
                    dialog.dismiss();
                    changed.run();
                } }),
                button("Lepas kunci", new Runnable() { public void run() {
                    unlock(address);
                    dialog.dismiss();
                    changed.run();
                } })));
        final String key = Long.toString(address);
        final boolean stored = saved.contains(key);
        root.addView(button(stored ? "Hapus dari daftar" : "Simpan ke daftar", new Runnable() {
            public void run() {
                if (stored) saved.edit().remove(key).apply();
                else saved.edit().putInt(key, bytes).apply();
                dialog.dismiss();
                changed.run();
            }
        }));
        dialog.show();
    }

    private void unlock(long address) {
        Native.unfreeze(address);
        locked.remove(address);
    }

    /** Mengembalikan -1 kalau input tidak sah. */
    private long parse(EditText field, int bytes) {
        String text = field.getText().toString().trim();
        try {
            long v = text.startsWith("0x") || text.startsWith("0X")
                    ? Long.parseLong(text.substring(2), 16) : Long.parseLong(text);
            if (v >= 0 && v < (1L << (8 * bytes))) return v;
            toast("Angka di luar rentang " + (bytes * 8) + " bit");
        } catch (NumberFormatException e) {
            toast("Isi angka dulu");
        }
        return -1;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (6 * activity.getResources().getDisplayMetrics().density);
        l.setPadding(pad, 0, pad, 0);
        return l;
    }

    private LinearLayout row(View... views) {
        LinearLayout l = new LinearLayout(activity);
        for (View v : views) {
            l.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        return l;
    }

    private EditText numberField(String hint) {
        EditText e = new EditText(activity);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        // keyboard layar penuh di mode landscape menutupi dialog
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        return e;
    }

    private Button filterButton(String text, final int op) {
        return button(text, new Runnable() { public void run() { filter(op); } });
    }

    private Button button(String text, final Runnable action) {
        Button b = new Button(activity);
        b.setText(text);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }

    private void toast(String text) {
        Toast.makeText(activity, text, Toast.LENGTH_SHORT).show();
    }
}
