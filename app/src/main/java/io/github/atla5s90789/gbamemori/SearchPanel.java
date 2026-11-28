package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Dialog pencarian memori. Game dijeda selama dialog terbuka. */
final class SearchPanel {
    private static final int PAGE = 50;
    private static final int MAX_BULK = 100; // sama dengan MemSearch::MAX_BULK
    private static final int[] WIDTHS = { 1, 2, 4 };
    private static final int[] REGIONS = { 3, 1, 2 };
    // sama dengan MemSearch::Filter
    private static final int UNKNOWN = -1, EQUAL = 0, CHANGED = 1, UNCHANGED = 2, INCREASED = 3,
            DECREASED = 4, NOT_EQUAL = 5, GREATER = 6, LESS = 7, BETWEEN = 8,
            INCREASED_BY = 9, DECREASED_BY = 10;

    private final Activity activity;
    private final Ui ui;
    private final SharedPreferences saved;  // alamat -> lebar (format versi 0.1)
    private final SharedPreferences names;  // alamat -> nama
    private final SharedPreferences marks;  // alamat -> bertanda
    private final Set<Long> locked = new HashSet<>(); // kunci aktif selama game berjalan

    // pilihan yang diingat selama game berjalan
    private int widthChoice = 1, regionChoice = 0, page = 0;
    private boolean signedChoice, vsFirstChoice;
    private String valueText = "", secondText = "";
    private long hexAddress = 0x02000000L;

    private Spinner width, region;
    private CheckBox signed, vsFirst;
    private EditText value, second;
    private LinearLayout results;
    private TextView status;

    SearchPanel(Activity activity, String romName) {
        this.activity = activity;
        ui = new Ui(activity);
        saved = activity.getSharedPreferences("addresses:" + romName, Context.MODE_PRIVATE);
        names = activity.getSharedPreferences("names:" + romName, Context.MODE_PRIVATE);
        marks = activity.getSharedPreferences("signed:" + romName, Context.MODE_PRIVATE);
    }

