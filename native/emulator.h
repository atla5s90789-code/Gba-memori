// Pembungkus tipis di atas inti mGBA.
#pragma once
#include <cstddef>
#include <cstdint>
#include <deque>
#include <vector>
#include "memsearch.h"

struct mCore;

class Emulator {
public:
    static const int WIDTH = 240;
    static const int HEIGHT = 160;

    ~Emulator() { close(); }
    bool open(const char* romPath, const char* savePath, int sampleRate);
    void close();
    bool isOpen() const { return core_ != nullptr; }
    void runFrame(uint32_t keys);
    // Mengisi sampel stereo berselang-seling; mengembalikan jumlah frame audio.
    size_t readAudio(int16_t* out, size_t maxFrames);
    const uint32_t* video() const { return video_.data(); }
    bool saveState(const char* path);
    bool loadState(const char* path);

    // Rewind: setiap intervalFrames direkam state dan gambarnya di memori.
    // intervalFrames atau capacity 0 mematikan rewind. Mengubah pengaturan menghapus rekaman.
    void configureRewind(int intervalFrames, int capacity);
    std::vector<int64_t> rewindIds() const;  // dari paling lama ke paling baru
    int64_t framesAgo(int64_t id) const { return frame_ - id; }
    const uint32_t* rewindImage(int64_t id) const;
    bool rewindTo(int64_t id);
    // Batalkan rewindTo atau loadState yang terakhir (satu tingkat).
    bool canUndoLoad() const { return hasBackup_; }
    bool undoLoad();
    MemSearch memory;

private:
    struct Snapshot {
        int64_t id = 0;  // nomor frame saat direkam
        std::vector<uint8_t> state;
        std::vector<uint32_t> video;
    };
    Snapshot capture() const;
    bool restore(const Snapshot& snapshot);
    const Snapshot* find(int64_t id) const;
    void trimHistory();
    void resetHistory();

    mCore* core_ = nullptr;
    int64_t frame_ = 0;
    int interval_ = 0;
    size_t capacity_ = 0;
    std::deque<Snapshot> history_;
    Snapshot backup_;
    std::vector<Snapshot> removed_;  // rekaman yang dipotong rewind, untuk dibatalkan
    int64_t rewoundTo_ = -1;         // -1 bila backup berasal dari loadState
    bool hasBackup_ = false;
    std::vector<uint32_t> video_;
};
