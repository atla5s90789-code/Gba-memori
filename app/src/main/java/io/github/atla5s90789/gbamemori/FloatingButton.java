package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Ikon bulat yang bisa digeser; ketuk untuk membuka panel memori. Posisinya diingat. */
final class FloatingButton {
    private FloatingButton() {}

    /** Kaca pembesar yang digambar sendiri, supaya sama di semua HP. */
    private static final class Magnifier extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Magnifier(Context context) {
            super(context);
            paint.setColor(Ui.ON_ACCENT);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (SkinStore.has(getContext(), SkinStore.SEARCH)) return; // skin menggantikan ikon
            float s = Math.min(getWidth(), getHeight());
            paint.setStrokeWidth(s * 0.08f);
            canvas.drawCircle(s * 0.44f, s * 0.44f, s * 0.17f, paint);
            paint.setStrokeWidth(s * 0.1f);
            canvas.drawLine(s * 0.58f, s * 0.58f, s * 0.71f, s * 0.71f, paint);
        }
    }

    static void attach(Activity activity, final FrameLayout parent, final Runnable onTap) {
        Ui ui = new Ui(activity);
        final int size = ui.dp(46);
        final SharedPreferences prefs = activity.getSharedPreferences("floating", Context.MODE_PRIVATE);
        final int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
        final View icon = new Magnifier(activity);
        GradientDrawable circle = ui.shape(0xCC000000 | (Ui.ACCENT & 0xFFFFFF), 23);
        circle.setStroke(ui.dp(2), 0xCCFFFFFF);
        android.graphics.Bitmap skin = SkinStore.load(activity, SkinStore.SEARCH);
        icon.setBackground(skin == null ? circle : new SkinStore.Backdrop(skin, 0));
        icon.setContentDescription("Pencarian memori");
        parent.addView(icon, new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.LEFT));

        // posisi disimpan sebagai pecahan agar tetap di dalam layar
        parent.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b,
                                                 int ol, int ot, int or, int ob) {
                icon.setTranslationX(prefs.getFloat("x", 0.01f) * Math.max(0, r - l - size));
                icon.setTranslationY(prefs.getFloat("y", 0.01f) * Math.max(0, b - t - size));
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
