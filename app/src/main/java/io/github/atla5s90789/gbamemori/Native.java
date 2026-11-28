package io.github.atla5s90789.gbamemori;

/** Fungsi C++ di native/jni.cpp. */
final class Native {
    static {
        System.loadLibrary("gbamemori");
    }

    private Native() {}

    static native boolean open(String rom, String save, int sampleRate);
    static native void close();
    static native int runFrame(int keys, short[] audio);
    static native void copyVideo(android.graphics.Bitmap bitmap);
    static native boolean saveState(String path);
    static native boolean loadState(String path);

    static native int searchStart(int width, boolean known, long value);
    static native int searchFilter(int op, long value);
    static native int searchWidth();
    static native int searchCount();
    static native long[] searchResults(int limit);
    static native long read(long address, int width);
    static native boolean write(long address, int width, long value);
    static native boolean freeze(long address, int width, long value);
    static native void unfreeze(long address);
}
