package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PorterDuff;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

/** Pembantu dan warna tema gelap, tanpa file layout. */
final class Ui {
    static final String[] THEME_LABELS = { "Konsol Gelap", "Konsol Terang", "Ungu Senja", "Teal Klasik" };
    static final String[] LAYOUT_LABELS = { "Beranda konsol (rak ke samping)", "Kisi (ke bawah)" };
    // urutan: latar, bar, tombol, tombol ditekan, aksen, tulisan di aksen, tulisan, redup, terkunci, garis
    private static final int[][] PALETTES = {
        { 0xFF16181E, 0xFF20232C, 0xFF2F333F, 0xFF474D5D, 0xFFFFB020, 0xFF211600,
          0xFFF2F3F5, 0xFF9CA3B1, 0xFFFF7AA2, 0xFF2B2F3A },
        { 0xFFEFEDE7, 0xFFFFFFFF, 0xFFE2DED4, 0xFFC8C2B4, 0xFF0F766E, 0xFFFFFFFF,
          0xFF20242B, 0xFF5D6470, 0xFFA84808, 0xFFD6D1C6 },
        { 0xFF181426, 0xFF231D37, 0xFF352C52, 0xFF4D4175, 0xFFB794F6, 0xFF190F2E,
          0xFFF1EDFB, 0xFFA89FC4, 0xFFFFB74D, 0xFF2F2749 },
        { 0xFF101418, 0xFF1B2229, 0xFF2A343E, 0xFF3F5163, 0xFF26A69A, 0xFFFFFFFF,
          0xFFECEFF1, 0xFF90A4AE, 0xFFFFB74D, 0xFF26303A },
    };

    // warna untuk paket skin tampilan, urutan sama dengan SkinStore.PACKS
    private static final int[][] PACK_PALETTES = {
        { 0xFF0E2438, 0xFF14344F, 0xFF1D4B68, 0xFF2D6B8E, 0xFFE8B84A, 0xFF221803,
          0xFFFFF5DE, 0xFFC3D3DA, 0xFFFF8A65, 0xFF244E69 },
        { 0xFF100D2B, 0xFF1D1844, 0xFF2E2763, 0xFF463D8A, 0xFF7CE0FF, 0xFF0B1030,
          0xFFEFF6FF, 0xFFB4B6E0, 0xFFFFB36B, 0xFF2C265C },
        { 0xFF17220F, 0xFF223218, 0xFF334A22, 0xFF4B6A30, 0xFFF0C75E, 0xFF231C04,
          0xFFFBF3DF, 0xFFC4CFB0, 0xFFFF9E80, 0xFF31461F },
        { 0xFF10062A, 0xFF1D0C40, 0xFF2F1560, 0xFF49208C, 0xFFFF4FD8, 0xFF1C0418,
          0xFFEAFBFF, 0xFFC2B2E8, 0xFFFFD36B, 0xFF33175F },
        { 0xFF240509, 0xFF3A0A12, 0xFF5A1220, 0xFF7D1B2C, 0xFFF2C14E, 0xFF2A0A05,
          0xFFFFF1CF, 0xFFD9B99A, 0xFFFF8A65, 0xFF4A1420 },
    };

    // warna tema aktif; diisi load() sebelum tampilan dibuat
    static int BACKGROUND, BAR, KEY, KEY_PRESSED, ACCENT, ON_ACCENT, TEXT, DIM, LOCKED, LINE;
    static int theme, layout;
    private static int pack = -1;
    static {
        apply(0);
    }

    private static void apply(int index) {
        theme = index >= 0 && index < PALETTES.length ? index : 0;
        colors(PALETTES[theme]);
    }

    private static void colors(int[] c) {
        BACKGROUND = c[0];
        BAR = c[1];
        KEY = c[2];
        KEY_PRESSED = c[3];
        ACCENT = c[4];
        ON_ACCENT = c[5];
        TEXT = c[6];
        DIM = c[7];
        LOCKED = c[8];
        LINE = c[9];
    }

