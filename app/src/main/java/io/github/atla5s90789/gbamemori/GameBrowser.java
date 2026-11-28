package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Deretan cover game: rak yang digeser ke samping, atau kisi yang digeser ke bawah. */
final class GameBrowser {
    interface OnPick {
        void pick(String name);
    }

    private static final int SHELF_WIDTH = 108, SHELF_IMAGE = 72, GRID_IMAGE = 80;
    // warna cover pengganti untuk game yang belum punya gambar
    private static final int[][] PLACEHOLDERS = {
        { 0xFF5B6EE1, 0xFF2E3A87 }, { 0xFF2FA58E, 0xFF175A4E }, { 0xFFD9804B, 0xFF7E3F1E },
        { 0xFF9B66C9, 0xFF52307A }, { 0xFFC75C7A, 0xFF722C42 }, { 0xFF5E8FA8, 0xFF2D4A5A },
    };

    private final Activity activity;
    private final Ui ui;
    private final Covers covers;
    private final OnPick listener;
    private final boolean shelf;
    private final LruCache<String, Bitmap> images = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    private List<Library.Game> games = new ArrayList<>();
    private String selected;
    private HorizontalScrollView scroller;
    private LinearLayout row;
    private final List<Cell> cells = new ArrayList<>(); // hanya untuk rak
    private BaseAdapter adapter;                        // hanya untuk kisi

    GameBrowser(Activity activity, Covers covers, boolean shelf, OnPick listener) {
        this.activity = activity;
        this.covers = covers;
        this.shelf = shelf;
        this.listener = listener;
        ui = new Ui(activity);
    }

    View view() {
        return shelf ? shelfView() : gridView();
    }

