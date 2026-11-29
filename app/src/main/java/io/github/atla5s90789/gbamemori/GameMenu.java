package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.Locale;

/** Menu layar penuh: tab State, Rewind, dan Pengaturan. Game dijeda selama terbuka. */
final class GameMenu {
    static final int STATE = 0, REWIND = 1, SETTINGS = 2;
    private static final int CARDS_PER_ROW = 4;

    private final Activity activity;
    private final String game;
    private final Ui ui;
    private final StateStore states;
    private final Settings settings;

    private Dialog dialog;
    private FrameLayout content;
    private TextView[] tabs;
    private int tab;

    GameMenu(Activity activity, String game, StateStore states, Settings settings) {
        this.activity = activity;
        this.game = game;
        this.states = states;
        this.settings = settings;
        ui = new Ui(activity);
    }

    void show(int firstTab, final Runnable onClose) {
        dialog = new Dialog(activity, Ui.screenStyle());
        LinearLayout root = ui.column();
        ui.backdrop(root, SkinStore.MENU, Ui.BACKGROUND);

        LinearLayout top = ui.line();
        top.setBackgroundColor(Ui.BAR);
        String[] titles = { "State", "Rewind", "Pengaturan" };
        tabs = new TextView[titles.length];
        for (int i = 0; i < titles.length; ++i) {
            final int index = i;
            tabs[i] = ui.button(titles[i], new Runnable() {
                public void run() { open(index); }
            });
            top.addView(tabs[i], spaced(1));
        }
        top.addView(ui.button("▶  Lanjut main", Ui.ACCENT, new Runnable() {
            public void run() { dialog.dismiss(); }
        }), spaced(1.3f));
        root.addView(top);

        content = new FrameLayout(activity);
        root.addView(content, ui.fill());

        dialog.setContentView(root);
        dialog.getWindow().setLayout(Ui.MATCH, Ui.MATCH);
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                settings.save();
                settings.applyRewind(); // rekaman hanya dihapus bila pengaturan rewind berubah
                onClose.run();
            }
        });
        dialog.show();
        open(firstTab);
    }

    private LinearLayout.LayoutParams spaced(float weight) {
        LinearLayout.LayoutParams p = ui.weight(weight);
        p.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
        return p;
    }

    private void open(int index) {
        tab = index;
        for (int i = 0; i < tabs.length; ++i) {
            tabs[i].setTextColor(i == tab ? Ui.ACCENT : Ui.DIM);
            tabs[i].setTypeface(null, i == tab ? Typeface.BOLD : Typeface.NORMAL);
        }
        content.removeAllViews();
        if (tab == STATE) content.addView(stateTab());
        else if (tab == REWIND) content.addView(rewindTab());
        else content.addView(settingsTab());
    }

    private TextView undoButton() {
        return ui.button("↶  Batalkan muat / rewind terakhir", new Runnable() {
            public void run() {
                if (Native.undoLoad()) {
                    ui.toast("Dikembalikan ke kondisi sebelumnya");
                    dialog.dismiss();
                } else {
                    ui.toast("Gagal membatalkan");
                }
            }
        });
    }

    private TextView message(String value) {
        TextView t = ui.dim(value);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(ui.dp(16), ui.dp(24), ui.dp(16), ui.dp(16));
        return t;
    }

    private ImageView picture(Bitmap bitmap) {
        ImageView view = new ImageView(activity);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setBackgroundColor(0xFF000000);
        if (bitmap != null) setPixels(view, bitmap);
        return view;
    }

    private void setPixels(ImageView view, Bitmap bitmap) {
        BitmapDrawable drawable = new BitmapDrawable(activity.getResources(), bitmap);
        drawable.setFilterBitmap(false); // piksel tetap tajam
        view.setImageDrawable(drawable);
    }

    // --- tab State ---

    private View stateTab() {
        LinearLayout list = ui.column();
        if (Native.canUndoLoad()) list.addView(ui.row(undoButton()));
        list.addView(ui.row(ui.button("🖼  Jadikan layar ini cover game", new Runnable() {
            public void run() {
                Bitmap shot = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888);
                Native.copyVideo(shot);
                ui.toast(new Covers(activity).set(game, shot) ? "Cover diganti" : "Gagal menyimpan cover");
            }
        })));
        list.addView(ui.dim("  Ketuk slot kosong untuk menyimpan. Ketuk slot terisi untuk memuat, menimpa, atau menghapus."));
        // slot otomatis di depan bila ada
        int first = states.exists(StateStore.AUTO) ? StateStore.AUTO : 0;
        LinearLayout row = null;
        int inRow = 0;
        for (int slot = first; slot < StateStore.SLOTS; ++slot) {
            if (row == null || inRow == CARDS_PER_ROW) {
                row = ui.line();
                row.setGravity(Gravity.TOP);
                list.addView(row);
                inRow = 0;
            }
            row.addView(card(slot), spaced(1));
            ++inRow;
        }
        while (inRow++ < CARDS_PER_ROW) row.addView(new View(activity), spaced(1));
        return ui.scroll(list);
    }

    private View card(final int slot) {
        LinearLayout card = ui.column();
        card.setBackground(ui.shape(slot == settings.quickSlot ? Ui.KEY_PRESSED : Ui.BAR, 6));
        card.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        final boolean filled = states.exists(slot);
        Bitmap image = filled ? states.image(slot) : null;
        FrameLayout frame = new FrameLayout(activity);
        frame.addView(picture(image), new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        if (image == null) {
            TextView empty = ui.dim(filled ? "tanpa gambar" : "+ simpan");
            empty.setTextColor(0xFFB0B6BF); // di atas kotak hitam pada semua tema
            empty.setGravity(Gravity.CENTER);
            frame.addView(empty, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        }
        card.addView(frame, new LinearLayout.LayoutParams(Ui.MATCH, ui.dp(92)));
        TextView title = ui.text(StateStore.name(slot) + (slot == settings.quickSlot ? "  ★ cepat" : ""));
        title.setTypeface(null, Typeface.BOLD);
        card.addView(title);
        card.addView(ui.dim(filled ? states.time(slot) : "kosong"));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (filled) slotMenu(slot);
                else save(slot);
            }
        });
        return card;
    }

    private void save(int slot) {
        ui.toast(states.save(slot) ? "Disimpan di " + StateStore.name(slot) : "Gagal menyimpan state");
        open(STATE);
    }

    private AlertDialog.Builder builder(String title) {
        return new AlertDialog.Builder(activity, Ui.dialogStyle()).setTitle(title);
    }

    private void slotMenu(final int slot) {
        final boolean auto = slot == StateStore.AUTO;
        String[] options = auto ? new String[] { "Muat", "Hapus" }
                : new String[] { "Muat", "Timpa dengan kondisi sekarang", "Hapus", "Jadikan slot cepat" };
        builder(StateStore.name(slot) + "  •  " + states.time(slot))
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            if (states.load(slot)) {
                                ui.toast(StateStore.name(slot) + " dimuat");
                                dialog.dismiss();
                            } else {
                                ui.toast("Gagal memuat state");
                            }
                        } else if (!auto && which == 1) {
                            confirm("Timpa " + StateStore.name(slot) + "?", "Timpa", new Runnable() {
                                public void run() { save(slot); }
                            });
                        } else if (which == (auto ? 1 : 2)) {
                            confirm("Hapus " + StateStore.name(slot) + "?", "Hapus", new Runnable() {
                                public void run() {
                                    states.delete(slot);
                                    open(STATE);
                                }
                            });
                        } else {
                            settings.quickSlot = slot;
                            settings.save();
                            open(STATE);
                        }
                    }
                })
                .show();
    }

    private void confirm(String title, String yes, final Runnable action) {
        builder(title)
                .setPositiveButton(yes, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { action.run(); }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // --- tab Rewind ---

    private View rewindTab() {
        LinearLayout root = ui.column();
        final long[] ids = Native.rewindIds();
        if (ids.length == 0) {
            root.addView(message(settings.rewind
                    ? "Belum ada rekaman. Mainkan beberapa detik dulu.\n"
                    + "Rekaman juga dimulai ulang setelah pengaturan rewind diubah."
                    : "Rewind dimatikan. Aktifkan di tab Pengaturan."));
            if (Native.canUndoLoad()) root.addView(ui.row(undoButton()));
            return root;
        }

        // pratinjau besar dari titik yang dipilih
        final Bitmap preview = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888);
        final ImageView large = picture(null);
        root.addView(large, ui.fill());
        final TextView label = ui.text("");
        label.setGravity(Gravity.CENTER);
        label.setTypeface(null, Typeface.BOLD);
        root.addView(label);
        final SeekBar bar = new SeekBar(activity);
        bar.setMax(ids.length - 1);
        root.addView(bar);

        // deretan gambar kecil: paling lama di kiri
        final HorizontalScrollView strip = new HorizontalScrollView(activity);
        LinearLayout thumbs = ui.line();
        final View[] cells = new View[ids.length];
        final int[] chosen = { ids.length - 1 };
        Bitmap full = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < ids.length; ++i) {
            final int index = i;
            Native.rewindImage(ids[i], full);
            // salinan setengah ukuran agar hemat memori
            Bitmap small = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888);
            new android.graphics.Canvas(small).drawBitmap(full, null,
                    new android.graphics.Rect(0, 0, 120, 80), null);
            LinearLayout cell = ui.column();
            cell.setPadding(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2));
            cell.addView(picture(small), new LinearLayout.LayoutParams(ui.dp(84), ui.dp(56)));
            TextView age = ui.dim(age(ids[i]));
            age.setGravity(Gravity.CENTER);
            cell.addView(age, new LinearLayout.LayoutParams(ui.dp(84), Ui.WRAP));
            cell.setClickable(true);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { bar.setProgress(index); }
            });
            cells[i] = cell;
            thumbs.addView(cell);
        }
        strip.addView(thumbs);
        root.addView(strip);

        final Runnable select = new Runnable() {
            public void run() {
                int index = chosen[0];
                if (Native.rewindImage(ids[index], preview)) setPixels(large, preview);
                label.setText(age(ids[index]) + " dari sekarang   (" + (index + 1) + "/" + ids.length + ")");
                for (int i = 0; i < cells.length; ++i) {
                    cells[i].setBackgroundColor(i == index ? Ui.ACCENT : 0);
                }
                strip.post(new Runnable() {
                    public void run() {
                        View cell = cells[chosen[0]];
                        strip.smoothScrollTo(cell.getLeft() - (strip.getWidth() - cell.getWidth()) / 2, 0);
                    }
                });
            }
        };
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                chosen[0] = progress;
                select.run();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        bar.setProgress(ids.length - 1);
        select.run(); // bila hanya satu rekaman, listener tidak terpanggil

        LinearLayout buttons = ui.line();
        buttons.addView(ui.button("◀", new Runnable() {
            public void run() { bar.setProgress(Math.max(0, chosen[0] - 1)); }
        }), spaced(1));
        buttons.addView(ui.button("⏪  Kembali ke titik ini", Ui.ACCENT, new Runnable() {
            public void run() {
                if (Native.rewindTo(ids[chosen[0]])) {
                    ui.toast("Rewind berhasil");
                    dialog.dismiss();
                } else {
                    ui.toast("Rekaman sudah tidak tersedia");
                    open(REWIND);
                }
            }
        }), spaced(3));
        buttons.addView(ui.button("▶", new Runnable() {
            public void run() { bar.setProgress(Math.min(ids.length - 1, chosen[0] + 1)); }
        }), spaced(1));
        if (Native.canUndoLoad()) buttons.addView(undoButton(), spaced(3));
        root.addView(buttons);
        return root;
    }

    private String age(long id) {
        double seconds = Native.framesAgo(id) / Settings.FRAMES_PER_SECOND;
        if (seconds < 60) return String.format(Locale.US, "-%.1f dtk", seconds);
        long whole = Math.round(seconds);
        return String.format(Locale.US, "-%d:%02d mnt", whole / 60, whole % 60);
    }

    // --- tab Pengaturan ---

    private interface Toggle {
        void set(boolean on);
    }

    private CheckBox option(String label, boolean checked, final Toggle toggle) {
        CheckBox box = ui.check(label, checked);
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                toggle.set(on);
                settings.save();
            }
        });
        return box;
    }

    private interface Pick {
        void set(int position);
    }

    private View choice(String label, int selected, final Pick pick, String... items) {
        LinearLayout line = ui.line();
        line.addView(ui.text(label), ui.weight(1));
        Spinner spinner = ui.spinner(selected, items);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int position, long id) {
                pick.set(position);
                settings.save();
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        line.addView(spinner, ui.weight(1));
        return line;
    }

    private TextView heading(String value) {
        TextView t = ui.text(value);
        t.setTextColor(Ui.ACCENT);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, ui.dp(10), 0, ui.dp(2));
        return t;
    }

    private View settingsTab() {
        LinearLayout list = ui.column();
        list.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(16));

        list.addView(heading("Tombol layar"));
        list.addView(choice("Tema tombol", settings.theme, new Pick() {
            public void set(int p) { settings.theme = p; }
        }, Settings.THEME_LABELS));
        list.addView(choice("Kejelasan tombol", settings.opacity, new Pick() {
            public void set(int p) { settings.opacity = p; }
        }, Settings.OPACITY_LABELS));
        list.addView(option("Tampilkan tombol turbo (A» dan B»)", settings.turbo, new Toggle() {
            public void set(boolean on) { settings.turbo = on; }
        }));

        list.addView(heading("Tampilan"));
        list.addView(choice("Peningkatan gambar", settings.upscale, new Pick() {
            public void set(int p) { settings.upscale = p; }
        }, "Asli (1x)", "Scale2x", "Scale3x", "Scale4x (paling berat)"));
        list.addView(choice("Ukuran layar", settings.screenSize, new Pick() {
            public void set(int p) { settings.screenSize = p; }
        }, "Pas layar (rasio asli)", "Kelipatan bulat (piksel rata)", "Penuh (melebar)"));
        list.addView(choice("Efek layar", settings.effect, new Pick() {
            public void set(int p) { settings.effect = p; }
        }, "Tanpa efek", "Garis scanline", "Kisi LCD"));
        list.addView(option("Haluskan gambar (sedikit buram)", settings.smooth, new Toggle() {
            public void set(boolean on) { settings.smooth = on; }
        }));
        list.addView(ui.dim("Resolusi asli GBA 240\u00D7160. Peningkatan gambar menghaluskan tepi piksel, "
                + "tidak menambah detail. Kalau game tersendat, turunkan ke Asli."));

        list.addView(heading("Save state"));
        String[] slots = new String[StateStore.SLOTS];
        for (int i = 0; i < slots.length; ++i) slots[i] = StateStore.name(i);
        list.addView(choice("Slot untuk tombol SIMPAN / MUAT", settings.quickSlot, new Pick() {
            public void set(int p) { settings.quickSlot = p; }
        }, slots));
        list.addView(option("Tanya dulu sebelum MUAT cepat", settings.confirmLoad, new Toggle() {
            public void set(boolean on) { settings.confirmLoad = on; }
        }));
        list.addView(option("Simpan otomatis saat keluar atau pindah aplikasi", settings.autoSave, new Toggle() {
            public void set(boolean on) { settings.autoSave = on; }
        }));
        list.addView(option("Muat state otomatis saat game dibuka", settings.autoLoad, new Toggle() {
            public void set(boolean on) { settings.autoLoad = on; }
        }));

        list.addView(heading("Rewind"));
        final TextView summary = ui.dim(settings.rewindSummary());
        list.addView(option("Aktifkan rewind", settings.rewind, new Toggle() {
            public void set(boolean on) { settings.rewind = on; }
        }));
        list.addView(choice("Jarak antar rekaman", settings.interval, new Pick() {
            public void set(int p) {
                settings.interval = p;
                summary.setText(settings.rewindSummary());
            }
        }, Settings.INTERVAL_LABELS));
        String[] counts = new String[Settings.COUNTS.length];
        for (int i = 0; i < counts.length; ++i) counts[i] = Settings.COUNTS[i] + " gambar";
        list.addView(choice("Jumlah rekaman", settings.count, new Pick() {
            public void set(int p) {
                settings.count = p;
                summary.setText(settings.rewindSummary());
            }
        }, counts));
        list.addView(summary);
        list.addView(ui.dim("Mengubah jarak, jumlah, atau mematikan rewind menghapus rekaman yang ada. "
                + "Kalau game tersendat, perbesar jarak antar rekaman atau matikan rewind."));
        return ui.scroll(list);
    }
}
