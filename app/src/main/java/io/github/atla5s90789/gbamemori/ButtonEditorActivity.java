package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;

/** Mengatur posisi, ukuran, dan skin tombol game tanpa menjalankan game. */
public class ButtonEditorActivity extends Activity implements TouchPad.Listener, TouchPad.EditListener {
    private static final int PICK_SKIN = 1;
    private static final float STEP = 0.1f;

    private Ui ui;
    private Settings settings;
    private PadLayout layout;
    private TouchPad pad;
    private LinearLayout panel;
    private TextView heading, hide, downSkin, removeSkin;
    private View[] needSelection;
    private String chosen, pendingSlot;
    private boolean panelBelow;

    @Override
    protected void onCreate(Bundle state) {
        Ui.load(this);
        if (Ui.light()) setTheme(android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
        super.onCreate(state);
        ui = new Ui(this);
        settings = new Settings(this);
        layout = SkinStore.padLayout(this);
        if (state != null) {
            chosen = state.getString("chosen");
            pendingSlot = state.getString("pendingSlot");
        }

        pad = new TouchPad(this, this);
        pad.setPadLayout(layout);
        // tombol turbo selalu ditampilkan di editor agar bisa diatur
        pad.setStyle(settings.theme, settings.opacityValue(), true);
        SkinStore.applySkins(this, pad);
        pad.setEditor(this);

        FrameLayout root = new FrameLayout(this);
        ViewGroup.LayoutParams full = new ViewGroup.LayoutParams(Ui.MATCH, Ui.MATCH);
        root.addView(new Screen(this), full);
        root.addView(pad, full);
        panel = panel();
        root.addView(panel, panelPosition());
        setContentView(root);
        pad.choose(chosen);
        update();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("chosen", chosen);
        state.putString("pendingSlot", pendingSlot);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // ukuran layar harus sama dengan saat bermain
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    /** Tiruan layar game sebagai acuan penempatan. */
    private static final class Screen extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        private final Rect area = new Rect();
        private final Bitmap backdrop;

        Screen(Context context) {
            super(context);
            backdrop = SkinStore.load(context, SkinStore.GAME);
        }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            canvas.drawColor(0xFF000000);
            if (backdrop != null) {
                canvas.drawBitmap(backdrop, SkinStore.centerCrop(backdrop, w, h), new Rect(0, 0, w, h), paint);
            }
            float scale = Math.min(w / 240f, h / 160f);
            int gw = Math.round(240 * scale), gh = Math.round(160 * scale);
            area.set((w - gw) / 2, (h - gh) / 2, (w + gw) / 2, (h + gh) / 2);
            paint.setColor(0xFF2E4A66);
            canvas.drawRect(area, paint);
            paint.setColor(0x90FFFFFF);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(h * 0.045f);
            canvas.drawText("Area layar game", w / 2f, h * 0.6f, paint);
        }
    }

    // --- panel ---

    private LinearLayout panel() {
        LinearLayout box = ui.column();
        box.setBackground(ui.shape(0xF0000000 | (Ui.BAR & 0xFFFFFF), 12));
        box.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
        heading = ui.text("");
        heading.setGravity(Gravity.CENTER);
        box.addView(heading);
        TextView smaller = ui.button("−  Kecil", new Runnable() {
            public void run() { resize(-STEP); }
        });
        TextView bigger = ui.button("+  Besar", new Runnable() {
            public void run() { resize(STEP); }
        });
        hide = ui.button("Sembunyikan", new Runnable() {
            public void run() { toggleHidden(); }
        });
        box.addView(ui.row(smaller, bigger, hide));
        TextView skin = ui.button("Skin…", new Runnable() {
            public void run() { pick(false); }
        });
        downSkin = ui.button("Skin ditekan…", new Runnable() {
            public void run() { pick(true); }
        });
        removeSkin = ui.button("Hapus skin", new Runnable() {
            public void run() { removeSkins(); }
        });
        box.addView(ui.row(skin, downSkin, removeSkin));
        TextView resetOne = ui.button("Reset tombol", new Runnable() {
            public void run() {
                layout.reset(chosen);
                changed();
            }
        });
        TextView resetAll = ui.button("Reset semua", new Runnable() {
            public void run() { confirmResetAll(); }
        });
        TextView move = ui.button("⇅ Panel", new Runnable() {
            public void run() {
                panelBelow = !panelBelow;
                panel.setLayoutParams(panelPosition());
            }
        });
        TextView done = ui.button("✔ Selesai", Ui.ACCENT, new Runnable() {
            public void run() { finish(); }
        });
        box.addView(ui.row(resetOne, resetAll, move, done));
        needSelection = new View[] { smaller, bigger, hide, skin, downSkin, removeSkin, resetOne };
        return box;
    }

    private FrameLayout.LayoutParams panelPosition() {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(ui.dp(350), Ui.WRAP,
                Gravity.CENTER_HORIZONTAL | (panelBelow ? Gravity.BOTTOM : Gravity.TOP));
        p.setMargins(0, ui.dp(4), 0, ui.dp(4));
        return p;
    }

    private static String name(String id) {
        if (id.equals(TouchPad.DPAD)) return "Tombol arah";
        if (id.startsWith("TURBO_")) return "Turbo " + id.substring(6);
        return "Tombol " + id;
    }

