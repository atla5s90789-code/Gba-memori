package io.github.atla5s90789.gbamemori;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Perubahan tata letak tombol layar buatan pengguna. Posisi tengah disimpan sebagai pecahan
 * lebar dan tinggi layar. Tanpa kelas Android agar bisa diuji.
 */
final class PadLayout {
    static final float MIN_SCALE = 0.5f, MAX_SCALE = 2.0f;

    static final class Spot {
        float x = -1, y = -1; // -1 berarti posisi bawaan
        float scale = 1;
        boolean hidden;
        boolean isDefault() {
            return x < 0 && y < 0 && scale == 1 && !hidden;
        }
    }

    private final Map<String, Spot> spots = new LinkedHashMap<>();

    /** null bila tombol belum pernah diubah. */
    Spot find(String id) {
        return spots.get(id);
    }

    Spot edit(String id) {
        Spot s = spots.get(id);
        if (s == null) spots.put(id, s = new Spot());
        return s;
    }

    void reset(String id) {
        spots.remove(id);
    }

    void resetAll() {
        spots.clear();
    }

    static float clampScale(float scale) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    String encode() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Spot> e : spots.entrySet()) {
            Spot s = e.getValue();
            if (s.isDefault()) continue;
            out.append(String.format(Locale.US, "%s=%.4f,%.4f,%.2f,%d;",
                    e.getKey(), s.x, s.y, s.scale, s.hidden ? 1 : 0));
        }
        return out.toString();
    }

    /** Bagian yang rusak dilewati. */
    static PadLayout decode(String text) {
        PadLayout layout = new PadLayout();
        for (String entry : text.split(";")) {
            int equals = entry.indexOf('=');
            if (equals <= 0) continue;
            String[] v = entry.substring(equals + 1).split(",");
            if (v.length != 4) continue;
            try {
                float x = Float.parseFloat(v[0]), y = Float.parseFloat(v[1]), scale = Float.parseFloat(v[2]);
                if (!(x >= -1 && x <= 1 && y >= -1 && y <= 1 && scale > 0)) continue;
                Spot s = layout.edit(entry.substring(0, equals));
                s.x = x;
                s.y = y;
                s.scale = clampScale(scale);
                s.hidden = v[3].equals("1");
            } catch (NumberFormatException ignored) {
                // lewati
            }
        }
        return layout;
    }
}
