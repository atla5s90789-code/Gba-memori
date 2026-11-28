package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

/** Panel memori layar penuh dengan tab Cari, Tersimpan, dan Memori. Game dijeda selama terbuka. */
final class SearchPanel {
    private static final int PAGE = 50;
    private static final int SELECT_ALL_LIMIT = 100;
    private static final int SEARCH = 0, SAVED = 1, MEMORY = 2;

    /** Satu alamat beserta cara membacanya. */
    private static final class Item {
        final long address;
        final int bytes;
        final boolean signed;
        Item(long address, int bytes, boolean signed) {
            this.address = address;
            this.bytes = bytes;
            this.signed = signed;
        }
    }

    private final Activity activity;
    private final Ui ui;
    private final SharedPreferences saved;  // alamat -> lebar (format sejak versi 0.1)
    private final SharedPreferences names;  // alamat -> nama
    private final SharedPreferences marks;  // alamat -> bertanda
    private final Set<Long> locked = new HashSet<>(); // kunci aktif selama game berjalan
    private final Map<Long, Item> selected = new LinkedHashMap<>();
    private final List<Item> visible = new ArrayList<>();
    private final QueryDialog.Memory memory = new QueryDialog.Memory();
    private final HexView hex;

    private int tab = SEARCH, page = 0;
    private FrameLayout content;
    private LinearLayout actions;
    private TextView selectionLabel;
    private TextView[] tabButtons;

    SearchPanel(final Activity activity, String romName) {
        this.activity = activity;
        ui = new Ui(activity);
        saved = activity.getSharedPreferences("addresses:" + romName, Context.MODE_PRIVATE);
        names = activity.getSharedPreferences("names:" + romName, Context.MODE_PRIVATE);
        marks = activity.getSharedPreferences("signed:" + romName, Context.MODE_PRIVATE);
        hex = new HexView(activity, new HexView.Listener() {
            @Override public void onPick(long address) { edit(new Item(address, 1, false)); }
        });
    }

