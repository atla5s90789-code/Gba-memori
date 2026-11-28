package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

/** Pembantu kecil untuk menyusun tampilan tanpa file layout. */
final class Ui {
    private final Activity activity;

    Ui(Activity activity) {
        this.activity = activity;
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(activity);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (6 * activity.getResources().getDisplayMetrics().density);
        l.setPadding(pad, 0, pad, 0);
        return l;
    }

    ScrollView scroll(View child) {
        ScrollView s = new ScrollView(activity);
        s.addView(child);
        return s;
    }

    LinearLayout row(View... views) {
        LinearLayout l = new LinearLayout(activity);
        for (View v : views) {
            l.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        return l;
    }

    TextView text(String value) {
        TextView t = new TextView(activity);
        t.setText(value);
        return t;
    }

    Button button(String value, final Runnable action) {
        Button b = new Button(activity);
        b.setText(value);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return b;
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
        e.setSingleLine(true);
        // keyboard biasa tanpa saran kata, agar bisa mengetik minus, 0x, koma, dan ?
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        // keyboard layar penuh di mode landscape menutupi dialog
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        return e;
    }

    void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }
}
