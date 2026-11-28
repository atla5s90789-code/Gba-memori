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
    enum Filter {
        UNKNOWN = -1,  // hanya untuk pencarian baru: simpan semua alamat
        EQUAL = 0, CHANGED = 1, UNCHANGED = 2, INCREASED = 3, DECREASED = 4,
        NOT_EQUAL = 5, GREATER = 6, LESS = 7, BETWEEN = 8, INCREASED_BY = 9, DECREASED_BY = 10
    };
    static const size_t MAX_UNDO = 8;
    static const size_t MAX_BULK = 100;

    struct Term { bool any; int64_t value; };  // any = nilai apa saja pada pencarian urutan
    struct Result { uint32_t address; int64_t now, last, first; };

    void setRegions(std::vector<Region> regions) {
        regions_ = std::move(regions);
        clear();
        frozen_.clear();
    }

    void clear() {
        hits_.clear();
        history_.clear();
        width_ = 0;
        signed_ = false;
    }

    // Pencarian baru. regionMask: bit ke-i memilih region ke-i.
    size_t start(int width, bool isSigned, unsigned regionMask, int op, int64_t a, int64_t b) {
        clear();
        bool needsPrevious = op != UNKNOWN && op != EQUAL && op != NOT_EQUAL
                && op != GREATER && op != LESS && op != BETWEEN;
        if (!validWidth(width) || needsPrevious) return 0;
        width_ = width;
        signed_ = isSigned;
        scan(regionMask, width, [&](const Region& r, size_t off) {
            uint32_t raw = load(r.data + off, width);
            if (op == UNKNOWN || compare(op, number(raw), 0, a, b)) {
                hits_.push_back({r.base + static_cast<uint32_t>(off), raw, raw});
            }
        });
        return hits_.size();
    }

    // Cari beberapa nilai yang letaknya berurutan; hasilnya alamat nilai pertama.
    size_t startSequence(int width, bool isSigned, unsigned regionMask, const std::vector<Term>& terms) {
        clear();
        if (!validWidth(width) || terms.empty()) return 0;
        width_ = width;
        signed_ = isSigned;
        const size_t span = terms.size() * width;
        scan(regionMask, width, [&](const Region& r, size_t off) {
            if (off + span > r.size) return;
            for (size_t i = 0; i < terms.size(); ++i) {
                if (!terms[i].any && number(load(r.data + off + i * width, width)) != terms[i].value) return;
            }
            uint32_t raw = load(r.data + off, width);
            hits_.push_back({r.base + static_cast<uint32_t>(off), raw, raw});
        });
        return hits_.size();
    }

    // Saring hasil. Pembandingnya nilai pada saringan terakhir, atau nilai awal bila vsFirst.
    size_t filter(int op, int64_t a, int64_t b, bool vsFirst) {
        if (!width_ || op < EQUAL || op > DECREASED_BY) return count();
        std::vector<Hit> kept;
        for (const Hit& h : hits_) {
            uint32_t raw = 0;
            if (!read(h.address, width_, raw)) continue;
            if (compare(op, number(raw), number(vsFirst ? h.first : h.last), a, b)) {
                kept.push_back({h.address, raw, h.first});
            }
        }
        history_.push_back(std::move(hits_));
        if (history_.size() > MAX_UNDO) history_.erase(history_.begin());
        hits_ = std::move(kept);
        return hits_.size();
    }

    // Batalkan saringan terakhir.
    bool undo() {
        if (history_.empty()) return false;
        hits_ = std::move(history_.back());
        history_.pop_back();
        return true;
    }

    std::vector<Result> results(size_t offset, size_t limit) const {
        std::vector<Result> out;
        for (size_t i = offset; i < hits_.size() && out.size() < limit; ++i) {
            const Hit& h = hits_[i];
            uint32_t raw = 0;
            read(h.address, width_, raw);
            out.push_back({h.address, number(raw), number(h.last), number(h.first)});
        }
        return out;
    }

    // Ubah (atau kunci) semua hasil sekaligus; ditolak bila hasil terlalu banyak.
    size_t writeAll(uint32_t value, bool lock) {
        if (hits_.empty() || hits_.size() > MAX_BULK) return 0;
        size_t done = 0;
        for (const Hit& h : hits_) {
            if (lock) {
                done += freeze(h.address, width_, value);
            } else {
                unfreeze(h.address);
                done += write(h.address, width_, value);
            }
        }
        return done;
    }

    size_t count() const { return hits_.size(); }
    size_t undoDepth() const { return history_.size(); }
    int width() const { return width_; }
    bool isSigned() const { return signed_; }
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
    struct Hit { uint32_t address; uint32_t last; uint32_t first; };
    struct Lock { int width; uint32_t value; };

    static uint32_t mask(int width) { return width == 4 ? 0xFFFFFFFFu : (1u << (8 * width)) - 1; }
    static bool validWidth(int width) { return width == 1 || width == 2 || width == 4; }

    // Nilai mentah ditafsirkan sebagai angka bertanda atau tidak, sesuai pencarian.
    int64_t number(uint32_t raw) const {
        if (!signed_) return raw;
        if (width_ == 1) return static_cast<int8_t>(raw);
        if (width_ == 2) return static_cast<int16_t>(raw);
        return static_cast<int32_t>(raw);
    }

    static bool compare(int op, int64_t now, int64_t before, int64_t a, int64_t b) {
        switch (op) {
            case EQUAL: return now == a;
            case NOT_EQUAL: return now != a;
            case GREATER: return now > a;
            case LESS: return now < a;
            case BETWEEN: return a <= b ? (now >= a && now <= b) : (now >= b && now <= a);
            case CHANGED: return now != before;
            case UNCHANGED: return now == before;
            case INCREASED: return now > before;
            case DECREASED: return now < before;
            case INCREASED_BY: return now - before == a;
            case DECREASED_BY: return before - now == a;
            default: return false;
        }
    }

    // Kunjungi setiap alamat sejajar pada region yang dipilih.
    template <typename Visit>
    void scan(unsigned regionMask, int width, Visit visit) const {
        for (size_t i = 0; i < regions_.size(); ++i) {
            if (!(regionMask & (1u << i))) continue;
            const Region& r = regions_[i];
            for (size_t off = 0; off + width <= r.size; off += width) visit(r, off);
        }
    }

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
    std::vector<std::vector<Hit>> history_;
    std::map<uint32_t, Lock> frozen_;
    int width_ = 0;
    bool signed_ = false;
};
