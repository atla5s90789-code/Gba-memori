package io.github.atla5s90789.gbamemori;

import android.content.Context;
import android.content.SharedPreferences;

/** Pengaturan save state dan rewind, berlaku untuk semua game. */
final class Settings {
    static final String[] INTERVAL_LABELS = { "0,5 detik", "1 detik", "2 detik", "5 detik" };
    private static final double[] INTERVAL_SECONDS = { 0.5, 1, 2, 5 };
    static final int[] COUNTS = { 30, 60, 120 };
    static final double FRAMES_PER_SECOND = 16777216.0 / 280896;
    // perkiraan memori per rekaman: state GBA sekitar 388 KB ditambah gambar 150 KB
    static final double MEGABYTES_PER_SNAPSHOT = 0.54;

    // ukuran gambar di layar
    static final int FIT = 0, INTEGER = 1, STRETCH = 2;
    static final int NO_EFFECT = 0, SCANLINES = 1, LCD_GRID = 2;

    static final String[] THEME_LABELS = { "Genggam Gelap", "Genggam Perak", "Klasik" };
    static final String[] OPACITY_LABELS = { "Tipis (40%)", "Sedang (65%)", "Jelas (90%)" };
    private static final float[] OPACITIES = { 0.4f, 0.65f, 0.9f };

    int theme, opacity;
    boolean turbo;
    int screenSize, upscale, effect; // upscale: 0..3 berarti 1x..4x
    boolean smooth;
    boolean rewind, confirmLoad, autoSave, autoLoad;
    int interval, count, quickSlot;

    private final SharedPreferences prefs;

    Settings(Context context) {
        prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
        theme = clamp(prefs.getInt("theme", 0), THEME_LABELS.length);
        opacity = clamp(prefs.getInt("opacity", 1), OPACITIES.length);
        turbo = prefs.getBoolean("turbo", false);
        screenSize = clamp(prefs.getInt("screenSize", FIT), 3);
        upscale = clamp(prefs.getInt("upscale", 0), 4);
        effect = clamp(prefs.getInt("effect", NO_EFFECT), 3);
        smooth = prefs.getBoolean("smooth", false);
        rewind = prefs.getBoolean("rewind", true);
        interval = clamp(prefs.getInt("interval", 1), INTERVAL_SECONDS.length);
        count = clamp(prefs.getInt("count", 1), COUNTS.length);
        quickSlot = clamp(prefs.getInt("quickSlot", 0), StateStore.SLOTS);
        confirmLoad = prefs.getBoolean("confirmLoad", true);
        autoSave = prefs.getBoolean("autoSave", false);
        autoLoad = prefs.getBoolean("autoLoad", false);
    }

    private static int clamp(int value, int size) {
        return value >= 0 && value < size ? value : 0;
    }

    void save() {
        prefs.edit().putInt("theme", theme).putInt("opacity", opacity)
                .putBoolean("turbo", turbo)
                .putInt("screenSize", screenSize).putInt("upscale", upscale)
                .putInt("effect", effect).putBoolean("smooth", smooth)
                .putBoolean("rewind", rewind).putInt("interval", interval)
                .putInt("count", count).putInt("quickSlot", quickSlot)
                .putBoolean("confirmLoad", confirmLoad).putBoolean("autoSave", autoSave)
                .putBoolean("autoLoad", autoLoad).apply();
    }

    float opacityValue() {
        return OPACITIES[opacity];
    }

    void applyRewind() {
        int frames = (int) Math.round(INTERVAL_SECONDS[interval] * FRAMES_PER_SECOND);
        Native.configureRewind(rewind ? frames : 0, rewind ? COUNTS[count] : 0);
    }

    String rewindSummary() {
        double seconds = INTERVAL_SECONDS[interval] * COUNTS[count];
        return String.format(java.util.Locale.US, "Bisa mundur sekitar %s, memakai kira-kira %.0f MB RAM.",
                seconds < 90 ? Math.round(seconds) + " detik" : Math.round(seconds / 6) / 10.0 + " menit",
                COUNTS[count] * MEGABYTES_PER_SNAPSHOT);
    }
}
