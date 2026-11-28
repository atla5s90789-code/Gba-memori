#include <android/bitmap.h>
#include <jni.h>
#include <mutex>
#include <vector>
#include "emulator.h"

static Emulator gEmu;
static std::mutex gLock;  // dipakai thread emulator dan thread UI
#define LOCK std::lock_guard<std::mutex> guard(gLock)
#define FN(ret, name) extern "C" JNIEXPORT ret JNICALL Java_io_github_atla5s90789_gbamemori_Native_##name

struct Utf {
    Utf(JNIEnv* e, jstring s) : env(e), str(s), c(e->GetStringUTFChars(s, nullptr)) {}
    ~Utf() { env->ReleaseStringUTFChars(str, c); }
    JNIEnv* env; jstring str; const char* c;
};

FN(jboolean, open)(JNIEnv* env, jclass, jstring rom, jstring save, jint rate) {
    LOCK;
    Utf r(env, rom), s(env, save);
    return gEmu.open(r.c, s.c, rate);
}

FN(void, close)(JNIEnv*, jclass) { LOCK; gEmu.close(); }

// Menjalankan satu frame; mengembalikan jumlah frame audio stereo.
FN(jint, runFrame)(JNIEnv* env, jclass, jint keys, jshortArray audio) {
    LOCK;
    gEmu.runFrame(static_cast<uint32_t>(keys));
    std::vector<int16_t> buffer(env->GetArrayLength(audio));
    size_t frames = gEmu.readAudio(buffer.data(), buffer.size() / 2);
    env->SetShortArrayRegion(audio, 0, static_cast<jsize>(frames * 2), buffer.data());
    return static_cast<jint>(frames);
}

FN(void, copyVideo)(JNIEnv* env, jclass, jobject bitmap) {
    LOCK;
    if (!gEmu.isOpen()) return;
    AndroidBitmapInfo info;
    void* pixels = nullptr;
    if (AndroidBitmap_getInfo(env, bitmap, &info) || info.width != Emulator::WIDTH
            || info.height != Emulator::HEIGHT || info.format != ANDROID_BITMAP_FORMAT_RGBA_8888
            || AndroidBitmap_lockPixels(env, bitmap, &pixels)) {
        return;
    }
    const uint32_t* source = gEmu.video();
    for (int y = 0; y < Emulator::HEIGHT; ++y) {
        uint32_t* row = reinterpret_cast<uint32_t*>(static_cast<uint8_t*>(pixels) + y * info.stride);
        for (int x = 0; x < Emulator::WIDTH; ++x) row[x] = source[y * Emulator::WIDTH + x] | 0xFF000000u;
    }
    AndroidBitmap_unlockPixels(env, bitmap);
}

FN(jboolean, saveState)(JNIEnv* env, jclass, jstring path) { LOCK; Utf p(env, path); return gEmu.saveState(p.c); }
FN(jboolean, loadState)(JNIEnv* env, jclass, jstring path) { LOCK; Utf p(env, path); return gEmu.loadState(p.c); }

FN(jint, searchStart)(JNIEnv*, jclass, jint width, jboolean isSigned, jint regions, jint op, jlong a, jlong b) {
    LOCK;
    return static_cast<jint>(gEmu.memory.start(width, isSigned, regions, op, a, b));
}
FN(jint, searchSequence)(JNIEnv* env, jclass, jint width, jboolean isSigned, jint regions,
        jbooleanArray any, jlongArray values) {
    LOCK;
    jsize n = env->GetArrayLength(values);
    if (env->GetArrayLength(any) != n) return 0;
    std::vector<jboolean> wild(n);
    std::vector<jlong> number(n);
    env->GetBooleanArrayRegion(any, 0, n, wild.data());
    env->GetLongArrayRegion(values, 0, n, number.data());
    std::vector<MemSearch::Term> terms;
    for (jsize i = 0; i < n; ++i) terms.push_back({wild[i] == JNI_TRUE, number[i]});
    return static_cast<jint>(gEmu.memory.startSequence(width, isSigned, regions, terms));
}
FN(jint, searchFilter)(JNIEnv*, jclass, jint op, jlong a, jlong b, jboolean vsFirst) {
    LOCK;
    return static_cast<jint>(gEmu.memory.filter(op, a, b, vsFirst));
}
FN(jboolean, searchUndo)(JNIEnv*, jclass) { LOCK; return gEmu.memory.undo(); }
FN(jint, searchUndoDepth)(JNIEnv*, jclass) { LOCK; return static_cast<jint>(gEmu.memory.undoDepth()); }
FN(jint, searchWidth)(JNIEnv*, jclass) { LOCK; return gEmu.memory.width(); }
FN(jboolean, searchSigned)(JNIEnv*, jclass) { LOCK; return gEmu.memory.isSigned(); }
FN(jint, searchCount)(JNIEnv*, jclass) { LOCK; return static_cast<jint>(gEmu.memory.count()); }

// Empat angka per hasil: alamat, nilai sekarang, nilai saringan terakhir, nilai awal.
FN(jlongArray, searchResults)(JNIEnv* env, jclass, jint offset, jint limit) {
    LOCK;
    std::vector<jlong> out;
    for (const MemSearch::Result& r : gEmu.memory.results(offset < 0 ? 0 : offset, limit < 0 ? 0 : limit)) {
        out.insert(out.end(), {static_cast<jlong>(r.address), r.now, r.last, r.first});
    }
    jlongArray result = env->NewLongArray(static_cast<jsize>(out.size()));
    env->SetLongArrayRegion(result, 0, static_cast<jsize>(out.size()), out.data());
    return result;
}

FN(jint, writeAll)(JNIEnv*, jclass, jlong value, jboolean lock) {
    LOCK;
    return static_cast<jint>(gEmu.memory.writeAll(static_cast<uint32_t>(value), lock));
}

// -1 berarti alamat tidak valid
FN(jlong, read)(JNIEnv*, jclass, jlong address, jint width) {
    LOCK;
    uint32_t value = 0;
    if (!gEmu.memory.read(static_cast<uint32_t>(address), width, value)) return -1;
    return value;
}
FN(jboolean, write)(JNIEnv*, jclass, jlong address, jint width, jlong value) {
    LOCK;
    return gEmu.memory.write(static_cast<uint32_t>(address), width, static_cast<uint32_t>(value));
}
FN(jboolean, freeze)(JNIEnv*, jclass, jlong address, jint width, jlong value) {
    LOCK;
    return gEmu.memory.freeze(static_cast<uint32_t>(address), width, static_cast<uint32_t>(value));
}
FN(void, unfreeze)(JNIEnv*, jclass, jlong address) { LOCK; gEmu.memory.unfreeze(static_cast<uint32_t>(address)); }
