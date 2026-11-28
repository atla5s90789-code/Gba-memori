// Pembesaran piksel Scale2x/Scale3x (algoritma EPX/AdvMAME). C++ murni agar bisa diuji.
#pragma once
#include <cstddef>
#include <cstdint>
#include <vector>

// dst harus berukuran (w*2) x (h*2). Piksel di tepi memakai tetangga terdekat.
inline void scale2x(const uint32_t* src, int w, int h, uint32_t* dst, size_t dstStride) {
    for (int y = 0; y < h; ++y) {
        const uint32_t* up = src + (y > 0 ? y - 1 : y) * w;
        const uint32_t* row = src + y * w;
        const uint32_t* down = src + (y + 1 < h ? y + 1 : y) * w;
        uint32_t* out0 = dst + static_cast<size_t>(y) * 2 * dstStride;
        uint32_t* out1 = out0 + dstStride;
        for (int x = 0; x < w; ++x) {
            uint32_t b = up[x], d = row[x > 0 ? x - 1 : x], e = row[x];
            uint32_t f = row[x + 1 < w ? x + 1 : x], v = down[x];
            bool edge = b != v && d != f;
            out0[2 * x] = edge && d == b ? d : e;
            out0[2 * x + 1] = edge && b == f ? f : e;
            out1[2 * x] = edge && d == v ? d : e;
            out1[2 * x + 1] = edge && v == f ? f : e;
        }
    }
}

// dst harus berukuran (w*3) x (h*3).
inline void scale3x(const uint32_t* src, int w, int h, uint32_t* dst, size_t dstStride) {
    for (int y = 0; y < h; ++y) {
        const uint32_t* up = src + (y > 0 ? y - 1 : y) * w;
        const uint32_t* row = src + y * w;
        const uint32_t* down = src + (y + 1 < h ? y + 1 : y) * w;
        uint32_t* out0 = dst + static_cast<size_t>(y) * 3 * dstStride;
        uint32_t* out1 = out0 + dstStride;
        uint32_t* out2 = out1 + dstStride;
        for (int x = 0; x < w; ++x) {
            int l = x > 0 ? x - 1 : x, r = x + 1 < w ? x + 1 : x;
            uint32_t a = up[l], b = up[x], c = up[r];
            uint32_t d = row[l], e = row[x], f = row[r];
            uint32_t g = down[l], v = down[x], i = down[r];
            uint32_t p[9] = { e, e, e, e, e, e, e, e, e };
            if (b != v && d != f) {
                if (d == b) p[0] = d;
                if ((d == b && e != c) || (b == f && e != a)) p[1] = b;
                if (b == f) p[2] = f;
                if ((d == b && e != g) || (d == v && e != a)) p[3] = d;
                if ((b == f && e != i) || (v == f && e != c)) p[5] = f;
                if (d == v) p[6] = d;
                if ((d == v && e != i) || (v == f && e != g)) p[7] = v;
                if (v == f) p[8] = f;
            }
            for (int k = 0; k < 3; ++k) {
                out0[3 * x + k] = p[k];
                out1[3 * x + k] = p[3 + k];
                out2[3 * x + k] = p[6 + k];
            }
        }
    }
}

// factor 1-4. scratch dipakai untuk 4x (Scale2x dua kali).
inline void upscale(const uint32_t* src, int w, int h, int factor, uint32_t* dst, size_t dstStride,
                    std::vector<uint32_t>& scratch) {
    if (factor == 2) {
        scale2x(src, w, h, dst, dstStride);
    } else if (factor == 3) {
        scale3x(src, w, h, dst, dstStride);
    } else if (factor == 4) {
        scratch.resize(static_cast<size_t>(w) * h * 4);
        scale2x(src, w, h, scratch.data(), static_cast<size_t>(w) * 2);
        scale2x(scratch.data(), w * 2, h * 2, dst, dstStride);
    } else {
        for (int y = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) dst[y * dstStride + x] = src[y * w + x];
        }
    }
}
