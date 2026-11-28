package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Daftar game: ROM yang sudah ada di aplikasi ditambah isi folder pilihan.
 * ROM dari folder baru disalin saat pertama kali dipilih. Nama game menjadi kunci
 * untuk save, state, alamat tersimpan, dan cover.
 */
final class Library {
    private static final int MAX_DEPTH = 4, MAX_GAMES = 2000;

    static final class Game {
        final String name;
        final boolean installed;
        final long played; // 0 bila belum pernah
        Game(String name, boolean installed, long played) {
            this.name = name;
            this.installed = installed;
            this.played = played;
        }
        String title() {
            return name.substring(0, name.length() - 4);
        }
    }

    private final Context context;
    private final SharedPreferences prefs;

    Library(Context context) {
        this.context = context.getApplicationContext();
        prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE);
    }

    static File romFile(Context context, String name) {
        File dir = new File(context.getFilesDir(), "roms");
        if (!dir.isDirectory()) dir.mkdirs();
        return new File(dir, name);
    }

    static void markPlayed(Context context, String name) {
        context.getSharedPreferences("library", Context.MODE_PRIVATE).edit()
                .putLong("played:" + name, System.currentTimeMillis()).apply();
    }

    boolean hasFolder() {
        return prefs.getString("folder", null) != null;
    }

    /** Nama game dari folder beserta lokasinya. */
    private JSONObject sources() {
        try {
            return new JSONObject(prefs.getString("sources", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private Set<String> hidden() {
        return new HashSet<>(prefs.getStringSet("hidden", Collections.<String>emptySet()));
    }

    /** Yang terakhir dimainkan di depan, sisanya menurut nama. */
    List<Game> games() {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        String[] local = romFile(context, "x").getParentFile().list();
        if (local != null) {
            for (String name : local) {
                if (name.endsWith(".gba")) names.add(name);
            }
        }
        Set<String> hidden = hidden();
        for (Iterator<String> i = sources().keys(); i.hasNext(); ) {
            String name = i.next();
            if (!hidden.contains(name)) names.add(name);
        }
        List<Game> games = new ArrayList<>();
        for (String name : names) {
            games.add(new Game(name, romFile(context, name).isFile(), prefs.getLong("played:" + name, 0)));
        }
        Collections.sort(games, new Comparator<Game>() { // stabil, jadi urutan nama tetap
            @Override public int compare(Game a, Game b) {
                return Long.compare(b.played, a.played);
            }
        });
        return games;
    }

    void setFolder(Uri tree) {
        prefs.edit().putString("folder", tree.toString()).remove("sources").remove("hidden").apply();
    }

    /** Membaca ulang isi folder; mengembalikan jumlah game. Jangan dipanggil di thread UI. */
    int scan() throws IOException {
        String folder = prefs.getString("folder", null);
        if (folder == null) throw new IOException("folder belum dipilih");
        Uri tree = Uri.parse(folder);
        JSONObject found = new JSONObject();
        try {
            scan(tree, DocumentsContract.getTreeDocumentId(tree), 0, found);
        } catch (RuntimeException | JSONException e) {
            throw new IOException("folder tidak bisa dibaca, pilih ulang foldernya");
        }
        prefs.edit().putString("sources", found.toString()).apply();
        return found.length();
    }

    private void scan(Uri tree, String id, int depth, JSONObject found) throws IOException, JSONException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
        List<String> folders = new ArrayList<>();
        try (Cursor c = context.getContentResolver().query(children, new String[] {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE }, null, null, null)) {
            if (c == null) throw new IOException("folder tidak bisa dibaca");
            while (c.moveToNext() && found.length() < MAX_GAMES) {
                String child = c.getString(0), file = c.getString(1);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                    folders.add(child);
                    continue;
                }
                String name = file == null ? null : RomFiles.gameName(file);
                if (name == null || found.has(name)) continue;
                JSONObject source = new JSONObject();
                source.put("uri", DocumentsContract.buildDocumentUriUsingTree(tree, child).toString());
                source.put("zip", RomFiles.isZip(file));
                found.put(name, source);
            }
        }
        if (depth < MAX_DEPTH) {
            for (String child : folders) scan(tree, child, depth + 1, found);
        }
    }

    /** Memastikan ROM ada di aplikasi. Jangan dipanggil di thread UI. */
    synchronized File prepare(String name) throws IOException {
        File rom = romFile(context, name);
        if (rom.isFile()) return rom;
        JSONObject source = sources().optJSONObject(name);
        if (source == null) throw new IOException("sumber ROM tidak ditemukan");
        copy(Uri.parse(source.optString("uri")), source.optBoolean("zip"), rom);
        return rom;
    }

    /** Menambah satu file .gba atau .zip; mengembalikan nama game. Jangan dipanggil di thread UI. */
    synchronized String add(Uri uri) throws IOException {
        String file = "game.gba";
        try (Cursor c = context.getContentResolver().query(uri,
                new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) file = c.getString(0);
        }
        String name = RomFiles.gameName(file);
        if (name == null) throw new IOException("pilih file .gba atau .zip");
        copy(uri, RomFiles.isZip(file), romFile(context, name));
        Set<String> hidden = hidden();
        if (hidden.remove(name)) prefs.edit().putStringSet("hidden", hidden).apply();
        return name;
    }

    private void copy(Uri uri, boolean zip, File target) throws IOException {
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("file tidak bisa dibuka");
            RomFiles.install(in, zip, target);
        } catch (SecurityException | IllegalArgumentException e) {
            throw new IOException("tidak ada izin membaca file, pilih ulang foldernya");
        }
    }

    /** Menghapus salinan di aplikasi dan menyembunyikan dari daftar. File asli dan save tetap ada. */
    synchronized void remove(String name) {
        romFile(context, name).delete();
        if (sources().has(name)) {
            Set<String> hidden = hidden();
            hidden.add(name);
            prefs.edit().putStringSet("hidden", hidden).apply();
        }
    }
}