    void show(final Runnable onClose) {
        final Dialog dialog = new Dialog(activity, android.R.style.Theme_Material_NoActionBar);
        LinearLayout root = ui.column();
        root.setBackgroundColor(Ui.BACKGROUND);

        LinearLayout top = ui.line();
        top.setBackgroundColor(Ui.BAR);
        String[] titles = { "Cari", "Tersimpan", "Memori" };
        tabButtons = new TextView[titles.length];
        for (int i = 0; i < titles.length; ++i) {
            final int index = i;
            tabButtons[i] = ui.button(titles[i], new Runnable() {
                public void run() { open(index); }
            });
            top.addView(tabButtons[i], spaced(1));
        }
        top.addView(ui.button("▶  Lanjut main", Ui.ACCENT, new Runnable() {
            public void run() { dialog.dismiss(); }
        }), spaced(1.3f));
        root.addView(top);

        content = new FrameLayout(activity);
        root.addView(content, ui.fill());

        actions = ui.line();
        actions.setBackgroundColor(Ui.BAR);
        selectionLabel = ui.text("");
        selectionLabel.setPadding(ui.dp(8), 0, ui.dp(4), 0);
        actions.addView(selectionLabel, ui.weight(1.2f));
        actions.addView(ui.button("Semua", new Runnable() { public void run() { selectAll(); } }), spaced(1));
        actions.addView(ui.button("Ubah", new Runnable() { public void run() { changeSelected(false); } }), spaced(1));
        actions.addView(ui.button("Kunci", new Runnable() { public void run() { changeSelected(true); } }), spaced(1));
        actions.addView(ui.button("Lepas", new Runnable() { public void run() { unlockSelected(); } }), spaced(1));
        actions.addView(ui.button("Simpan", new Runnable() { public void run() { saveSelected(); } }), spaced(1));
        actions.addView(ui.button("Buang", new Runnable() { public void run() { removeSelected(); } }), spaced(1));
        root.addView(actions);

        dialog.setContentView(root);
        dialog.getWindow().setLayout(Ui.MATCH, Ui.MATCH);
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                selected.clear();
                onClose.run();
            }
        });
        dialog.show();
        open(tab);
    }

    private LinearLayout.LayoutParams spaced(float weight) {
        LinearLayout.LayoutParams p = ui.weight(weight);
        p.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
        return p;
    }

    private void open(int index) {
        if (index != tab) selected.clear();
        tab = index;
        for (int i = 0; i < tabButtons.length; ++i) {
            tabButtons[i].setTextColor(i == tab ? Ui.ACCENT : Ui.DIM);
            tabButtons[i].setTypeface(null, i == tab ? Typeface.BOLD : Typeface.NORMAL);
        }
        render();
    }

    /** Menggambar ulang tab yang aktif. */
    private void render() {
        content.removeAllViews();
        visible.clear();
        actions.setVisibility(tab == MEMORY ? View.GONE : View.VISIBLE);
        if (tab == SEARCH) content.addView(searchTab());
        else if (tab == SAVED) content.addView(savedTab());
        else content.addView(hex.create());
        updateSelectionLabel();
    }

    // --- tab Cari ---

    private View searchTab() {
        LinearLayout root = ui.column();
        LinearLayout tools = ui.line();
        final boolean active = Native.searchWidth() != 0;
        tools.addView(ui.button("Cari baru", Ui.ACCENT, new Runnable() {
            public void run() { query(true); }
        }), spaced(1));
        tools.addView(ui.button("Saring", new Runnable() {
            public void run() {
                if (active) query(false);
                else ui.toast("Mulai dengan Cari baru");
            }
        }), spaced(1));
        tools.addView(ui.button("Urungkan (" + Native.searchUndoDepth() + ")", new Runnable() {
            public void run() {
                if (!Native.searchUndo()) ui.toast("Tidak ada saringan yang bisa diurungkan");
                resultsChanged();
            }
        }), spaced(1));
        root.addView(tools);

        if (!active) {
            root.addView(hint("Tekan Cari baru, lalu isi nilai yang terlihat di game."));
            return root;
        }
        final int bytes = Native.searchWidth();
        boolean isSigned = Native.searchSigned();
        int count = Native.searchCount();
        final int pages = Math.max(1, (count + PAGE - 1) / PAGE);
        page = Math.max(0, Math.min(page, pages - 1));

        TextView info = ui.dim(String.format(Locale.US, "%,d hasil  •  %d bit%s", count, bytes * 8,
                isSigned ? " bertanda" : ""));
        info.setPadding(ui.dp(8), 0, 0, ui.dp(2));
        root.addView(info);

        LinearLayout list = ui.column();
        long[] data = Native.searchResults(page * PAGE, PAGE);
        for (int i = 0; i + 3 < data.length; i += 4) {
            Item item = new Item(data[i], bytes, isSigned);
            String detail = "sebelum " + data[i + 2] + "  •  awal " + data[i + 3];
            list.addView(rowView(item, detail, Long.toString(data[i + 1])));
        }
        if (count == 0) list.addView(hint("Tidak ada hasil. Tekan Urungkan atau Cari baru."));
        root.addView(ui.scroll(list), ui.fill());

        if (pages > 1) {
            LinearLayout pager = ui.line();
            pager.addView(ui.button("◀", new Runnable() {
                public void run() { --page; render(); }
            }), spaced(1));
            TextView label = ui.text("Halaman " + (page + 1) + " / " + pages);
            label.setGravity(Gravity.CENTER);
            pager.addView(label, ui.weight(2));
            pager.addView(ui.button("▶", new Runnable() {
                public void run() { ++page; render(); }
            }), spaced(1));
            root.addView(pager);
        }
        return root;
    }

    private void query(final boolean isNew) {
        new QueryDialog(activity, memory, new Runnable() {
            public void run() { resultsChanged(); }
        }).show(isNew);
    }

    private void resultsChanged() {
        page = 0;
        selected.clear();
        render();
    }

    // --- tab Tersimpan ---

    private View savedTab() {
        LinearLayout root = ui.column();
        LinearLayout tools = ui.line();
        tools.addView(ui.button("+ Tambah alamat", new Runnable() {
            public void run() { addManual(); }
        }), spaced(1));
        root.addView(tools);

        LinearLayout list = ui.column();
        Map<Long, Integer> sorted = new TreeMap<>();
        for (Map.Entry<String, ?> e : saved.getAll().entrySet()) {
            sorted.put(Long.parseLong(e.getKey()), (Integer) e.getValue());
        }
        for (Map.Entry<Long, Integer> e : sorted.entrySet()) {
            Item item = new Item(e.getKey(), e.getValue(),
                    marks.getBoolean(Long.toString(e.getKey()), false));
            list.addView(rowView(item, item.bytes * 8 + " bit" + (item.signed ? " bertanda" : ""),
                    current(item)));
        }
        if (sorted.isEmpty()) {
            list.addView(hint("Belum ada alamat tersimpan. Centang hasil di tab Cari, lalu tekan Simpan."));
        }
        root.addView(ui.scroll(list), ui.fill());
        return root;
    }

    private void addManual() {
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), 0, ui.dp(16), 0);
        final EditText field = ui.field("Alamat heksadesimal, contoh 02000000", "");
        final android.widget.Spinner width = ui.spinner(memory.width, "8 bit", "16 bit", "32 bit");
        final CheckBox isSigned = ui.check("Bertanda (+/-)", false);
        body.addView(field);
        body.addView(ui.row(width, isSigned));
        final AlertDialog dialog = dialogBuilder("Tambah alamat", body)
                .setPositiveButton("Tambah", null)
                .setNegativeButton("Batal", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int bytes = 1 << width.getSelectedItemPosition();
                Long address = HexView.parseAddress(field.getText().toString());
                if (address == null || Native.read(address, bytes) < 0) {
                    ui.toast("Alamat di luar RAM atau tidak sejajar dengan lebar");
                    return;
                }
                save(new Item(address, bytes, isSigned.isChecked()));
                dialog.dismiss();
                render();
            }
        });
    }

    // --- baris daftar dan pilihan ---

    private String current(Item item) {
        long raw = Native.read(item.address, item.bytes);
        return raw < 0 ? "?" : Long.toString(Values.show(raw, item.bytes, item.signed));
    }

    private View rowView(final Item item, String detail, String value) {
        visible.add(item);
        LinearLayout wrapper = ui.column();
        LinearLayout row = ui.line();
        row.setMinimumHeight(ui.dp(44));
        row.setPadding(ui.dp(4), 0, ui.dp(10), 0);

        CheckBox box = ui.check("", selected.containsKey(item.address));
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (on) selected.put(item.address, item);
                else selected.remove(item.address);
                updateSelectionLabel();
            }
        });
        row.addView(box);

        LinearLayout left = ui.column();
        String name = names.getString(Long.toString(item.address), "");
        TextView title = ui.text(name.isEmpty() ? Values.address(item.address)
                : name + "   " + Values.address(item.address));
        title.setTypeface(Typeface.MONOSPACE);
        left.addView(title);
        left.addView(ui.dim(detail));
        row.addView(left, ui.weight(1));

        boolean isLocked = locked.contains(item.address);
        TextView number = ui.text((isLocked ? "🔒 " : "") + value);
        number.setTextSize(17);
        number.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        number.setTextColor(isLocked ? Ui.LOCKED : Ui.ACCENT);
        row.addView(number);

        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { edit(item); }
        });
        wrapper.addView(row);
        View divider = new View(activity);
        divider.setBackgroundColor(Ui.LINE);
        wrapper.addView(divider, new LinearLayout.LayoutParams(Ui.MATCH, ui.dp(1)));
        return wrapper;
    }

    private TextView hint(String message) {
        TextView t = ui.dim(message);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(ui.dp(16), ui.dp(32), ui.dp(16), ui.dp(16));
        return t;
    }

    private void updateSelectionLabel() {
        selectionLabel.setText(selected.size() + " dipilih");
    }

    /** Memilih semua hasil bila sedikit, atau semua yang terlihat; kalau sudah, batalkan pilihan. */
    private void selectAll() {
        List<Item> all = new ArrayList<>(visible);
        int count = Native.searchCount();
        if (tab == SEARCH && count > 0 && count <= SELECT_ALL_LIMIT) {
            all.clear();
            long[] data = Native.searchResults(0, SELECT_ALL_LIMIT);
            for (int i = 0; i + 3 < data.length; i += 4) {
                all.add(new Item(data[i], Native.searchWidth(), Native.searchSigned()));
            }
        }
        boolean already = !all.isEmpty();
        for (Item item : all) already &= selected.containsKey(item.address);
        selected.clear();
        if (!already) {
            for (Item item : all) selected.put(item.address, item);
        }
        render();
    }

    private boolean nothingSelected() {
        if (!selected.isEmpty()) return false;
        ui.toast("Centang alamat dulu");
        return true;
    }

    private void changeSelected(final boolean lock) {
        if (nothingSelected()) return;
        final List<Item> items = new ArrayList<>(selected.values());
        valueDialog((lock ? "Kunci " : "Ubah ") + items.size() + " alamat", "", lock ? "Kunci" : "Ubah",
                new ValueAction() {
                    @Override public boolean apply(String text) {
                        long[] values = new long[items.size()];
                        try { // periksa semuanya dulu agar tidak berubah setengah jalan
                            for (int i = 0; i < values.length; ++i) {
                                values[i] = Values.parse(text, items.get(i).bytes, items.get(i).signed);
                            }
                        } catch (NumberFormatException e) {
                            ui.toast("Nilai di luar rentang untuk alamat yang dipilih");
                            return false;
                        }
                        for (int i = 0; i < values.length; ++i) set(items.get(i), values[i], lock);
                        render();
                        return true;
                    }
                });
    }

    private void set(Item item, long value, boolean lock) {
        unlock(item.address);
        if (lock) {
            if (Native.freeze(item.address, item.bytes, value)) locked.add(item.address);
        } else {
            Native.write(item.address, item.bytes, value);
        }
    }

    private void unlock(long address) {
        Native.unfreeze(address);
        locked.remove(address);
    }

    private void unlockSelected() {
        if (nothingSelected()) return;
        for (long address : selected.keySet()) unlock(address);
        render();
    }

    private void save(Item item) {
        String key = Long.toString(item.address);
        saved.edit().putInt(key, item.bytes).apply();
        marks.edit().putBoolean(key, item.signed).apply();
    }

    private void saveSelected() {
        if (nothingSelected()) return;
        for (Item item : selected.values()) save(item);
        ui.toast(selected.size() + " alamat disimpan");
    }

    /** Di tab Tersimpan: menghapus dari daftar. Di tab Cari: hanya mengosongkan pilihan. */
    private void removeSelected() {
        if (nothingSelected()) return;
        if (tab != SAVED) {
            selected.clear();
            render();
            return;
        }
        final List<Long> addresses = new ArrayList<>(selected.keySet());
        dialogBuilder("Hapus " + addresses.size() + " alamat dari daftar?", null)
                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        for (long address : addresses) {
                            String key = Long.toString(address);
                            unlock(address); // jangan tinggalkan kunci yang tidak terlihat
                            saved.edit().remove(key).apply();
                            marks.edit().remove(key).apply();
                            names.edit().remove(key).apply();
                        }
                        selected.clear();
                        render();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // --- dialog ---

    private AlertDialog.Builder dialogBuilder(String title, View view) {
        AlertDialog.Builder b = new AlertDialog.Builder(activity,
                android.R.style.Theme_Material_Dialog_Alert).setTitle(title);
        if (view != null) b.setView(view);
        return b;
    }

    private interface ValueAction {
        boolean apply(String text);
    }

    private void valueDialog(String title, String initial, String confirm, final ValueAction action) {
        LinearLayout body = ui.line();
        body.setPadding(ui.dp(8), 0, ui.dp(8), 0);
        EditText field = ui.field("Nilai baru", initial);
        NumberPad pad = new NumberPad(ui);
        pad.bind(field);
        body.addView(field, ui.weight(1));
        body.addView(pad.view, ui.weight(1));
        final EditText input = field;
        final AlertDialog dialog = dialogBuilder(title, body)
                .setPositiveButton(confirm, null)
                .setNegativeButton("Batal", null)
                .create();
        dialog.show();
        dialog.getWindow().setLayout(Ui.MATCH, Ui.WRAP);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (action.apply(input.getText().toString())) dialog.dismiss();
            }
        });
    }

    /** Menu satu alamat. */
    private void edit(final Item item) {
        final String key = Long.toString(item.address);
        final boolean isLocked = locked.contains(item.address);
        final List<String> options = new ArrayList<>();
        final List<Runnable> run = new ArrayList<>();

        options.add("Ubah nilai");
        run.add(new Runnable() { public void run() { editValue(item, false); } });
        options.add(isLocked ? "Lepas kunci" : "Kunci nilai");
        run.add(new Runnable() { public void run() {
            if (isLocked) {
                unlock(item.address);
                render();
            } else {
                editValue(item, true);
            }
        } });
        options.add(saved.contains(key) ? "Ganti nama" : "Simpan dengan nama");
        run.add(new Runnable() { public void run() { rename(item); } });
        if (tab != MEMORY) {
            options.add("Lihat di tab Memori");
            run.add(new Runnable() { public void run() {
                hex.jumpTo(item.address);
                open(MEMORY);
            } });
        }

        dialogBuilder(Values.address(item.address) + "  =  " + current(item), null)
                .setItems(options.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { run.get(which).run(); }
                })
                .show();
    }

    private void editValue(final Item item, final boolean lock) {
        valueDialog((lock ? "Kunci " : "Ubah ") + Values.address(item.address), current(item),
                lock ? "Kunci" : "Ubah", new ValueAction() {
                    @Override public boolean apply(String text) {
                        try {
                            set(item, Values.parse(text, item.bytes, item.signed), lock);
                        } catch (NumberFormatException e) {
                            ui.toast("Isi angka yang sesuai rentang " + item.bytes * 8 + " bit");
                            return false;
                        }
                        render();
                        return true;
                    }
                });
    }

    private void rename(final Item item) {
        final String key = Long.toString(item.address);
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(16), 0, ui.dp(16), 0);
        final EditText field = ui.field("Nama, contoh HP", names.getString(key, ""));
        body.addView(field);
        dialogBuilder("Nama alamat", body)
                .setPositiveButton("Simpan", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        // alamat yang sudah tersimpan mempertahankan lebar dan tandanya
                        if (!saved.contains(key)) save(item);
                        names.edit().putString(key, field.getText().toString().trim()).apply();
                        render();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