    /** Memuat ulang daftar, misalnya setelah isi atau cover berubah. */
    void setGames(List<Library.Game> list, String name) {
        games = list;
        selected = name;
        if (!shelf) {
            adapter.notifyDataSetChanged();
            return;
        }
        row.removeAllViews();
        cells.clear();
        for (final Library.Game game : games) {
            Cell cell = new Cell(SHELF_IMAGE);
            cell.game = game;
            cell.view.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { listener.pick(game.name); }
            });
            cell.name.setText(game.title());
            cell.name.setSingleLine(true);
            cells.add(cell);
            row.addView(cell.view, new LinearLayout.LayoutParams(ui.dp(SHELF_WIDTH), Ui.WRAP));
            mark(cell);
        }
        row.post(new Runnable() {
            @Override public void run() {
                reveal();
                loadVisible();
            }
        });
    }

    void select(String name) {
        selected = name;
        if (!shelf) {
            adapter.notifyDataSetChanged();
            return;
        }
        for (Cell cell : cells) mark(cell);
        reveal();
    }

    // --- rak ---

    private View shelfView() {
        scroller = new HorizontalScrollView(activity) {
            @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                if (changed) post(new Runnable() {
                    @Override public void run() { loadVisible(); }
                });
            }
        };
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        row = ui.line();
        row.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(2));
        scroller.addView(row);
        scroller.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int oldX, int oldY) { loadVisible(); }
        });
        return scroller;
    }

    private void mark(Cell cell) {
        boolean on = cell.game.name.equals(selected);
        // yang terpilih terangkat, terang, dan bergaris bawah
        cell.view.setTranslationY(on ? -ui.dp(4) : 0);
        cell.view.setAlpha(on ? 1f : Ui.light() ? 0.92f : 0.75f);
        cell.bar.setBackground(ui.shape(on ? Ui.ACCENT : 0, 2));
        cell.name.setTextColor(on ? Ui.TEXT : Ui.DIM);
        cell.name.setTypeface(null, on ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void reveal() {
        for (Cell cell : cells) {
            if (cell.game.name.equals(selected)) {
                scroller.smoothScrollTo(
                        cell.view.getLeft() - (scroller.getWidth() - cell.view.getWidth()) / 2, 0);
                return;
            }
        }
    }

    /** Gambar hanya dipasang pada cover di sekitar layar agar hemat memori. */
    private void loadVisible() {
        int width = scroller.getWidth();
        int from = scroller.getScrollX() - width, to = scroller.getScrollX() + 2 * width;
        for (Cell cell : cells) {
            boolean near = cell.view.getRight() >= from && cell.view.getLeft() <= to;
            if (near && !cell.loaded) show(cell, cell.game);
            else if (!near && cell.loaded) {
                cell.image.setImageDrawable(null);
                cell.loaded = false;
            }
        }
    }

    // --- kisi ---

    private View gridView() {
        GridView grid = new GridView(activity);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(ui.dp(112));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return games.size(); }
            @Override public Object getItem(int position) { return games.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override public View getView(int position, View old, ViewGroup parent) {
                Cell cell;
                if (old == null) {
                    cell = new Cell(GRID_IMAGE);
                    cell.view.setLayoutParams(new AbsListView.LayoutParams(Ui.MATCH, Ui.WRAP));
                    cell.name.setLines(2);
                } else {
                    cell = (Cell) old.getTag();
                }
                Library.Game game = games.get(position);
                show(cell, game);
                cell.name.setText(game.title());
                boolean on = game.name.equals(selected);
                cell.bar.setBackground(ui.shape(on ? Ui.ACCENT : 0, 2));
                cell.view.setBackground(ui.shape(on ? Ui.KEY : Ui.BAR, 10));
                return cell.view;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int position, long id) {
                listener.pick(games.get(position).name);
            }
        });
        return grid;
    }

    // --- cover ---

    private final class Cell {
        final LinearLayout view = ui.column();
        final FrameLayout frame = new FrameLayout(activity);
        final ImageView image = new ImageView(activity);
        final TextView letter = ui.text("");
        final TextView name = ui.text("");
        final View bar = new View(activity);
        Library.Game game;
        boolean loaded;

        Cell(int imageHeight) {
            view.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(2));
            frame.setBackground(ui.shape(0xFF000000, 8));
            frame.setClipToOutline(true); // sudut cover ikut membulat
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(image, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            letter.setTextSize(28);
            letter.setTextColor(0xFFFFFFFF);
            letter.setTypeface(null, Typeface.BOLD);
            letter.setGravity(Gravity.CENTER);
            frame.addView(letter, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
            view.addView(frame, new LinearLayout.LayoutParams(Ui.MATCH, ui.dp(imageHeight)));
            name.setTextSize(11);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            view.addView(name);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ui.dp(32), ui.dp(3));
            p.gravity = Gravity.CENTER_HORIZONTAL;
            view.addView(bar, p);
            view.setTag(this);
        }
    }

    private void show(Cell cell, Library.Game game) {
        cell.loaded = true;
        Bitmap picture = cover(game.name);
        if (picture == null) {
            cell.image.setImageDrawable(null);
            int[] colors = PLACEHOLDERS[(game.name.hashCode() & 0x7FFFFFFF) % PLACEHOLDERS.length];
            GradientDrawable back = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
            back.setCornerRadius(ui.dp(8));
            cell.frame.setBackground(back);
            cell.letter.setText(game.title().substring(0, 1).toUpperCase(Locale.ROOT));
        } else {
            BitmapDrawable drawable = new BitmapDrawable(activity.getResources(), picture);
            drawable.setFilterBitmap(picture.getWidth() != 240); // layar GBA tetap tajam
            cell.image.setImageDrawable(drawable);
            cell.frame.setBackground(ui.shape(0xFF000000, 8));
            cell.letter.setText("");
        }
    }

    Bitmap cover(String game) {
        File file = covers.file(game);
        if (file == null) return null;
        String key = file.getPath() + ":" + file.lastModified() + ":" + file.length();
        Bitmap picture = images.get(key);
        if (picture == null) {
            picture = BitmapFactory.decodeFile(file.getPath());
            if (picture != null) images.put(key, picture);
        }
        return picture;
    }
}
