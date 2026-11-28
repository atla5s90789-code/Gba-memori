package io.github.atla5s90789.gbamemori;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.File;

/** Layar permainan: thread emulator, gambar, suara, dan kontrol. */
public class GameActivity extends Activity implements TouchPad.Listener {
    static final String EXTRA_ROM = "rom";
    private static final int RATE = 44100;

    private SurfaceView surface;
    private final Object surfaceLock = new Object();
    private boolean surfaceReady; // dijaga surfaceLock
    private String romName;
    private Thread thread;
    private final Object pauseLock = new Object();
    private volatile boolean running;
    private volatile boolean fast;
    private volatile int touchKeys;
    private volatile int padKeys;
    private boolean resumed;   // dijaga pauseLock
    private boolean panelOpen; // dijaga pauseLock
    private SearchPanel panel;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        romName = getIntent().getStringExtra(EXTRA_ROM);
        if (romName == null) {
            finish();
            return;
        }
        File rom = new File(new File(getFilesDir(), "roms"), romName);
        File save = new File(dir("saves"), romName + ".sav");
        if (!Native.open(rom.getPath(), save.getPath(), RATE)) {
            Toast.makeText(this, "ROM tidak bisa dibuka", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        surface = new SurfaceView(this);
        surface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) { setSurfaceReady(true); }
            @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) {}
            // menunggu gambar yang sedang berjalan selesai sebelum surface dilepas
            @Override public void surfaceDestroyed(SurfaceHolder holder) { setSurfaceReady(false); }
        });
        TouchPad pad = new TouchPad(this, this);
        FrameLayout root = new FrameLayout(this);
        ViewGroup.LayoutParams full = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        root.addView(surface, full);
        root.addView(pad, full);
        FloatingButton.attach(this, root, new Runnable() {
            @Override public void run() { openMemory(); }
        });
        setContentView(root);
        panel = new SearchPanel(this, romName);

        running = true;
        thread = new Thread(new Runnable() {
            @Override public void run() { emulate(); }
        }, "emulator");
        thread.start();
    }

    private File dir(String name) {
        File d = new File(getFilesDir(), name);
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    private void emulate() {
        int minimum = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack audio = new AudioTrack(AudioManager.STREAM_MUSIC, RATE,
                AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                Math.max(minimum, 4096 * 3), AudioTrack.MODE_STREAM);
        boolean sound = audio.getState() == AudioTrack.STATE_INITIALIZED;
        if (sound) audio.play();
        Bitmap frame = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(); // tanpa filter agar piksel tetap tajam
        short[] samples = new short[8192];
        Rect target = new Rect();
        double frameMillis = 1000.0 * 280896 / 16777216; // satu frame GBA
        double due = SystemClock.uptimeMillis();

        while (running) {
            synchronized (pauseLock) {
                if (!resumed || panelOpen) {
                    if (sound) audio.pause();
                    while (running && (!resumed || panelOpen)) {
                        try {
                            pauseLock.wait();
                        } catch (InterruptedException e) {
                            running = false;
                        }
                    }
                    if (sound && running) audio.play();
                    due = SystemClock.uptimeMillis();
                }
            }
            if (!running) break;
            boolean speedUp = fast;
            int count = 0;
            for (int i = 0; i < (speedUp ? 4 : 1); ++i) {
                count = Native.runFrame(touchKeys | padKeys, samples);
            }
            Native.copyVideo(frame);
            synchronized (surfaceLock) {
                if (surfaceReady) draw(frame, paint, target);
            }
            if (!speedUp) {
                // Suara tidak memblokir; kecepatan diatur oleh jam.
                if (sound && count > 0) writeAudio(audio, samples, count * 2);
                due += frameMillis;
                long wait = (long) (due - SystemClock.uptimeMillis());
                if (wait > 0) SystemClock.sleep(wait);
                else if (wait < -100) due = SystemClock.uptimeMillis();
            } else {
                due = SystemClock.uptimeMillis();
            }
        }
        audio.release();
    }

    @SuppressWarnings("deprecation")
    private void writeAudio(AudioTrack audio, short[] samples, int length) {
        // WRITE_NON_BLOCKING tersedia sejak API 23
        audio.write(samples, 0, length, AudioTrack.WRITE_NON_BLOCKING);
    }

    private void draw(Bitmap frame, Paint paint, Rect target) {
        SurfaceHolder holder = surface.getHolder();
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = holder.getSurface().lockHardwareCanvas();
        try {
            canvas.drawColor(Color.BLACK);
            float scale = Math.min(canvas.getWidth() / 240f, canvas.getHeight() / 160f);
            int w = Math.round(240 * scale), h = Math.round(160 * scale);
            int x = (canvas.getWidth() - w) / 2, y = (canvas.getHeight() - h) / 2;
            target.set(x, y, x + w, y + h);
            canvas.drawBitmap(frame, null, target, paint);
        } finally {
            holder.getSurface().unlockCanvasAndPost(canvas);
        }
    }

    private void setSurfaceReady(boolean ready) {
        synchronized (surfaceLock) {
            surfaceReady = ready;
        }
    }

    private void setPaused(Boolean activityResumed, Boolean panelShown) {
        synchronized (pauseLock) {
            if (activityResumed != null) resumed = activityResumed;
            if (panelShown != null) panelOpen = panelShown;
            pauseLock.notifyAll();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setPaused(true, null);
    }

    @Override
    protected void onPause() {
        touchKeys = 0;
        padKeys = 0;
        setPaused(false, null);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        running = false;
        setPaused(null, null);
        if (thread != null) {
            try {
                thread.join();
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            Native.close();
        }
        super.onDestroy();
    }

    // --- tombol sentuh dan menu ---

    @Override public void onKeys(int keys) { touchKeys = keys; }

    @Override
    public void onCommand(int command) {
        String state = new File(dir("states"), romName + ".ss").getPath();
        switch (command) {
            case TouchPad.SAVE:
                toast(Native.saveState(state) ? "State disimpan" : "Gagal menyimpan state");
                break;
            case TouchPad.LOAD:
                confirmLoad(state);
                break;
            case TouchPad.FAST:
                fast = !fast;
                toast(fast ? "Percepat: aktif" : "Percepat: mati");
                break;
        }
    }

    private void openMemory() {
        synchronized (pauseLock) {
            if (panelOpen) return; // ketukan ganda tidak membuka dua panel
        }
        touchKeys = 0;
        padKeys = 0;
        setPaused(null, true);
        panel.show(new Runnable() {
            @Override public void run() { setPaused(null, false); }
        });
    }

    private void confirmLoad(final String state) {
        if (!new File(state).isFile()) {
            toast("Belum ada state tersimpan");
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage("Muat state? Progres sejak disimpan akan hilang.")
                .setPositiveButton("Muat", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        toast(Native.loadState(state) ? "State dimuat" : "Gagal memuat state");
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setMessage("Keluar dari game? Pastikan sudah menyimpan.")
                .setPositiveButton("Keluar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { finish(); }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    // --- gamepad atau keyboard ---

    private static int gbaKey(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_X: return TouchPad.A;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_Z: return TouchPad.B;
            case KeyEvent.KEYCODE_BUTTON_SELECT: case KeyEvent.KEYCODE_DEL: return TouchPad.SELECT;
            case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_ENTER: return TouchPad.START;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return TouchPad.RIGHT;
            case KeyEvent.KEYCODE_DPAD_LEFT: return TouchPad.LEFT;
            case KeyEvent.KEYCODE_DPAD_UP: return TouchPad.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return TouchPad.DOWN;
            case KeyEvent.KEYCODE_BUTTON_R1: case KeyEvent.KEYCODE_S: return TouchPad.R;
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_A: return TouchPad.L;
            default: return 0;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = gbaKey(event.getKeyCode());
        if (key == 0) return super.dispatchKeyEvent(event);
        if (event.getAction() == KeyEvent.ACTION_DOWN) padKeys |= key;
        else if (event.getAction() == KeyEvent.ACTION_UP) padKeys &= ~key;
        return true;
    }
}
