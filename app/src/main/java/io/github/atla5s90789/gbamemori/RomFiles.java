package io.github.atla5s90789.gbamemori;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Nama dan penyalinan file ROM, termasuk dari ZIP. Tanpa kelas Android agar bisa diuji. */
final class RomFiles {
    static final long MAX_ROM = 32L * 1024 * 1024;

    private RomFiles() {}

    static boolean isZip(String fileName) {
        return fileName.toLowerCase(Locale.ROOT).endsWith(".zip");
    }

    /** Nama game di aplikasi ("Nama.gba") untuk file .gba atau .zip; null untuk file lain. */
    static String gameName(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".gba") && !lower.endsWith(".zip")) return null;
        String base = fileName.substring(0, fileName.length() - 4).replaceAll("[\\\\/:*?\"<>|]", "_");
        return base.trim().isEmpty() ? null : base + ".gba";
    }

    /** Menyalin ROM ke target. Untuk ZIP, diambil file .gba pertama di dalamnya. */
    static void install(InputStream source, boolean zip, File target) throws IOException {
        File temp = new File(target.getPath() + ".tmp");
        try {
            if (zip) {
                ZipInputStream entries = new ZipInputStream(source);
                ZipEntry entry;
                do {
                    entry = entries.getNextEntry();
                    if (entry == null) throw new IOException("tidak ada file .gba di dalam ZIP");
                } while (entry.isDirectory() || !entry.getName().toLowerCase(Locale.ROOT).endsWith(".gba"));
                // nama di dalam ZIP tidak dipakai sebagai lokasi file
                copy(entries, temp);
            } else {
                copy(source, temp);
            }
            if (!temp.renameTo(target)) throw new IOException("ROM tidak bisa disimpan");
        } finally {
            if (temp.exists()) temp.delete();
        }
    }

    private static void copy(InputStream in, File file) throws IOException {
        byte[] header = new byte[0xC0];
        long total = 0;
        try (OutputStream out = new FileOutputStream(file)) {
            byte[] buffer = new byte[65536];
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (total < header.length) {
                    System.arraycopy(buffer, 0, header, (int) total, (int) Math.min(n, header.length - total));
                }
                total += n;
                if (total > MAX_ROM) throw new IOException("lebih besar dari 32 MB");
                out.write(buffer, 0, n);
            }
        }
        if (total < header.length || (header[0xB2] & 0xFF) != 0x96) throw new IOException("bukan ROM GBA");
    }
}
