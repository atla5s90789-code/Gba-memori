#include "emulator.h"

#include <fcntl.h>
#include <cstdio>
#include <string>

extern "C" {
#include <mgba/core/blip_buf.h>
#include <mgba/core/core.h>
#include <mgba/core/log.h>
#include <mgba/core/serialize.h>
#include <mgba-util/vfs.h>
}

static void quietLog(struct mLogger*, int, enum mLogLevel, const char*, va_list) {}
static struct mLogger sLogger = { quietLog, nullptr };

bool Emulator::open(const char* romPath, const char* savePath, int sampleRate) {
    close();
    mLogSetDefaultLogger(&sLogger);
    VFile* rom = VFileOpen(romPath, O_RDONLY);
    if (!rom) return false;
    mCore* core = mCoreFindVF(rom);
    if (!core) {
        rom->close(rom);
        return false;
    }
    if (!core->init(core)) {
        rom->close(rom);
        return false;
    }
    mCoreInitConfig(core, nullptr);
    video_.assign(WIDTH * HEIGHT, 0);
    core->setVideoBuffer(core, reinterpret_cast<color_t*>(video_.data()), WIDTH);
    if (!core->loadROM(core, rom)) {
        rom->close(rom);
        mCoreConfigDeinit(&core->config);
        core->deinit(core);
        return false;
    }
    // Save game ditulis langsung ke file ini oleh mGBA.
    VFile* save = VFileOpen(savePath, O_CREAT | O_RDWR);
    if (save && !core->loadSave(core, save)) save->close(save);
    core->reset(core);
    core->setAudioBufferSize(core, 2048);
    for (int ch = 0; ch < 2; ++ch) {
        blip_set_rates(core->getAudioChannel(core, ch), core->frequency(core), sampleRate);
    }
    core_ = core;

    std::vector<Region> regions;
    for (uint32_t base : {0x02000000u, 0x03000000u}) {  // EWRAM dan IWRAM
        size_t size = 0;
        void* data = mCoreGetMemoryBlock(core, base, &size);
        if (data) regions.push_back({base, static_cast<uint8_t*>(data), size});
    }
    memory.setRegions(regions);
    return true;
}

void Emulator::close() {
    if (!core_) return;
    memory.setRegions({});
    mCoreConfigDeinit(&core_->config);
    core_->deinit(core_);
    core_ = nullptr;
}

void Emulator::runFrame(uint32_t keys) {
    if (!core_) return;
    core_->setKeys(core_, keys);
    memory.applyFrozen();
    core_->runFrame(core_);
    memory.applyFrozen();
}

size_t Emulator::readAudio(int16_t* out, size_t maxFrames) {
    if (!core_) return 0;
    blip_t* left = core_->getAudioChannel(core_, 0);
    blip_t* right = core_->getAudioChannel(core_, 1);
    int frames = blip_samples_avail(left);
    if (frames > static_cast<int>(maxFrames)) frames = static_cast<int>(maxFrames);
    blip_read_samples(left, out, frames, 1);
    blip_read_samples(right, out + 1, frames, 1);
    return frames;
}

bool Emulator::saveState(const char* path) {
    if (!core_) return false;
    std::string temp = std::string(path) + ".tmp";
    VFile* vf = VFileOpen(temp.c_str(), O_CREAT | O_TRUNC | O_RDWR);
    if (!vf) return false;
    bool ok = mCoreSaveStateNamed(core_, vf, SAVESTATE_SAVEDATA | SAVESTATE_RTC);
    vf->close(vf);
    return ok && std::rename(temp.c_str(), path) == 0;
}

bool Emulator::loadState(const char* path) {
    if (!core_) return false;
    VFile* vf = VFileOpen(path, O_RDONLY);
    if (!vf) return false;
    bool ok = mCoreLoadStateNamed(core_, vf, SAVESTATE_RTC);
    vf->close(vf);
    return ok;
}
