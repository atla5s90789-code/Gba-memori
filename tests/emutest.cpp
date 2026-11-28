#include <cstdio>
#include <cstdlib>
#include <vector>
#include "emulator.h"
#include "upscale.h"

#define CHECK(x) do { if (!(x)) { std::printf("GAGAL baris %d: %s\n", __LINE__, #x); std::exit(1); } } while (0)

static void run(Emulator& e, uint32_t keys, int frames) { while (frames--) e.runFrame(keys); }
static bool contains(const MemSearch& m, uint32_t a) {
    for (size_t i = 0; i < m.count(); ++i) if (m.address(i) == a) return true;
    return false;
}

static void testSearch() {
    std::vector<uint8_t> ram(16, 0);
    MemSearch m;
    m.setRegions({{0x1000, ram.data(), ram.size()}});
    CHECK(m.write(0x1004, 2, 0x1234));
    CHECK(ram[4] == 0x34 && ram[5] == 0x12);
    const unsigned ALL = 3;
    typedef MemSearch S;
    CHECK(m.start(2, false, ALL, S::EQUAL, 0x1234, 0) == 1 && m.address(0) == 0x1004);
    CHECK(m.start(1, false, ALL, S::UNKNOWN, 0, 0) == 16);
    CHECK(m.filter(S::UNCHANGED, 0, 0, false) == 16);
    ram[7] = 5;
    CHECK(m.filter(S::INCREASED, 0, 0, false) == 1 && m.address(0) == 0x1007);
    ram[7] = 3;
    CHECK(m.filter(S::DECREASED, 0, 0, false) == 1);
    CHECK(m.filter(S::CHANGED, 0, 0, false) == 0);
    // urungkan mengembalikan hasil sebelumnya
    CHECK(m.undoDepth() == 4 && m.undo() && m.count() == 1 && m.address(0) == 0x1007);
    std::vector<S::Result> r = m.results(0, 10);
    CHECK(r.size() == 1 && r[0].now == 3 && r[0].last == 3 && r[0].first == 0);
    // dibandingkan dengan nilai awal (0), bukan saringan terakhir
    ram[7] = 2;
    CHECK(m.filter(S::INCREASED, 0, 0, true) == 1);
    ram[7] = 12;
    CHECK(m.filter(S::INCREASED_BY, 10, 0, false) == 1);
    ram[7] = 8;
    CHECK(m.filter(S::DECREASED_BY, 3, 0, false) == 0 && m.undo());
    CHECK(m.filter(S::DECREASED_BY, 4, 0, false) == 1);
    // riwayat dibatasi
    for (int i = 0; i < 20; ++i) m.filter(S::UNCHANGED, 0, 0, false);
    CHECK(m.undoDepth() == S::MAX_UNDO);
    // saringan tidak dikenal tidak mengubah hasil; pencarian awal tanpa pembanding ditolak
    CHECK(m.filter(99, 0, 0, false) == 1 && m.start(1, false, ALL, S::CHANGED, 0, 0) == 0);

    ram.assign(16, 0);
    ram[2] = 10; ram[3] = 20; ram[4] = 30; ram[9] = 0xFB;  // 0xFB = -5
    CHECK(m.start(1, false, ALL, S::GREATER, 15, 0) == 3);
    CHECK(m.start(1, false, ALL, S::LESS, 1, 0) == 12);
    CHECK(m.start(1, false, ALL, S::BETWEEN, 30, 10) == 3);
    CHECK(m.start(1, false, ALL, S::NOT_EQUAL, 0, 0) == 4);
    CHECK(m.start(1, true, ALL, S::EQUAL, -5, 0) == 1 && m.address(0) == 0x1009);
    CHECK(m.results(0, 1)[0].now == -5);
    CHECK(m.start(1, true, ALL, S::LESS, 0, 0) == 1);
    CHECK(m.start(1, false, ALL, S::EQUAL, -5, 0) == 0);
    CHECK(m.startSequence(1, false, ALL, {{false, 10}, {true, 0}, {false, 30}}) == 1 && m.address(0) == 0x1002);
    CHECK(m.startSequence(1, false, ALL, {{false, 10}, {false, 30}}) == 0);
    CHECK(m.startSequence(1, false, ALL, std::vector<S::Term>(17, {true, 0})) == 0);
    // halaman hasil dan ubah sekaligus
    CHECK(m.start(1, false, ALL, S::UNKNOWN, 0, 0) == 16);
    CHECK(m.results(10, 4).size() == 4 && m.results(10, 4)[0].address == 0x100A);
    CHECK(m.results(14, 50).size() == 2 && m.results(99, 5).empty());
    CHECK(m.writeAll(7, true) == 16);
    ram[0] = 0; m.applyFrozen(); CHECK(ram[0] == 7);
    CHECK(m.writeAll(1, false) == 16);
    m.applyFrozen(); CHECK(ram[0] == 1 && ram[15] == 1);

    // pilihan region dan batas ubah sekaligus
    std::vector<uint8_t> one(64, 1), two(64, 1);
    m.setRegions({{0x1000, one.data(), one.size()}, {0x2000, two.data(), two.size()}});
    CHECK(m.start(1, false, 1, S::UNKNOWN, 0, 0) == 64 && m.address(0) == 0x1000);
    CHECK(m.start(1, false, 2, S::UNKNOWN, 0, 0) == 64 && m.address(0) == 0x2000);
    CHECK(m.start(1, false, ALL, S::UNKNOWN, 0, 0) == 128);
    CHECK(m.writeAll(9, false) == 0 && one[0] == 1);
    ram.assign(16, 0);
    m.setRegions({{0x1000, ram.data(), ram.size()}});
    // akses di luar rentang, tidak sejajar, atau lebar salah harus ditolak
    uint32_t v;
    CHECK(!m.read(0x0FFF, 1, v) && !m.read(0x1010, 1, v) && !m.read(0x100E, 4, v));
    CHECK(!m.write(0x1001, 2, 1) && !m.write(0x1000, 3, 1) && m.start(3, false, ALL, S::UNKNOWN, 0, 0) == 0);
    CHECK(m.freeze(0x1008, 4, 0xAABBCCDD));
    ram[8] = 0;
    m.applyFrozen();
    CHECK(ram[8] == 0xDD);
    m.unfreeze(0x1008);
    ram[8] = 0;
    m.applyFrozen();
    CHECK(ram[8] == 0);
}

