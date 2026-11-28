package io.github.atla5s90789.gbamemori;

import java.util.Locale;

/** Membaca dan menulis angka sesuai lebar (byte) dan tanda. */
final class Values {
    private Values() {}

    /** Desimal atau heksadesimal (0x..). Melempar NumberFormatException bila tidak sah. */
    static long parse(String text, int bytes, boolean signed) {
        String s = text.trim();
        boolean negative = s.startsWith("-");
        if (negative) s = s.substring(1);
        boolean hex = s.startsWith("0x") || s.startsWith("0X");
        if (hex) s = s.substring(2);
        if (s.startsWith("-") || s.startsWith("+")) throw new NumberFormatException(text);
        long v = Long.parseLong(s, hex ? 16 : 10);
        if (negative) v = -v;
        long span = 1L << (8 * bytes);
        long min = signed ? -span / 2 : 0;
        long max = signed ? span / 2 - 1 : span - 1;
        if (v < min || v > max) throw new NumberFormatException(text);
        return v;
    }

    /** Mengubah nilai mentah tanpa tanda menjadi nilai yang ditampilkan. */
    static long show(long raw, int bytes, boolean signed) {
        long span = 1L << (8 * bytes);
        return signed && raw >= span / 2 ? raw - span : raw;
    }

    static String address(long address) {
        return String.format(Locale.US, "0x%08X", address);
    }
}
