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
    static native void renderVideo(android.graphics.Bitmap bitmap, int factor);
    // emulator kedua untuk pratinjau; tidak memakai save
    static native boolean previewOpen(String rom);
    static native void previewFrames(int count, android.graphics.Bitmap bitmap);
    static native void previewClose();

    static native void configureRewind(int intervalFrames, int capacity);
    static native long[] rewindIds();
    static native long framesAgo(long id);
    static native boolean rewindImage(long id, android.graphics.Bitmap bitmap);
    static native boolean rewindTo(long id);
    static native boolean canUndoLoad();
    static native boolean undoLoad();

    static native int searchStart(int width, boolean signed, int regions, int op, long a, long b);
    static native int searchSequence(int width, boolean signed, int regions, boolean[] any, long[] values);
    static native int searchFilter(int op, long a, long b, boolean vsFirst);
    static native boolean searchUndo();
    static native int searchUndoDepth();
    static native int searchWidth();
    static native boolean searchSigned();
    static native int searchCount();
    static native long[] searchResults(int offset, int limit);
    static native long read(long address, int width);
    static native boolean write(long address, int width, long value);
    static native boolean freeze(long address, int width, long value);
    static native void unfreeze(long address);
}
