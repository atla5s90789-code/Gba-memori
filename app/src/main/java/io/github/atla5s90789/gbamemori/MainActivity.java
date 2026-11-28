package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;

/** Daftar ROM yang sudah diimpor dan tombol untuk menambah ROM. */
public class MainActivity extends Activity {
    private static final int PICK_ROM = 1;
    private static final long MAX_ROM = 32L * 1024 * 1024;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        list.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private File romDir() {
        File dir = new File(getFilesDir(), "roms");
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    private void refresh() {
        list.removeAllViews();
        Button add = new Button(this);
        add.setText("Tambah ROM (.gba)");
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                startActivityForResult(intent, PICK_ROM);
            }
        });
        list.addView(add);

        File[] roms = romDir().listFiles();
        if (roms == null) roms = new File[0];
        Arrays.sort(roms);
        int shown = 0;
        for (final File rom : roms) {
            if (!rom.getName().endsWith(".gba")) continue;
            ++shown;
            Button play = new Button(this);
            play.setAllCaps(false);
            play.setText(rom.getName());
            play.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, GameActivity.class);
                    intent.putExtra(GameActivity.EXTRA_ROM, rom.getName());
                    startActivity(intent);
                }
            });
            play.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    confirmDelete(rom);
                    return true;
                }
            });
            list.addView(play);
        }
        TextView hint = new TextView(this);
        hint.setText(shown == 0
                ? "Belum ada ROM. Pakai homebrew atau dump dari kartu milik Anda."
                : "Tekan lama untuk menghapus ROM dari aplikasi. Save game tidak ikut dihapus.");
        list.addView(hint);
    }

    private void confirmDelete(final File rom) {
        new AlertDialog.Builder(this)
                .setMessage("Hapus " + rom.getName() + " dari aplikasi?")
                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        rom.delete();
                        refresh();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_ROM || result != RESULT_OK || data == null) return;
        final Uri uri = data.getData();
        toast("Menyalin ROM...");
        new Thread(new Runnable() {
            @Override public void run() {
                String message;
                try {
                    message = "Ditambahkan: " + importRom(uri);
                } catch (IOException | SecurityException e) {
                    message = "Gagal: " + e.getMessage();
                }
                final String done = message;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        toast(done);
                        refresh();
                    }
                });
            }
        }).start();
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri,
                new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        }
        return "game.gba";
    }

    private String importRom(Uri uri) throws IOException {
        String name = displayName(uri).replaceAll("[\\\\/:*?\"<>|]", "_");
        if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".gba")) {
            throw new IOException("pilih file .gba (ekstrak dulu kalau masih zip)");
        }
        name = name.substring(0, name.length() - 4) + ".gba";
        File temp = new File(romDir(), "import.tmp");
        try {
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(temp)) {
                if (in == null) throw new IOException("file tidak bisa dibuka");
                byte[] buffer = new byte[65536];
                long total = 0;
                int n;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > MAX_ROM) throw new IOException("lebih besar dari 32 MB");
                    out.write(buffer, 0, n);
                }
            }
            try (InputStream in = new FileInputStream(temp)) {
                byte[] header = new byte[0xC0];
                int got = 0, n;
                while (got < header.length && (n = in.read(header, got, header.length - got)) != -1) got += n;
                if (got < header.length || (header[0xB2] & 0xFF) != 0x96) {
                    throw new IOException("bukan ROM GBA");
                }
            }
            if (!temp.renameTo(new File(romDir(), name))) throw new IOException("ROM tidak bisa disimpan");
        } finally {
            if (temp.exists()) temp.delete();
        }
        return name;
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
