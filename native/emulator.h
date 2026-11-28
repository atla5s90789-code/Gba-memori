// Pembungkus tipis di atas inti mGBA.
#pragma once
#include <cstddef>
#include <cstdint>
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
    MemSearch memory;

private:
    mCore* core_ = nullptr;
    std::vector<uint32_t> video_;
};
