package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
    private static final int PICK_ROM = 1, PICK_FOLDER = 2, PICK_COVER = 3;

    private Ui ui;
    private Library library;
    private Covers covers;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    private List<Library.Game> games = new ArrayList<>();
    private BaseAdapter adapter;
    private TextView empty, title, info, rescan, play, coverButton, removeButton;
    private PreviewView preview;
    private volatile String selected; // juga dibaca thread latar
    private String coverTarget;
    private boolean active, launching;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        library = new Library(this);
        covers = new Covers(this);
        if (state != null) {
            selected = state.getString("selected");
            coverTarget = state.getString("coverTarget");
        }
        setContentView(layout());
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("selected", selected);
        state.putString("coverTarget", coverTarget);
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

    private View layout() {
        DisplayMetrics screen = getResources().getDisplayMetrics();
        boolean wide = screen.widthPixels > screen.heightPixels;

        LinearLayout list = ui.column();
        TextView addFile = ui.button("+ File (.gba/.zip)", new Runnable() {
            public void run() { pickFile("*/*", PICK_ROM); }
        });
        TextView addFolder = ui.button("Pilih folder ROM", new Runnable() {
            public void run() { open(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), PICK_FOLDER); }
        });
        rescan = ui.button("↻ Pindai", new Runnable() {
            public void run() { scan(); }
        });
        list.addView(ui.row(addFile, addFolder, rescan));
        FrameLayout area = new FrameLayout(this);
        GridView grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(ui.dp(112));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = adapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                select(games.get(position).name);
            }
        });
        area.addView(grid, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        empty = ui.dim("Belum ada game.\nPilih folder ROM atau tambah satu file.\n"
                + "Pakai homebrew atau dump dari kartu milik Anda.");
        empty.setTextSize(13);
        empty.setGravity(Gravity.CENTER);
        area.addView(empty, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        list.addView(area, ui.fill());

        LinearLayout detail = ui.column();
        detail.setPadding(ui.dp(6), ui.dp(4), ui.dp(6), ui.dp(4));
        detail.setBackgroundColor(Ui.BAR);
        preview = new PreviewView(this);
        detail.addView(preview, ui.fill());
        title = ui.text("");
        title.setTypeface(null, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        detail.addView(title);
        info = ui.dim("");
        detail.addView(info);
        play = ui.button("▶  Mainkan", Ui.ACCENT, new Runnable() {
            public void run() { playSelected(); }
        });
        play.setTextSize(16);
        detail.addView(ui.row(play));
        coverButton = ui.button("Ganti cover", new Runnable() {
            public void run() { coverMenu(); }
        });
        removeButton = ui.button("Hapus dari daftar", new Runnable() {
            public void run() { confirmRemove(); }
        });
        detail.addView(ui.row(coverButton, removeButton));

        LinearLayout root = ui.column();
        root.setBackgroundColor(Ui.BACKGROUND);
        if (wide) {
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.addView(list, new LinearLayout.LayoutParams(0, Ui.MATCH, 3));
            root.addView(detail, new LinearLayout.LayoutParams(0, Ui.MATCH, 2));
        } else {
            root.addView(detail, new LinearLayout.LayoutParams(Ui.MATCH, 0, 5));
            root.addView(list, new LinearLayout.LayoutParams(Ui.MATCH, 0, 6));
        }
        return root;
    }

    private BaseAdapter adapter() {
        return new BaseAdapter() {
            @Override public int getCount() { return games.size(); }
            @Override public Object getItem(int position) { return games.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override public View getView(int position, View old, ViewGroup parent) {
                Cell cell = old == null ? new Cell() : (Cell) old.getTag();
                Library.Game game = games.get(position);
                Bitmap image = cover(game.name);
                if (image == null) {
                    cell.image.setImageDrawable(null);
                } else {
                    BitmapDrawable drawable = new BitmapDrawable(getResources(), image);
                    drawable.setFilterBitmap(image.getWidth() != 240); // layar GBA tetap tajam
                    cell.image.setImageDrawable(drawable);
                }
                cell.letter.setText(image == null ? game.title().substring(0, 1).toUpperCase(Locale.ROOT) : "");
                cell.name.setText(game.title());
                cell.view.setBackground(ui.shape(
                        game.name.equals(selected) ? Ui.ACCENT : Ui.BAR, 6));
                return cell.view;
            }
        };
    }

    private final class Cell {
        final LinearLayout view = ui.column();
        final ImageView image = new ImageView(MainActivity.this);
        final TextView letter = ui.dim("");
        final TextView name = ui.text("");

        Cell() {
            view.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
            view.setLayoutParams(new AbsListView.LayoutParams(Ui.MATCH, Ui.WRAP));
            FrameLayout frame = new FrameLayout(MainActivity.this);
            frame.setBackgroundColor(0xFF000000);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            frame.addView(image, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            letter.setTextSize(30);
            letter.setGravity(Gravity.CENTER);
            frame.addView(letter, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            view.addView(frame, new LinearLayout.LayoutParams(Ui.MATCH, ui.dp(80)));
            name.setTextSize(11);
            name.setLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            view.addView(name);
            view.setTag(this);
        }
    }

    private Bitmap cover(String game) {
        File file = covers.file(game);
        if (file == null) return null;
        String key = file.getPath() + ":" + file.lastModified() + ":" + file.length();
        Bitmap image = images.get(key);
        if (image == null) {
            image = BitmapFactory.decodeFile(file.getPath());
            if (image != null) images.put(key, image);
        }
        return image;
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
        adapter.notifyDataSetChanged();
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
        adapter.notifyDataSetChanged();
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
        preview.showStill(cover(game.name));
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
