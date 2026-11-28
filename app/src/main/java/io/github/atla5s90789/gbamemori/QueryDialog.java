package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import java.util.Arrays;

/** Form "Cari baru" dan "Saring": pilihan di kiri, keypad di kanan. */
final class QueryDialog {
    private static final int[] WIDTHS = { 1, 2, 4 };
    private static final int[] REGIONS = { 3, 1, 2 };
    // sama dengan MemSearch::Filter; SEQUENCE hanya dipakai di form
    static final int UNKNOWN = -1, EQUAL = 0, CHANGED = 1, UNCHANGED = 2, INCREASED = 3,
            DECREASED = 4, NOT_EQUAL = 5, GREATER = 6, LESS = 7, BETWEEN = 8,
            INCREASED_BY = 9, DECREASED_BY = 10, SEQUENCE = 100;

    private static final String[] NEW_LABELS = { "Sama dengan", "Tidak sama dengan", "Lebih besar dari",
            "Lebih kecil dari", "Dalam rentang", "Tidak diketahui", "Urutan nilai (100,?,50)" };
    private static final int[] NEW_OPS = { EQUAL, NOT_EQUAL, GREATER, LESS, BETWEEN, UNKNOWN, SEQUENCE };
    private static final String[] FILTER_LABELS = { "Sama dengan", "Berubah", "Tetap", "Naik", "Turun",
            "Naik sebesar", "Turun sebesar", "Tidak sama dengan", "Lebih besar dari",
            "Lebih kecil dari", "Dalam rentang" };
    private static final int[] FILTER_OPS = { EQUAL, CHANGED, UNCHANGED, INCREASED, DECREASED,
            INCREASED_BY, DECREASED_BY, NOT_EQUAL, GREATER, LESS, BETWEEN };

    /** Pilihan yang diingat selama game berjalan. */
    static final class Memory {
        int width = 1, region = 0, newCondition = 0, filterCondition = 0;
        boolean signed, vsFirst;
        String value = "", second = "";
    }

    private final Activity activity;
    private final Ui ui;
    private final Memory memory;
    private final Runnable done;

    QueryDialog(Activity activity, Memory memory, Runnable done) {
        this.activity = activity;
        this.memory = memory;
        this.done = done;
        ui = new Ui(activity);
    }

    void show(final boolean isNew) {
        final int[] ops = isNew ? NEW_OPS : FILTER_OPS;
        LinearLayout form = ui.column();

        final Spinner width = ui.spinner(memory.width, "8 bit", "16 bit", "32 bit");
        final Spinner region = ui.spinner(memory.region, "Semua RAM", "EWRAM", "IWRAM");
        final CheckBox signed = ui.check("Bertanda (+/-)", memory.signed);
        if (isNew) {
            form.addView(ui.row(width, region));
            form.addView(signed);
        } else {
            form.addView(ui.dim(Native.searchWidth() * 8 + " bit"
                    + (Native.searchSigned() ? ", bertanda" : "") + ", " + Native.searchCount() + " hasil"));
        }

        final Spinner condition = ui.spinner(isNew ? memory.newCondition : memory.filterCondition,
                isNew ? NEW_LABELS : FILTER_LABELS);
        form.addView(condition);
        final EditText value = ui.field("Nilai", memory.value);
        final EditText second = ui.field("Sampai", memory.second);
        form.addView(value);
        form.addView(second);
        final CheckBox vsFirst = ui.check("Bandingkan dengan nilai awal", memory.vsFirst);
        form.addView(vsFirst);

        condition.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int position, long id) {
                int op = ops[position];
                boolean needs = op == EQUAL || op >= NOT_EQUAL;
                value.setVisibility(needs ? View.VISIBLE : View.GONE);
                second.setVisibility(op == BETWEEN ? View.VISIBLE : View.GONE);
                boolean relative = op == CHANGED || op == UNCHANGED || op == INCREASED
                        || op == DECREASED || op == INCREASED_BY || op == DECREASED_BY;
                vsFirst.setVisibility(!isNew && relative ? View.VISIBLE : View.GONE);
                if (op != BETWEEN && second.hasFocus()) value.requestFocus();
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        NumberPad pad = new NumberPad(ui);
        pad.bind(value);
        pad.bind(second);

        LinearLayout body = ui.line();
        body.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), 0);
        body.addView(ui.scroll(form), ui.weight(1));
        body.addView(pad.view, ui.weight(1));

        final AlertDialog dialog = new AlertDialog.Builder(activity,
                android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(isNew ? "Cari baru" : "Saring hasil")
                .setView(body)
                .setPositiveButton(isNew ? "Cari" : "Saring", null)
                .setNegativeButton("Batal", null)
                .create();
        dialog.show();
        dialog.getWindow().setLayout(Ui.MATCH, Ui.WRAP);
        // listener dipasang setelah show() agar dialog tetap terbuka bila input salah
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int position = condition.getSelectedItemPosition();
                if (isNew) {
                    memory.width = width.getSelectedItemPosition();
                    memory.region = region.getSelectedItemPosition();
                    memory.signed = signed.isChecked();
                    memory.newCondition = position;
                } else {
                    memory.filterCondition = position;
                    memory.vsFirst = vsFirst.isChecked();
                }
                memory.value = value.getText().toString();
                memory.second = second.getText().toString();
                if (run(isNew, ops[position])) {
                    dialog.dismiss();
                    done.run();
                }
            }
        });
    }

    private boolean run(boolean isNew, int op) {
        // saringan memakai lebar dan tanda dari pencarian yang sedang berjalan
        int bytes = isNew ? WIDTHS[memory.width] : Native.searchWidth();
        boolean signed = isNew ? memory.signed : Native.searchSigned();
        if (op == SEQUENCE) return sequence(bytes, signed);
        long a = 0, b = 0;
        try {
            if (op == EQUAL || op >= NOT_EQUAL) {
                // selisih "naik/turun sebesar" selalu positif dan boleh selebar rentang penuh
                boolean difference = op == INCREASED_BY || op == DECREASED_BY;
                a = Values.parse(memory.value, bytes, signed && !difference);
                if (op == BETWEEN) b = Values.parse(memory.second, bytes, signed);
            }
        } catch (NumberFormatException e) {
            ui.toast("Isi angka yang sesuai rentang " + bytes * 8 + " bit");
            return false;
        }
        if (isNew) Native.searchStart(bytes, signed, REGIONS[memory.region], op, a, b);
        else Native.searchFilter(op, a, b, memory.vsFirst);
        return true;
    }

    private boolean sequence(int bytes, boolean signed) {
        String[] parts = memory.value.split(",", -1);
        if (parts.length < 2 || parts.length > 16) {
            ui.toast("Isi 2 sampai 16 nilai, contoh 100,?,50");
            return false;
        }
        boolean[] any = new boolean[parts.length];
        long[] numbers = new long[parts.length];
        try {
            for (int i = 0; i < parts.length; ++i) {
                any[i] = parts[i].trim().equals("?");
                if (!any[i]) numbers[i] = Values.parse(parts[i], bytes, signed);
            }
        } catch (NumberFormatException e) {
            ui.toast("Ada nilai yang tidak sah atau di luar rentang");
            return false;
        }
        boolean[] allAny = new boolean[parts.length];
        Arrays.fill(allAny, true);
        if (Arrays.equals(any, allAny)) {
            ui.toast("Minimal satu nilai harus berupa angka");
            return false;
        }
        Native.searchSequence(bytes, signed, REGIONS[memory.region], any, numbers);
        return true;
    }
}
