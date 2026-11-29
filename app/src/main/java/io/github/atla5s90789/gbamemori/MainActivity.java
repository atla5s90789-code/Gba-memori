package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Daftar game bergambar dengan pratinjau bergerak. Game baru jalan setelah tombol Mainkan. */
public class MainActivity extends Activity {
    private static final int PICK_ROM = 1, PICK_FOLDER = 2, PICK_COVER = 3, PICK_SKIN = 4;

    private Ui ui;
    private Library library;
    private Covers covers;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private List<Library.Game> games = new ArrayList<>();
    private GameBrowser browser;
    private TextView empty, title, info, rescan, play, coverButton, removeButton;
    private PreviewView preview;
    private volatile String selected; // juga dibaca thread latar
    private String coverTarget, skinTarget;
    private boolean active, launching;

    @Override
    protected void onCreate(Bundle state) {
        Ui.load(this);
        setTheme(Ui.screenStyle());
        super.onCreate(state);
        paintBars();
        ui = new Ui(this);
        library = new Library(this);
        covers = new Covers(this);
        if (state != null) {
            selected = state.getString("selected");
            coverTarget = state.getString("coverTarget");
            skinTarget = state.getString("skinTarget");
        }
        setContentView(layout());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("selected", selected);
        state.putString("coverTarget", coverTarget);
        state.putString("skinTarget", skinTarget);
    }

    @Override
    protected void onResume() {
        super.onResume();
        active = true;
        launching = false;
        refresh();
    }

    @Override
    protected void onPause() {
        active = false;
        preview.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }

    // --- tata letak ---

    @SuppressWarnings("deprecation")
    private void paintBars() {
        getWindow().setStatusBarColor(Ui.light() ? 0xFFB9B4A8 : Ui.BAR);
        getWindow().setNavigationBarColor(0xFF000000);
    }

    private View layout() {
        DisplayMetrics screen = getResources().getDisplayMetrics();
        boolean wide = screen.widthPixels > screen.heightPixels;
        boolean shelf = Ui.layout == 0;
        browser = new GameBrowser(this, covers, shelf, new GameBrowser.OnPick() {
            @Override public void pick(String name) { select(name); }
        });

        // baris alat: judul, tambah game, dan tema
        TextView addFile = ui.button("+ File", new Runnable() {
            public void run() { pickFile("*/*", PICK_ROM); }
        });
        TextView addFolder = ui.button("Folder ROM", new Runnable() {
            public void run() { open(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK_FOLDER); }
        });
        rescan = ui.button("↻ Pindai", new Runnable() {
            public void run() { scan(); }
        });
        TextView appearance = ui.button("Kustomisasi", new Runnable() {
            public void run() { customizeMenu(); }
        });
        LinearLayout bar = ui.row(addFile, addFolder, rescan, appearance);
        bar.setPadding(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2));
        LinearLayout header = ui.line();
        boolean wallpaper = SkinStore.has(this, SkinStore.HOME);
        // di atas latar bergambar, bar dibuat tembus pandang
        ui.backdrop(header, SkinStore.HEADER, wallpaper ? 0xB0000000 | (Ui.BAR & 0xFFFFFF) : Ui.BAR);
        if (wide) {
            TextView brand = ui.text(getString(R.string.app_name));
            brand.setTextSize(16);
            brand.setTypeface(null, Typeface.BOLD);
            brand.setPadding(ui.dp(14), 0, ui.dp(8), 0);
            header.addView(brand, ui.weight(1));
            header.addView(bar, ui.weight(3));
        } else {
            header.addView(bar, ui.weight(1));
        }