    static void load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE);
        apply(prefs.getInt("theme", 0));
        layout = prefs.getInt("layout", 0) == 1 ? 1 : 0;
        pack = -1;
        String set = SkinStore.active(context, SkinStore.UI_KIND);
        for (int i = 0; i < SkinStore.PACKS.length; ++i) {
            if (SkinStore.PACKS[i].equals(set)) pack = i;
        }
        // paket tampilan membawa warnanya sendiri (semuanya gelap)
        if (pack >= 0) colors(PACK_PALETTES[pack]);
    }

    static void store(Context context, int newTheme, int newLayout) {
        context.getSharedPreferences("appearance", Context.MODE_PRIVATE).edit()
                .putInt("theme", newTheme).putInt("layout", newLayout).apply();
    }

    static boolean light() {
        return pack < 0 && theme == 1;
    }

    static int dialogStyle() {
        return light() ? android.R.style.Theme_Material_Light_Dialog_Alert
                : android.R.style.Theme_Material_Dialog_Alert;
    }

    static int screenStyle() {
        return light() ? android.R.style.Theme_Material_Light_NoActionBar
                : android.R.style.Theme_Material_NoActionBar;
    }

    static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;
    static final int MATCH = LinearLayout.LayoutParams.MATCH_PARENT;

    private final Activity activity;

    Ui(Activity activity) {
        this.activity = activity;
    }

    int dp(float value) {
        return (int) (value * activity.getResources().getDisplayMetrics().density + 0.5f);
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** Baris dengan lebar anak apa adanya. */
    LinearLayout line() {
        LinearLayout l = new LinearLayout(activity);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Baris dengan anak sama lebar. */
    LinearLayout row(View... views) {
        LinearLayout l = line();
        for (View v : views) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1);
            p.setMargins(dp(2), dp(2), dp(2), dp(2));
            l.addView(v, p);
        }
        return l;
    }

    LinearLayout.LayoutParams weight(float weight) {
        return new LinearLayout.LayoutParams(0, WRAP, weight);
    }

    /** Mengisi sisa tinggi pada kolom. */
    LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(MATCH, 0, 1);
    }

    ScrollView scroll(View child) {
        ScrollView s = new ScrollView(activity);
        s.addView(child);
        return s;
    }

    TextView text(String value) {
        TextView t = new TextView(activity);
        t.setText(value);
        t.setTextColor(TEXT);
        t.setTextSize(13);
        return t;
    }

    TextView dim(String value) {
        TextView t = text(value);
        t.setTextColor(DIM);
        t.setTextSize(11);
        return t;
    }

    GradientDrawable shape(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    /** Tombol datar ringkas. */
    TextView button(String label, int color, final Runnable action) {
        TextView b = text(label);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(36));
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] { android.R.attr.state_pressed }, shape(KEY_PRESSED, 10));
        states.addState(new int[0], shape(color, 10));
        if (color == ACCENT) {
            b.setTextColor(new android.content.res.ColorStateList(
                    new int[][] { { android.R.attr.state_pressed }, {} }, new int[] { TEXT, ON_ACCENT }));
        }
        b.setBackground(states);
        // skin tombol menggantikan warna; tulisan diberi bayangan agar tetap terbaca
        android.graphics.Bitmap skin = SkinStore.load(activity,
                color == ACCENT ? SkinStore.PRIMARY : SkinStore.BUTTON);
        if (skin != null) {
            b.setBackground(skinned(skin));
            b.setTextColor(0xFFFFFFFF);
            b.setShadowLayer(dp(2), 0, dp(1), 0xE0000000);
        }
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
    }

    private StateListDrawable skinned(android.graphics.Bitmap skin) {
        boolean slices = SkinStore.isPack(SkinStore.active(activity, SkinStore.UI_KIND));
        SkinStore.Stretch normal = new SkinStore.Stretch(activity.getResources(), skin, slices);
        SkinStore.Stretch pressed = new SkinStore.Stretch(activity.getResources(), skin, slices);
        pressed.setColorFilter(0xFF999999, PorterDuff.Mode.MULTIPLY);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] { android.R.attr.state_pressed }, pressed);
        states.addState(new int[0], normal);
        return states;
    }

    /** Memasang skin latar bila ada, selain itu warna polos. */
    void backdrop(View view, String slot, int color) {
        android.graphics.Bitmap skin = SkinStore.load(activity, slot);
        if (skin == null) view.setBackgroundColor(color);
        else view.setBackground(new SkinStore.Backdrop(skin, 0x70000000 | (BACKGROUND & 0xFFFFFF)));
    }

    TextView button(String label, Runnable action) {
        return button(label, KEY, action);
    }

    CheckBox check(String label, boolean checked) {
        CheckBox c = new CheckBox(activity);
        c.setText(label);
        c.setTextColor(TEXT);
        c.setTextSize(12);
        c.setChecked(checked);
        return c;
    }

    Spinner spinner(int selected, String... items) {
        Spinner s = new Spinner(activity);
        s.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, items));
        s.setSelection(selected);
        return s;
    }

    EditText field(String hint, String value) {
        EditText e = new EditText(activity);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setHintTextColor(DIM);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setSelectAllOnFocus(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        // keyboard layar penuh di mode landscape menutupi dialog
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        return e;
    }

    void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }
}
