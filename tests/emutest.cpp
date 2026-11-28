#include <cstdio>
#include <cstdlib>
#include <vector>
#include "emulator.h"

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

int main(int argc, char** argv) {
    testSearch();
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

    std::vector<int16_t> audio(8192);
    e.readAudio(audio.data(), 4096);
    e.runFrame(0);
    size_t n = e.readAudio(audio.data(), 4096);
    std::printf("sampel audio per frame: %zu\n", n);
    CHECK(n > 600 && n < 900);
    e.close();
    CHECK(!e.isOpen() && e.memory.start(4, false, 3, MemSearch::UNKNOWN, 0, 0) == 0);
    CHECK(e.open(argv[1], argv[2], 44100));  // buka ulang
    std::puts("SEMUA UJI LULUS");
}