static void testUpscale() {
    std::vector<uint32_t> scratch;
    // warna polos tetap polos pada semua faktor, tanpa menulis di luar gambar
    for (int f = 1; f <= 4; ++f) {
        std::vector<uint32_t> src(6 * 4, 7), dst((6 * f + 3) * 4 * f, 99);
        upscale(src.data(), 6, 4, f, dst.data(), 6 * f + 3, scratch);
        for (int y = 0; y < 4 * f; ++y) {
            for (int x = 0; x < 6 * f + 3; ++x) CHECK(dst[y * (6 * f + 3) + x] == (x < 6 * f ? 7u : 99u));
        }
    }
    // faktor 1 menyalin apa adanya
    std::vector<uint32_t> src = { 1, 2, 3, 4 }, one(4);
    upscale(src.data(), 2, 2, 1, one.data(), 2, scratch);
    CHECK(one == src);
    // tepi diagonal dihaluskan: sudut piksel tengah mengikuti tetangga yang sama
    std::vector<uint32_t> diagonal = { 0, 1, 0,
                                       1, 0, 0,
                                       0, 0, 0 };
    std::vector<uint32_t> two(36), three(81);
    upscale(diagonal.data(), 3, 3, 2, two.data(), 6, scratch);
    CHECK(two[2 * 6 + 2] == 1 && two[2 * 6 + 3] == 0 && two[3 * 6 + 2] == 0 && two[3 * 6 + 3] == 0);
    upscale(diagonal.data(), 3, 3, 3, three.data(), 9, scratch);
    CHECK(three[3 * 9 + 3] == 1 && three[4 * 9 + 4] == 0 && three[5 * 9 + 5] == 0);
}

