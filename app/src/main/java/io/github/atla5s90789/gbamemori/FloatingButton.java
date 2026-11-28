package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Ikon bulat yang bisa digeser; ketuk untuk membuka panel memori. Posisinya diingat. */
final class FloatingButton {
    private FloatingButton() {}

    static void attach(Activity activity, final FrameLayout parent, final Runnable onTap) {
        Ui ui = new Ui(activity);
        final int size = ui.dp(46);
        final SharedPreferences prefs = activity.getSharedPreferences("floating", Context.MODE_PRIVATE);
        final int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
        final TextView icon = new TextView(activity);
        icon.setText("🔍");
        icon.setTextSize(20);
        icon.setGravity(Gravity.CENTER);
        GradientDrawable circle = ui.shape(0xCC26A69A, 23);
        circle.setStroke(ui.dp(2), 0xCCFFFFFF);
        icon.setBackground(circle);
        icon.setContentDescription("Pencarian memori");
        parent.addView(icon, new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.LEFT));

        // posisi disimpan sebagai pecahan agar tetap di dalam layar
        parent.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                 int ol, int ot, int or, int ob) {
                icon.setTranslationX(prefs.getFloat("x", 0.01f) * Math.max(0, r - l - size));
                icon.setTranslationY(prefs.getFloat("y", 0.03f) * Math.max(0, b - t - size));
            }
        });

        icon.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY, startX, startY;
            private boolean dragging;

            @Override public boolean onTouch(View v, MotionEvent e) {
                float maxX = Math.max(1, parent.getWidth() - size);
                float maxY = Math.max(1, parent.getHeight() - size);
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX();
                        downY = e.getRawY();
                        startX = v.getTranslationX();
                        startY = v.getTranslationY();
                        dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) dragging = true;
                        if (dragging) {
                            v.setTranslationX(Math.max(0, Math.min(maxX, startX + dx)));
                            v.setTranslationY(Math.max(0, Math.min(maxY, startY + dy)));
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (dragging) {
                            prefs.edit().putFloat("x", v.getTranslationX() / maxX)
                                    .putFloat("y", v.getTranslationY() / maxY).apply();
                        } else {
                            onTap.run();
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
    }
}