    void show(final Runnable onClose) {
        LinearLayout root = ui.column();
        width = ui.spinner(widthChoice, "8 bit", "16 bit", "32 bit");
        region = ui.spinner(regionChoice, "Semua RAM", "EWRAM saja", "IWRAM saja");
        signed = new CheckBox(activity);
        signed.setText("Bertanda (+/-)");
        signed.setChecked(signedChoice);
        root.addView(ui.row(width, region, signed));

        value = ui.field("Angka, contoh 100, 0x64, atau urutan 100,?,50", valueText);
        second = ui.field("Angka kedua (untuk rentang)", secondText);
        root.addView(value);
        root.addView(second);

        root.addView(ui.text("Pencarian BARU:"));
        root.addView(ui.row(
                startButton("= Angka", EQUAL), startButton("≠ Angka", NOT_EQUAL),
                startButton("> Angka", GREATER)));
        root.addView(ui.row(
                startButton("< Angka", LESS), startButton("Rentang", BETWEEN),
                startButton("Tak diketahui", UNKNOWN)));
        root.addView(ui.button("Cari urutan nilai (pisahkan koma, ? = bebas)", new Runnable() {
            public void run() { startSequence(); }
        }));

        root.addView(ui.text("SARING hasil:"));
        root.addView(ui.row(
                filterButton("= Angka", EQUAL), filterButton("≠ Angka", NOT_EQUAL),
                filterButton("> Angka", GREATER)));
        root.addView(ui.row(
                filterButton("< Angka", LESS), filterButton("Rentang", BETWEEN),
                filterButton("Naik sebesar", INCREASED_BY)));
        root.addView(ui.row(
                filterButton("Turun sebesar", DECREASED_BY), filterButton("Naik", INCREASED),
                filterButton("Turun", DECREASED)));
        vsFirst = new CheckBox(activity);
        vsFirst.setText("Bandingkan dengan nilai AWAL (untuk naik, turun, berubah, tetap)");
        vsFirst.setChecked(vsFirstChoice);
        root.addView(ui.row(
                filterButton("Berubah", CHANGED), filterButton("Tetap", UNCHANGED),
                ui.button("Urungkan", new Runnable() { public void run() { undo(); } })));
        root.addView(vsFirst);

        root.addView(ui.row(
                ui.button("Daftar tersimpan", new Runnable() { public void run() { showSaved(); } }),
                ui.button("Penampil hex", new Runnable() { public void run() { openHex(hexAddress); } }),
                ui.button("Tambah alamat", new Runnable() { public void run() { addManual(); } })));

        status = ui.text("");
        root.addView(status);
        results = ui.column();
        root.addView(results);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Pencarian memori")
                .setView(ui.scroll(root))
                .setPositiveButton("Kembali ke game", null)
                .create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                widthChoice = width.getSelectedItemPosition();
                regionChoice = region.getSelectedItemPosition();
                signedChoice = signed.isChecked();
                vsFirstChoice = vsFirst.isChecked();
                valueText = value.getText().toString();
                secondText = second.getText().toString();
                onClose.run();
            }
        });
        dialog.show();
        showResults();
    }

    // --- pencarian ---

    private Button startButton(String label, final int op) {
        return ui.button(label, new Runnable() { public void run() { start(op); } });
    }

    private Button filterButton(String label, final int op) {
        return ui.button(label, new Runnable() { public void run() { filter(op); } });
    }

    private static boolean needsValue(int op) {
        return op == EQUAL || op >= NOT_EQUAL;
    }

    /** Mengisi {a, b}; mengembalikan null bila input tidak sah. */
    private long[] operands(int op, int bytes, boolean isSigned) {
        long[] out = { 0, 0 };
        if (!needsValue(op)) return out;
        // selisih "naik/turun sebesar" selalu positif dan boleh selebar rentang penuh
        boolean difference = op == INCREASED_BY || op == DECREASED_BY;
        Long a = parse(value, bytes, isSigned && !difference);
        if (a == null) return null;
        out[0] = a;
        if (op == BETWEEN) {
            Long b = parse(second, bytes, isSigned);
            if (b == null) return null;
            out[1] = b;
        }
        return out;
    }

    private void start(int op) {
        int bytes = WIDTHS[width.getSelectedItemPosition()];
        long[] v = operands(op, bytes, signed.isChecked());
        if (v == null) return;
        Native.searchStart(bytes, signed.isChecked(), REGIONS[region.getSelectedItemPosition()], op, v[0], v[1]);
        page = 0;
        showResults();
    }

    private void startSequence() {
        int bytes = WIDTHS[width.getSelectedItemPosition()];
        String[] parts = value.getText().toString().split(",", -1);
        if (parts.length < 2 || parts.length > 16) {
            ui.toast("Isi 2 sampai 16 nilai, contoh 100,?,50");
            return;
        }
        boolean[] any = new boolean[parts.length];
        long[] numbers = new long[parts.length];
        boolean hasNumber = false;
        try {
            for (int i = 0; i < parts.length; ++i) {
                any[i] = parts[i].trim().equals("?");
                if (!any[i]) {
                    numbers[i] = Values.parse(parts[i], bytes, signed.isChecked());
                    hasNumber = true;
                }
            }
        } catch (NumberFormatException e) {
            ui.toast("Ada nilai yang tidak sah atau di luar rentang");
            return;
        }
        if (!hasNumber) {
            ui.toast("Minimal satu nilai harus berupa angka");
            return;
        }
        Native.searchSequence(bytes, signed.isChecked(), REGIONS[region.getSelectedItemPosition()], any, numbers);
        page = 0;
        showResults();
    }

    private void filter(int op) {
        // saringan memakai lebar dan tanda dari pencarian yang sedang berjalan
        int bytes = Native.searchWidth();
        if (bytes == 0) {
            ui.toast("Mulai pencarian baru dulu");
            return;
        }
        long[] v = operands(op, bytes, Native.searchSigned());
        if (v == null) return;
        Native.searchFilter(op, v[0], v[1], vsFirst.isChecked());
        page = 0;
        showResults();
    }

    private void undo() {
        if (!Native.searchUndo()) ui.toast("Tidak ada saringan yang bisa diurungkan");
        page = 0;
        showResults();
    }

    // --- hasil ---

    private final Runnable refresh = new Runnable() {
        public void run() { showResults(); }
    };

    private void showResults() {
        results.removeAllViews();
        final int bytes = Native.searchWidth();
        if (bytes == 0) {
            status.setText("Belum ada pencarian.");
            return;
        }
        final boolean isSigned = Native.searchSigned();
        final int count = Native.searchCount();
        final int pages = Math.max(1, (count + PAGE - 1) / PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        status.setText(String.format(Locale.US, "%d hasil (%d bit%s), halaman %d/%d. Bisa diurungkan: %d",
                count, bytes * 8, isSigned ? ", bertanda" : "", page + 1, pages, Native.searchUndoDepth()));

        if (count > 0 && count <= MAX_BULK) {
            results.addView(ui.button("Ubah / kunci SEMUA " + count + " hasil", new Runnable() {
                public void run() { editAll(bytes, isSigned); }
            }));
        }
        long[] data = Native.searchResults(page * PAGE, PAGE);
        for (int i = 0; i + 3 < data.length; i += 4) {
            String label = String.format(Locale.US, "%s = %d   (sebelum %d, awal %d)",
                    Values.address(data[i]), data[i + 1], data[i + 2], data[i + 3]);
            results.addView(entry(label, data[i], bytes, isSigned, refresh));
        }
        if (pages > 1) {
            results.addView(ui.row(
                    ui.button("◀ Sebelumnya", new Runnable() {
                        public void run() { --page; showResults(); }
                    }),
                    ui.button("Berikutnya ▶", new Runnable() {
                        public void run() { ++page; showResults(); }
                    })));
        }
    }

    private Button entry(String label, final long address, final int bytes, final boolean isSigned,
                         final Runnable changed) {
        String name = names.getString(Long.toString(address), "");
        if (!name.isEmpty()) label = name + ":  " + label;
        if (locked.contains(address)) label += "  [TERKUNCI]";
        return ui.button(label, new Runnable() {
            public void run() { edit(address, bytes, isSigned, changed); }
        });
    }

    private void editAll(final int bytes, final boolean isSigned) {
        LinearLayout root = ui.column();
        final EditText field = ui.field("Nilai baru untuk semua hasil", "");
        root.addView(field);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Semua hasil")
                .setView(root)
                .setNegativeButton("Tutup", null)
                .create();
        root.addView(ui.row(
                ui.button("Ubah semua", new Runnable() { public void run() {
                    Long v = parse(field, bytes, isSigned);
                    if (v == null) return;
                    bulk(v, false);
                    dialog.dismiss();
                } }),
                ui.button("Kunci semua", new Runnable() { public void run() {
                    Long v = parse(field, bytes, isSigned);
                    if (v == null) return;
                    bulk(v, true);
                    dialog.dismiss();
                } }),
                ui.button("Lepas semua kunci", new Runnable() { public void run() {
                    for (long address : locked) Native.unfreeze(address);
                    locked.clear();
                    dialog.dismiss();
                    showResults();
                } })));
        dialog.show();
    }

    private void bulk(long newValue, boolean lock) {
        long[] data = Native.searchResults(0, MAX_BULK);
        int done = Native.writeAll(newValue, lock);
        for (int i = 0; i + 3 < data.length; i += 4) {
            if (lock) locked.add(data[i]);
            else locked.remove(data[i]);
        }
        ui.toast(done + " alamat " + (lock ? "dikunci" : "diubah"));
        showResults();
    }

    // --- satu alamat ---

    private void edit(final long address, final int bytes, final boolean isSigned, final Runnable changed) {
        final String key = Long.toString(address);
        LinearLayout root = ui.column();
        long raw = Native.read(address, bytes);
        final EditText field = ui.field("Nilai",
                raw < 0 ? "" : Long.toString(Values.show(raw, bytes, isSigned)));
        final EditText name = ui.field("Nama (opsional), contoh HP", names.getString(key, ""));
        root.addView(field);
        root.addView(name);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(Values.address(address) + "  (" + bytes * 8 + " bit)")
                .setView(ui.scroll(root))
                .setNegativeButton("Tutup", null)
                .create();
        root.addView(ui.row(
                ui.button("Ubah", new Runnable() { public void run() {
                    Long v = parse(field, bytes, isSigned);
                    if (v == null) return;
                    unlock(address);
                    Native.write(address, bytes, v);
                    dialog.dismiss();
                    changed.run();
                } }),
                ui.button("Kunci", new Runnable() { public void run() {
                    Long v = parse(field, bytes, isSigned);
                    if (v == null) return;
                    if (Native.freeze(address, bytes, v)) locked.add(address);
                    dialog.dismiss();
                    changed.run();
                } }),
                ui.button("Lepas kunci", new Runnable() { public void run() {
                    unlock(address);
                    dialog.dismiss();
                    changed.run();
                } })));
        root.addView(ui.row(
                ui.button("Simpan ke daftar", new Runnable() { public void run() {
                    saved.edit().putInt(key, bytes).apply();
                    marks.edit().putBoolean(key, isSigned).apply();
                    names.edit().putString(key, name.getText().toString().trim()).apply();
                    dialog.dismiss();
                    changed.run();
                } }),
                ui.button("Hapus dari daftar", new Runnable() { public void run() {
                    saved.edit().remove(key).apply();
                    marks.edit().remove(key).apply();
                    names.edit().remove(key).apply();
                    dialog.dismiss();
                    changed.run();
                } }),
                ui.button("Lihat hex", new Runnable() { public void run() {
                    dialog.dismiss();
                    openHex(address);
                } })));
        dialog.show();
    }

    private void unlock(long address) {
        Native.unfreeze(address);
        locked.remove(address);
    }

    private void showSaved() {
        final LinearLayout list = ui.column();
        final Runnable[] fill = new Runnable[1];
        fill[0] = new Runnable() {
            public void run() {
                list.removeAllViews();
                Map<String, ?> all = new TreeMap<>(saved.getAll());
                for (Map.Entry<String, ?> e : all.entrySet()) {
                    long address = Long.parseLong(e.getKey());
                    int bytes = (Integer) e.getValue();
                    boolean isSigned = marks.getBoolean(e.getKey(), false);
                    long raw = Native.read(address, bytes);
                    String label = Values.address(address) + " = "
                            + (raw < 0 ? "?" : Long.toString(Values.show(raw, bytes, isSigned)))
                            + "  (" + bytes * 8 + " bit)";
                    list.addView(entry(label, address, bytes, isSigned, fill[0]));
                }
                if (all.isEmpty()) list.addView(ui.text("Belum ada alamat tersimpan untuk game ini."));
            }
        };
        fill[0].run();
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Daftar tersimpan")
                .setView(ui.scroll(list)).setPositiveButton("Tutup", null).create();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { showResults(); }
        });
        dialog.show();
    }

    private void addManual() {
        LinearLayout root = ui.column();
        final EditText field = ui.field("Alamat heksadesimal, contoh 02000000", "");
        root.addView(field);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Tambah alamat (memakai lebar dan tanda yang dipilih)")
                .setView(root)
                .setNegativeButton("Tutup", null)
                .create();
        root.addView(ui.button("Buka", new Runnable() {
            public void run() {
                int bytes = WIDTHS[width.getSelectedItemPosition()];
                Long address = HexView.parseAddress(field.getText().toString());
                if (address == null || Native.read(address, bytes) < 0) {
                    ui.toast("Alamat di luar RAM atau tidak sejajar dengan lebar");
                    return;
                }
                dialog.dismiss();
                edit(address, bytes, signed.isChecked(), refresh);
            }
        }));
        dialog.show();
    }

    private void openHex(long address) {
        new HexView(activity, new HexView.Listener() {
            @Override public void onPick(long picked, Runnable changed) {
                edit(picked, 1, false, changed);
            }
            @Override public void onClose(long last) {
                hexAddress = last;
                showResults();
            }
        }).show(address);
    }

    /** Mengembalikan null (dengan pesan) bila input tidak sah. */
    private Long parse(EditText field, int bytes, boolean isSigned) {
        try {
            return Values.parse(field.getText().toString(), bytes, isSigned);
        } catch (NumberFormatException e) {
            ui.toast("Isi angka yang sesuai rentang " + bytes * 8 + " bit");
            return null;
        }
    }
}