int main(int argc, char** argv) {
    testSearch();
    testUpscale();
    CHECK(argc == 4);
    Emulator e;
    CHECK(e.open(argv[1], argv[2], 44100));
    const uint32_t HP = 0x02000000, A = 1;
    run(e, 0, 10);
    uint32_t v = 0;
    CHECK(e.memory.read(HP, 4, v) && v == 100);
    CHECK((e.video()[0] & 0x00FFFFFF) == 0x0000FF || (e.video()[0] & 0x00FFFFFF) == 0x0000F8);

    // cari angka, kurangi HP, saring lagi
    CHECK(e.memory.start(4, false, 3, MemSearch::EQUAL, 100, 0) >= 1 && contains(e.memory, HP));
    run(e, A, 3); run(e, 0, 3);
    CHECK(e.memory.filter(MemSearch::EQUAL, 99, 0, false) == 1 && e.memory.address(0) == HP);

    // cari nilai tak diketahui
    CHECK(e.memory.start(4, false, 3, MemSearch::UNKNOWN, 0, 0) == (0x40000 + 0x8000) / 4);
    run(e, A, 3); run(e, 0, 3);
    CHECK(e.memory.filter(MemSearch::DECREASED_BY, 1, 0, false) >= 1 && contains(e.memory, HP));

    // save state lalu muat kembali
    CHECK(e.saveState(argv[3]));
    CHECK(e.memory.write(HP, 4, 7));
    CHECK(e.loadState(argv[3]));
    CHECK(e.memory.read(HP, 4, v) && v == 98);

    // kunci: HP tetap walau A ditekan
    CHECK(e.memory.freeze(HP, 4, 999));
    run(e, A, 3); run(e, 0, 3); run(e, A, 3);
    CHECK(e.memory.read(HP, 4, v) && v == 999);
    e.memory.unfreeze(HP);
    run(e, 0, 3); run(e, A, 3);
    CHECK(e.memory.read(HP, 4, v) && v == 998);

    // slot: muat bisa dibatalkan
    CHECK(e.memory.write(HP, 4, 55));
    CHECK(e.loadState(argv[3]) && e.memory.read(HP, 4, v) && v == 98);
    CHECK(e.canUndoLoad() && e.undoLoad() && e.memory.read(HP, 4, v) && v == 55);
    CHECK(!e.canUndoLoad() && !e.undoLoad());
    CHECK(!e.loadState("/tidak/ada") && !e.canUndoLoad());

    // rewind: rekam tiap 10 frame, paling banyak 5
    auto hp = [&]() { uint32_t x = 0; e.memory.read(HP, 4, x); return x; };
    CHECK(e.rewindIds().empty());  // mati secara bawaan
    e.configureRewind(10, 5);
    run(e, 0, 5);  // lepaskan A agar tekanan berikutnya dihitung
    e.configureRewind(0, 0);
    e.configureRewind(10, 5);
    CHECK(e.memory.write(HP, 4, 500));
    std::vector<uint32_t> values;
    for (int i = 0; i < 8; ++i) {
        run(e, A, 3); run(e, 0, 7);  // HP turun 1 tiap putaran
        values.push_back(hp());
    }
    CHECK(values.front() == 499 && values.back() == 492);
    std::vector<int64_t> ids = e.rewindIds();
    CHECK(ids.size() == 5);
    for (size_t i = 1; i < ids.size(); ++i) CHECK(ids[i] - ids[i - 1] == 10);
    CHECK(e.framesAgo(ids.back()) < 10 && e.framesAgo(ids.front()) >= 40);
    CHECK(e.rewindImage(ids[0]) && !e.rewindImage(-5) && !e.rewindTo(-5));
    CHECK((e.rewindImage(ids[0])[0] & 0x00FFFFFF) != 0);  // gambar ikut terekam
    CHECK(e.rewindTo(ids[1]));
    uint32_t atTarget = hp();
    CHECK(atTarget > 492 && atTarget < 499);
    CHECK(e.rewindIds().size() == 2 && e.framesAgo(ids[1]) == 0);
    // batalkan rewind, termasuk setelah bermain sebentar
    run(e, 0, 25);
    CHECK(e.undoLoad() && hp() == 492);
    CHECK(e.rewindIds() == ids);
    // rewind lalu lanjut bermain dari titik itu
    CHECK(e.rewindTo(ids[2]));
    uint32_t base = hp();
    run(e, 0, 3); run(e, A, 3); run(e, 0, 20);
    CHECK(hp() == base - 1);
    std::vector<int64_t> after = e.rewindIds();
    for (size_t i = 1; i < after.size(); ++i) CHECK(after[i] > after[i - 1]);
    e.configureRewind(10, 5);  // pengaturan sama tidak menghapus rekaman
    CHECK(e.rewindIds() == after);
    e.configureRewind(0, 5);
    run(e, 0, 30);
    CHECK(e.rewindIds().empty() && !e.canUndoLoad());
    e.configureRewind(10, 5);
    run(e, 0, 30);

    std::vector<int16_t> audio(8192);
    e.readAudio(audio.data(), 4096);
    e.runFrame(0);
    size_t n = e.readAudio(audio.data(), 4096);
    std::printf("sampel audio per frame: %zu\n", n);
    CHECK(n > 600 && n < 900);
    // emulator kedua (pratinjau) tanpa save tidak mengganggu emulator utama
    CHECK(e.memory.write(HP, 4, 321));
    {
        Emulator demo;
        CHECK(demo.open(argv[1], "", 44100));
        run(demo, 0, 10);
        CHECK(demo.memory.read(HP, 4, v) && v == 100);
        CHECK((demo.video()[0] & 0x00FFFFFF) != 0);
        run(demo, A, 3); run(demo, 0, 3);
        CHECK(demo.memory.read(HP, 4, v) && v == 99);
        CHECK(e.memory.read(HP, 4, v) && v == 321);
    }
    run(e, 0, 3);
    CHECK(e.memory.read(HP, 4, v) && v == 321);

    e.close();
    CHECK(!e.isOpen() && e.memory.start(4, false, 3, MemSearch::UNKNOWN, 0, 0) == 0);
    CHECK(e.open(argv[1], argv[2], 44100));  // buka ulang
    CHECK(e.rewindIds().empty() && !e.canUndoLoad());
    std::puts("SEMUA UJI LULUS");
}
