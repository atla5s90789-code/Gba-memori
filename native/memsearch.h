// Pencarian dan penguncian memori. C++ murni agar bisa diuji tanpa Android.
#pragma once
#include <cstddef>
#include <cstdint>
#include <map>
#include <vector>

struct Region {
    uint32_t base;
    uint8_t* data;
    size_t size;
};

class MemSearch {
public:
    // Urutan ini juga dipakai di SearchPanel.java.
    enum Filter { EQUAL = 0, CHANGED = 1, UNCHANGED = 2, INCREASED = 3, DECREASED = 4 };

    void setRegions(std::vector<Region> regions) {
        regions_ = std::move(regions);
        clear();
        frozen_.clear();
    }

    void clear() {
        hits_.clear();
        width_ = 0;
    }

    // Pencarian baru. known=false menyimpan semua alamat untuk disaring kemudian.
    size_t start(int width, bool known, uint32_t value) {
        clear();
        if (width != 1 && width != 2 && width != 4) return 0;
        width_ = width;
        for (const Region& r : regions_) {
            for (size_t off = 0; off + width <= r.size; off += width) {
                uint32_t now = load(r.data + off, width);
                if (!known || now == (value & mask(width))) {
                    hits_.push_back({r.base + static_cast<uint32_t>(off), now});
                }
            }
        }
        return hits_.size();
    }

    // Saring hasil. Perbandingan "berubah/naik/turun" memakai nilai pada saringan terakhir.
    size_t filter(int op, uint32_t value) {
        if (!width_) return 0;
        size_t kept = 0;
        for (const Hit& h : hits_) {
            uint32_t now = 0;
            if (!read(h.address, width_, now)) continue;
            bool keep = false;
            switch (op) {
                case EQUAL: keep = now == (value & mask(width_)); break;
                case CHANGED: keep = now != h.last; break;
                case UNCHANGED: keep = now == h.last; break;
                case INCREASED: keep = now > h.last; break;
                case DECREASED: keep = now < h.last; break;
            }
            if (keep) hits_[kept++] = {h.address, now};
        }
        hits_.resize(kept);
        return kept;
    }

    size_t count() const { return hits_.size(); }
    int width() const { return width_; }
    uint32_t address(size_t index) const { return hits_[index].address; }

    bool read(uint32_t address, int width, uint32_t& out) const {
        const uint8_t* p = locate(address, width);
        if (!p) return false;
        out = load(p, width);
        return true;
    }

    bool write(uint32_t address, int width, uint32_t value) {
        uint8_t* p = locate(address, width);
        if (!p) return false;
        for (int i = 0; i < width; ++i) p[i] = static_cast<uint8_t>(value >> (8 * i));
        return true;
    }

    bool freeze(uint32_t address, int width, uint32_t value) {
        if (!write(address, width, value)) return false;
        frozen_[address] = {width, value};
        return true;
    }
    void unfreeze(uint32_t address) { frozen_.erase(address); }
    void applyFrozen() {
        for (const auto& f : frozen_) write(f.first, f.second.width, f.second.value);
    }

private:
    struct Hit { uint32_t address; uint32_t last; };
    struct Lock { int width; uint32_t value; };

    static uint32_t mask(int width) { return width == 4 ? 0xFFFFFFFFu : (1u << (8 * width)) - 1; }
    static uint32_t load(const uint8_t* p, int width) {
        uint32_t v = 0;
        for (int i = 0; i < width; ++i) v |= static_cast<uint32_t>(p[i]) << (8 * i);
        return v;
    }
    uint8_t* locate(uint32_t address, int width) const {
        if ((width != 1 && width != 2 && width != 4) || address % width) return nullptr;
        for (const Region& r : regions_) {
            if (address >= r.base && address - r.base + static_cast<size_t>(width) <= r.size) {
                return r.data + (address - r.base);
            }
        }
        return nullptr;
    }

    std::vector<Region> regions_;
    std::vector<Hit> hits_;
    std::map<uint32_t, Lock> frozen_;
    int width_ = 0;
};
