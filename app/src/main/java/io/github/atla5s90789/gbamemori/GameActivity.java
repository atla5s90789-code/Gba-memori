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
    private static final int AUTO_SAVE_AFTER = 600; // sekitar 10 detik permainan

    private SurfaceView surface;
    private TouchPad pad;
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
    private GameMenu menu;
    private StateStore states;
    private Settings settings;
    private Covers covers;
    private Bitmap gameSkin; // latar di sekitar layar game, boleh null
    private final ClipRecorder clip = new ClipRecorder();
    private int tick; // penghitung frame untuk turbo; hanya dipakai thread emulator
    private volatile int framesRun; // untuk menahan simpan otomatis di detik-detik awal

    @Override
    protected void onCreate(Bundle state) {
        Ui.load(this);
        if (Ui.light()) setTheme(android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        romName = getIntent().getStringExtra(EXTRA_ROM);
        if (romName == null) {
            finish();
            return;
        }
        File rom = Library.romFile(this, romName);
        File save = new File(dir("saves"), romName + ".sav");
        if (!Native.open(rom.getPath(), save.getPath(), RATE)) {
            Toast.makeText(this, "ROM tidak bisa dibuka", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Library.markPlayed(this, romName);
        covers = new Covers(this);
        surface = new SurfaceView(this);
        surface.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) { setSurfaceReady(true); }
            @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) {}
            // menunggu gambar yang sedang berjalan selesai sebelum surface dilepas
            @Override public void surfaceDestroyed(SurfaceHolder holder) { setSurfaceReady(false); }
        });
        pad = new TouchPad(this, this);
        pad.setPadLayout(SkinStore.padLayout(this));
        SkinStore.applySkins(this, pad);
        gameSkin = SkinStore.load(this, SkinStore.GAME);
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
        states = new StateStore(this, romName);
        settings = new Settings(this);
        pad.setStyle(settings.theme, settings.opacityValue(), settings.turbo);
        menu = new GameMenu(this, romName, states, settings);
        settings.applyRewind();
        if (settings.autoLoad && states.exists(StateStore.AUTO)) {
            if (states.load(StateStore.AUTO)) {
                framesRun = AUTO_SAVE_AFTER;
                toast("State otomatis dimuat");
            } else {
                toast("State otomatis gagal dimuat");
            }
        }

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
        Bitmap frame = null; // dibuat ulang bila faktor pembesaran berubah
        Paint paint = new Paint();
        Paint shade = new Paint();
        shade.setColor(0x50000000);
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
                count = Native.runFrame(TouchPad.applyTurbo(touchKeys | padKeys, tick++), samples);
                clip.frame();
                if (framesRun < AUTO_SAVE_AFTER) ++framesRun;
            }
            // pengaturan hanya berubah saat game dijeda
            int factor = settings.upscale + 1;
            if (frame == null || frame.getWidth() != 240 * factor) {
                frame = Bitmap.createBitmap(240 * factor, 160 * factor, Bitmap.Config.ARGB_8888);
            }
            paint.setFilterBitmap(settings.smooth);
            Native.renderVideo(frame, factor);
            synchronized (surfaceLock) {
                if (surfaceReady) draw(frame, paint, shade, target);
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

    private void draw(Bitmap frame, Paint paint, Paint shade, Rect target) {
        SurfaceHolder holder = surface.getHolder();
        if (!holder.getSurface().isValid()) return;
        Canvas canvas = holder.getSurface().lockHardwareCanvas();
        try {
            canvas.drawColor(Color.BLACK);
            if (gameSkin != null) {
                target.set(0, 0, canvas.getWidth(), canvas.getHeight());
                canvas.drawBitmap(gameSkin, SkinStore.centerCrop(gameSkin, target.width(), target.height()),
                        target, null);
            }
            float scale = Math.min(canvas.getWidth() / 240f, canvas.getHeight() / 160f);
            if (settings.screenSize == Settings.INTEGER && scale >= 1) scale = (float) Math.floor(scale);
            int w = Math.round(240 * scale), h = Math.round(160 * scale);
            if (settings.screenSize == Settings.STRETCH) {
                w = canvas.getWidth();
                h = canvas.getHeight();
            }
            int x = (canvas.getWidth() - w) / 2, y = (canvas.getHeight() - h) / 2;
            target.set(x, y, x + w, y + h);
            canvas.drawBitmap(frame, null, target, paint);
            drawEffect(canvas, shade, target);
        } finally {
            holder.getSurface().unlockCanvasAndPost(canvas);
        }
    }

    /** Garis gelap di antara piksel asli GBA; dilewati bila gambar terlalu kecil. */
    private void drawEffect(Canvas canvas, Paint shade, Rect area) {
        float cellW = area.width() / 240f, cellH = area.height() / 160f;
        if (settings.effect == Settings.NO_EFFECT || cellW < 3 || cellH < 3) return;
        boolean grid = settings.effect == Settings.LCD_GRID;
        float thickness = Math.max(1, (float) Math.floor(cellH / (grid ? 6 : 3)));
        for (int y = 1; y <= 160; ++y) {
            float bottom = area.top + y * cellH;
            canvas.drawRect(area.left, bottom - thickness, area.right, bottom, shade);
        }
        if (!grid) return;
        for (int x = 1; x <= 240; ++x) {
            float right = area.left + x * cellW;
            canvas.drawRect(right - thickness, area.top, right, area.bottom, shade);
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
        // hanya bila thread sudah jalan, yaitu game berhasil dibuka
        if (thread != null && settings.autoSave && framesRun >= AUTO_SAVE_AFTER
                && !states.save(StateStore.AUTO)) {
            toast("Simpan otomatis gagal");
        }
        if (thread != null) clip.save(covers, romName); // cover otomatis dan cuplikan di daftar game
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
        switch (command) {
            case TouchPad.SAVE:
                toast(states.save(settings.quickSlot)
                        ? "Disimpan di " + StateStore.name(settings.quickSlot) : "Gagal menyimpan state");
                break;
            case TouchPad.LOAD:
                quickLoad();
                break;
            case TouchPad.FAST:
                fast = !fast;
                toast(fast ? "Percepat: aktif" : "Percepat: mati");
                break;
            case TouchPad.REWIND:
                openMenu(GameMenu.REWIND);
                break;
            case TouchPad.MENU:
                openMenu(GameMenu.STATE);
                break;
        }
    }

    private final Runnable resume = new Runnable() {
        @Override public void run() {
            pad.setStyle(settings.theme, settings.opacityValue(), settings.turbo); // bisa berubah di menu
            setPaused(null, false);
        }
    };

    /** Menjeda game untuk membuka panel; false bila panel lain sudah terbuka. */
    private boolean pauseForPanel() {
        synchronized (pauseLock) {
            if (panelOpen) return false; // ketukan ganda tidak membuka dua panel
        }
        touchKeys = 0;
        padKeys = 0;
        setPaused(null, true);
        return true;
    }

    private void openMemory() {
        if (pauseForPanel()) panel.show(resume);
    }

    private void openMenu(int tab) {
        if (pauseForPanel()) menu.show(tab, resume);
    }

    private void quickLoad() {
        final int slot = settings.quickSlot;
        if (!states.exists(slot)) {
            toast(StateStore.name(slot) + " masih kosong");
            return;
        }
        if (!settings.confirmLoad) {
            load(slot);
            return;
        }
        if (!pauseForPanel()) return;
        new AlertDialog.Builder(this)
                .setMessage("Muat " + StateStore.name(slot) + " (" + states.time(slot) + ")?")
                .setPositiveButton("Muat", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { load(slot); }
                })
                .setNegativeButton("Batal", null)
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(DialogInterface d) { resume.run(); }
                })
                .show();
    }

    private void load(int slot) {
        toast(states.load(slot) ? StateStore.name(slot) + " dimuat. Bisa dibatalkan dari MENU."
                : "Gagal memuat state");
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
            case KeyEvent.KEYCODE_BUTTON_X: return TouchPad.TURBO_A;
            case KeyEvent.KEYCODE_BUTTON_Y: return TouchPad.TURBO_B;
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