        FrameLayout area = new FrameLayout(this);
        area.addView(browser.view(), new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        empty = ui.dim("Belum ada game. Pilih Folder ROM atau + File (.gba atau .zip).\n"
                + "Pakai homebrew atau dump dari kartu milik Anda.");
        empty.setTextSize(13);
        empty.setGravity(Gravity.CENTER);
        area.addView(empty, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        // pratinjau dan keterangan game terpilih
        preview = new PreviewView(this);
        preview.setBackground(ui.shape(0xFF000000, 14));
        preview.setClipToOutline(true);
        title = ui.text("");
        title.setTextSize(shelf ? 20 : 15);
        title.setTypeface(null, Typeface.BOLD);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info = ui.dim("");
        play = ui.button("▶  Mainkan", Ui.ACCENT, new Runnable() {
            public void run() { playSelected(); }
        });
        play.setTextSize(17);
        play.setTypeface(null, Typeface.BOLD);
        play.setMinHeight(ui.dp(44));
        coverButton = ui.button("Ganti cover", new Runnable() {
            public void run() { coverMenu(); }
        });
        removeButton = ui.button("Hapus", new Runnable() {
            public void run() { confirmRemove(); }
        });
        LinearLayout words = ui.column();
        words.setGravity(Gravity.CENTER_VERTICAL);
        words.addView(title);
        words.addView(info);
        words.addView(ui.row(play));
        words.addView(ui.row(coverButton, removeButton));

        // di beranda konsol yang lebar, keterangan ada di samping pratinjau
        boolean beside = shelf && wide;
        LinearLayout stage = ui.column();
        stage.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(4));
        if (beside) {
            stage.setOrientation(LinearLayout.HORIZONTAL);
            stage.addView(preview, new LinearLayout.LayoutParams(0, Ui.MATCH, 3));
            words.setPadding(ui.dp(12), 0, 0, 0);
            // bisa digulung bila layar terlalu pendek untuk keterangan dan tombol
            ScrollView side = ui.scroll(words);
            side.setFillViewport(true);
            stage.addView(side, new LinearLayout.LayoutParams(0, Ui.MATCH, 2));
        } else {
            stage.addView(preview, ui.fill());
            words.setPadding(0, ui.dp(4), 0, 0);
            stage.addView(words, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        }

        LinearLayout root = ui.column();
        ui.backdrop(root, SkinStore.HOME, Ui.BACKGROUND);
        root.addView(header);
        if (shelf) {
            root.addView(stage, ui.fill());
            root.addView(area, new LinearLayout.LayoutParams(Ui.MATCH, ui.dp(116)));
        } else {
            LinearLayout body = ui.column();
            if (wide) {
                body.setOrientation(LinearLayout.HORIZONTAL);
                body.addView(area, new LinearLayout.LayoutParams(0, Ui.MATCH, 3));
                body.addView(stage, new LinearLayout.LayoutParams(0, Ui.MATCH, 2));
            } else {
                body.addView(stage, new LinearLayout.LayoutParams(Ui.MATCH, 0, 5));
                body.addView(area, new LinearLayout.LayoutParams(Ui.MATCH, 0, 5));
            }
            root.addView(body, ui.fill());
        }
        return root;
    }

    private void customizeMenu() {
        String[] items = { "Tema warna dan susunan beranda",
                "Tombol game: posisi, ukuran, dan skin", "Skin tampilan aplikasi" };
        new AlertDialog.Builder(this)
                .setTitle("Kustomisasi")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            appearanceDialog();
                        } else if (which == 1) {
                            preview.stop();
                            startActivity(new Intent(MainActivity.this, ButtonEditorActivity.class));
                        } else {
                            skinMenu();
                        }
                    }
                })
                .show();
    }

    private void skinMenu() {
        final int count = SkinStore.UI_SLOTS.length;
        String[] items = new String[count + 1];
        for (int i = 0; i < count; ++i) {
            items[i] = SkinStore.UI_LABELS[i]
                    + (SkinStore.has(this, SkinStore.UI_SLOTS[i]) ? "  ✔ terpasang" : "");
        }
        items[count] = "Hapus semua skin tampilan";
        new AlertDialog.Builder(this)
                .setTitle("Skin tampilan (ketuk untuk memilih gambar)")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == count) {
                            for (String slot : SkinStore.UI_SLOTS) SkinStore.delete(MainActivity.this, slot);
                            reload();
                        } else if (SkinStore.has(MainActivity.this, SkinStore.UI_SLOTS[which])) {
                            skinOptions(which);
                        } else {
                            pickSkin(SkinStore.UI_SLOTS[which]);
                        }
                    }
                })
                .show();
    }

    private void skinOptions(final int index) {
        new AlertDialog.Builder(this)
                .setTitle(SkinStore.UI_LABELS[index])
                .setItems(new String[] { "Ganti gambar", "Hapus skin" }, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            pickSkin(SkinStore.UI_SLOTS[index]);
                        } else {
                            SkinStore.delete(MainActivity.this, SkinStore.UI_SLOTS[index]);
                            reload();
                        }
                    }
                })
                .show();
    }

    private void pickSkin(String slot) {
        skinTarget = slot;
        pickFile("image/*", PICK_SKIN);
    }

    /** Membangun ulang tampilan setelah tema atau skin berubah. */
    private void reload() {
        preview.stop();
        recreate();
    }

    private void appearanceDialog() {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0);
        box.addView(ui.text("Warna tema"));
        final Spinner color = ui.spinner(Ui.theme, Ui.THEME_LABELS);
        box.addView(color);
        box.addView(ui.text("Tampilan daftar game"));
        final Spinner style = ui.spinner(Ui.layout, Ui.LAYOUT_LABELS);
        box.addView(style);
        // warna teks mengikuti tema dialog saat ini
        new AlertDialog.Builder(this)
                .setTitle("Tema")
                .setView(ui.scroll(box))
                .setPositiveButton("Pakai", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Ui.store(MainActivity.this, color.getSelectedItemPosition(),
                                style.getSelectedItemPosition());
                        reload();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // --- daftar dan pilihan ---

    private void refresh() {
        games = library.games();
        if (find(selected) == null) {
            // game dari folder yang belum disalin tidak dipilih otomatis
            selected = games.isEmpty() || !games.get(0).installed ? null : games.get(0).name;
        }
        empty.setVisibility(games.isEmpty() ? View.VISIBLE : View.GONE);
        rescan.setVisibility(library.hasFolder() ? View.VISIBLE : View.GONE);
        browser.setGames(games, selected);
        showSelected();
    }

    private Library.Game find(String name) {
        for (Library.Game game : games) {
            if (game.name.equals(name)) return game;
        }
        return null;
    }

    private void select(String name) {
        if (name.equals(selected)) return;
        selected = name;
        browser.select(name);
        showSelected();
    }

    private void showSelected() {
        Library.Game game = find(selected);
        int visible = game == null ? View.INVISIBLE : View.VISIBLE;
        play.setVisibility(visible);
        coverButton.setVisibility(visible);
        removeButton.setVisibility(visible);
        if (game == null) {
            preview.showStill(null);
            title.setText(games.isEmpty() ? "" : "Ketuk game untuk melihat pratinjau");
            info.setText("");
            return;
        }
        title.setText(game.title());
        preview.showStill(browser.cover(game.name));
        final String played = game.played == 0 ? "Belum pernah dimainkan" : "Terakhir dimainkan "
                + new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(game.played));
        info.setText(played);
        if (!active) return;
        Bitmap sheet = covers.clipSheet(game.name);
        if (sheet != null) {
            info.setText(played + "  •  cuplikan permainan terakhir");
            preview.playClip(sheet);
            return;
        }
        final String name = game.name;
        if (!game.installed) info.setText("Menyalin ROM dari folder...");
        prepare(name, new Ready() {
            public void run(File rom) {
                if (!active || launching || !name.equals(selected)) return;
                info.setText(played + "  •  demo dari awal, tanpa suara");
                preview.playDemo(rom);
            }
        });
    }

    private interface Ready {
        void run(File rom);
    }

    private interface Job {
        /** Dijalankan di thread latar; hasilnya dijalankan di thread UI. */
        Runnable run() throws IOException;
    }

    private void background(final Job job) {
        worker.execute(new Runnable() {
            @Override public void run() {
                Runnable done;
                try {
                    done = job.run();
                } catch (final IOException | SecurityException e) {
                    done = new Runnable() {
                        public void run() {
                            launching = false;
                            info.setText("Gagal: " + e.getMessage());
                            ui.toast("Gagal: " + e.getMessage());
                        }
                    };
                }
                final Runnable result = done;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!isDestroyed()) result.run();
                    }
                });
            }
        });
    }

    private void prepare(final String name, final Ready ready) {
        background(new Job() {
            public Runnable run() throws IOException {
                // lewati salinan bila pilihan sudah pindah sebelum giliran ini
                if (!name.equals(selected)) return new Runnable() { public void run() {} };
                final File rom = library.prepare(name);
                return new Runnable() {
                    public void run() { ready.run(rom); }
                };
            }
        });
    }

    private void playSelected() {
        final String name = selected;
        if (name == null || launching) return;
        launching = true;
        prepare(name, new Ready() {
            public void run(File rom) {
                if (!active || !name.equals(selected)) {
                    launching = false;
                    return;
                }
                preview.stop();
                Intent intent = new Intent(MainActivity.this, GameActivity.class);
                intent.putExtra(GameActivity.EXTRA_ROM, name);
                startActivity(intent);
            }
        });
    }

    private void confirmRemove() {
        final String name = selected;
        if (name == null) return;
        new AlertDialog.Builder(this)
                .setMessage("Hapus " + name + " dari daftar?\n\nFile asli Anda, save game, dan save state "
                        + "tidak dihapus. Untuk game dari folder, pilih ulang foldernya agar muncul lagi.")
                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        preview.stop();
                        library.remove(name);
                        selected = null;
                        refresh();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // --- cover ---

    private void coverMenu() {
        final String name = selected;
        if (name == null) return;
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        labels.add("Pilih gambar dari galeri");
        actions.add(new Runnable() {
            public void run() {
                coverTarget = name;
                pickFile("image/*", PICK_COVER);
            }
        });
        if (covers.hasLast(name)) {
            labels.add("Pakai layar terakhir dimainkan (tidak berubah lagi)");
            actions.add(new Runnable() {
                public void run() {
                    if (!covers.pinLast(name)) ui.toast("Gagal menyimpan cover");
                    refresh();
                }
            });
        }
        if (covers.hasCustom(name)) {
            labels.add("Otomatis: ikuti layar terakhir dimainkan");
            actions.add(new Runnable() {
                public void run() {
                    covers.reset(name);
                    refresh();
                }
            });
        }
        labels.add("Cara ambil cover dari dalam game");
        actions.add(new Runnable() {
            public void run() {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage("Saat bermain, berhenti di adegan yang diinginkan lalu buka "
                                + "MENU → State → Jadikan layar ini cover.")
                        .setPositiveButton("OK", null)
                        .show();
            }
        });
        new AlertDialog.Builder(this)
                .setTitle("Cover")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { actions.get(which).run(); }
                })
                .show();
    }

    // --- pemilih file ---

    private void pickFile(String type, int request) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(type);
        open(intent, request);
    }

    private void open(Intent intent, int request) {
        try {
            startActivityForResult(intent, request);
        } catch (android.content.ActivityNotFoundException e) {
            ui.toast("HP ini tidak punya pemilih file");
        }
    }

    private void scan() {
        info.setText("Membaca folder...");
        background(new Job() {
            public Runnable run() throws IOException {
                final int count = library.scan();
                return new Runnable() {
                    public void run() {
                        ui.toast(count == 0 ? "Tidak ada file .gba atau .zip di folder itu"
                                : count + " game ditemukan di folder");
                        refresh();
                    }
                };
            }
        });
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (request == PICK_FOLDER) {
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException e) {
                ui.toast("Izin folder tidak bisa disimpan");
            }
            library.setFolder(uri);
            scan();
        } else if (request == PICK_ROM) {
            ui.toast("Menyalin ROM...");
            background(new Job() {
                public Runnable run() throws IOException {
                    final String name = library.add(uri);
                    return new Runnable() {
                        public void run() {
                            ui.toast("Ditambahkan: " + name);
                            selected = name;
                            refresh();
                        }
                    };
                }
            });
        } else if (request == PICK_SKIN && skinTarget != null) {
            final String slot = skinTarget;
            background(new Job() {
                public Runnable run() throws IOException {
                    SkinStore.importImage(getApplicationContext(), slot, uri);
                    return new Runnable() {
                        public void run() {
                            ui.toast("Skin dipasang");
                            reload();
                        }
                    };
                }
            });
        } else if (request == PICK_COVER && coverTarget != null) {
            final String game = coverTarget;
            background(new Job() {
                public Runnable run() throws IOException {
                    covers.set(game, uri);
                    return new Runnable() {
                        public void run() { refresh(); }
                    };
                }
            });
        }
    }
}