    private boolean hasPressedLook(String id) {
        // tombol perintah tidak punya keadaan ditekan; salib memakai sorotan panah
        return !id.equals(TouchPad.DPAD) && !id.equals("CEPAT") && !id.equals("REWIND")
                && !id.equals("SIMPAN") && !id.equals("MUAT") && !id.equals("MENU");
    }

    private void update() {
        for (View v : needSelection) {
            v.setEnabled(chosen != null);
            v.setAlpha(chosen != null ? 1f : 0.4f);
        }
        if (chosen == null) {
            heading.setText("Ketuk tombol untuk memilih, geser untuk memindahkan\nSkin: "
                    + SkinStore.label(SkinStore.active(this, SkinStore.PAD_KIND)));
            hide.setText("Sembunyikan");
            return;
        }
        PadLayout.Spot spot = layout.find(chosen);
        boolean hidden = spot != null && spot.hidden;
        String turbo = chosen.startsWith("TURBO_") && !settings.turbo ? " (turbo belum diaktifkan)" : "";
        heading.setText(name(chosen) + "  •  " + Math.round((spot == null ? 1 : spot.scale) * 100) + "%"
                + (hidden ? "  •  tersembunyi" : "") + turbo);
        hide.setText(hidden ? "Tampilkan" : "Sembunyikan");
        if (chosen.equals("MENU")) disable(hide);
        if (!hasPressedLook(chosen)) disable(downSkin);
        if (!SkinStore.has(this, SkinStore.pad(chosen, false))
                && !SkinStore.has(this, SkinStore.pad(chosen, true))) {
            disable(removeSkin);
        }
    }

    private static void disable(View v) {
        v.setEnabled(false);
        v.setAlpha(0.4f);
    }

    // --- tindakan ---

    private void changed() {
        SkinStore.savePadLayout(this, layout);
        pad.refreshLayout();
        update();
    }

    private void resize(float step) {
        if (chosen == null) return;
        PadLayout.Spot spot = layout.edit(chosen);
        spot.scale = PadLayout.clampScale(Math.round((spot.scale + step) * 10) / 10f);
        changed();
    }

    private void toggleHidden() {
        if (chosen == null) return;
        PadLayout.Spot spot = layout.edit(chosen);
        spot.hidden = !spot.hidden;
        changed();
    }

    private void pick(boolean down) {
        if (chosen == null) return;
        pendingSlot = SkinStore.pad(chosen, down);
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, PICK_SKIN);
        } catch (android.content.ActivityNotFoundException e) {
            ui.toast("HP ini tidak punya pemilih file");
        }
    }

    private void removeSkins() {
        if (chosen == null) return;
        String before = SkinStore.active(this, SkinStore.PAD_KIND);
        try {
            SkinStore.delete(this, SkinStore.pad(chosen, false));
            SkinStore.delete(this, SkinStore.pad(chosen, true));
        } catch (IOException e) {
            ui.toast("Gagal: " + e.getMessage());
        }
        tellCopy(before);
        SkinStore.applySkins(this, pad);
        update();
    }

    /** Memberi tahu bila perubahan membuat paket disalin ke Slot Saya. */
    private void tellCopy(String before) {
        String now = SkinStore.active(this, SkinStore.PAD_KIND);
        if (!now.equals(before)) {
            ui.toast("Perubahan disimpan di " + SkinStore.label(now)
                    + (SkinStore.isPack(before) ? " (salinan " + SkinStore.label(before) + ")" : ""));
        }
    }

    private void confirmResetAll() {
        new AlertDialog.Builder(this)
                .setTitle("Reset semua tombol?")
                .setItems(new String[] { "Posisi, ukuran, dan tampil/sembunyi",
                        "Semuanya, dan lepas skin tombol" }, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        layout.resetAll();
                        if (which == 1) {
                            // gambar di Slot Saya tidak dihapus, hanya dilepas
                            SkinStore.use(ButtonEditorActivity.this, SkinStore.PAD_KIND, SkinStore.NONE);
                            SkinStore.applySkins(ButtonEditorActivity.this, pad);
                        }
                        changed();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_SKIN || result != RESULT_OK || data == null || data.getData() == null
                || pendingSlot == null) {
            return;
        }
        final Uri uri = data.getData();
        final String slot = pendingSlot;
        final String before = SkinStore.active(this, SkinStore.PAD_KIND);
        new Thread(new Runnable() {
            @Override public void run() {
                String problem = null;
                try {
                    SkinStore.importImage(getApplicationContext(), slot, uri);
                } catch (IOException e) {
                    problem = e.getMessage();
                }
                final String failure = problem;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isDestroyed()) return;
                        if (failure != null) ui.toast("Gagal: " + failure);
                        else tellCopy(before);
                        SkinStore.applySkins(ButtonEditorActivity.this, pad);
                        update();
                    }
                });
            }
        }).start();
    }

    @Override
    public void onEdit(String id, boolean moved) {
        chosen = id;
        if (moved) SkinStore.savePadLayout(this, layout);
        update();
    }

    // tidak dipakai dalam mode editor
    @Override public void onKeys(int keys) {}
    @Override public void onCommand(int command) {}
}
