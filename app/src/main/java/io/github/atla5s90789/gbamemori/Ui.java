package io.github.atla5s90789.gbamemori;

import android.app.Activity;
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
    static final int BACKGROUND = 0xFF101418, BAR = 0xFF1B2229, KEY = 0xFF2A343E,
            KEY_PRESSED = 0xFF3F5163, ACCENT = 0xFF26A69A, TEXT = 0xFFECEFF1,
            DIM = 0xFF90A4AE, LOCKED = 0xFFFFB74D, LINE = 0xFF26303A;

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
        states.addState(new int[] { android.R.attr.state_pressed }, shape(KEY_PRESSED, 4));
        states.addState(new int[0], shape(color, 4));
        b.setBackground(states);
        b.setClickable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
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
