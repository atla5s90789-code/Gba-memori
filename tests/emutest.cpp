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
    CHECK(m.start(2, true, 0x1234) == 1 && m.address(0) == 0x1004);
    CHECK(m.start(1, false, 0) == 16);
    CHECK(m.filter(MemSearch::UNCHANGED, 0) == 16);
    ram[7] = 5;
    CHECK(m.filter(MemSearch::INCREASED, 0) == 1 && m.address(0) == 0x1007);
    ram[7] = 3;
    CHECK(m.filter(MemSearch::DECREASED, 0) == 1);
    CHECK(m.filter(MemSearch::CHANGED, 0) == 0);
    // akses di luar rentang, tidak sejajar, atau lebar salah harus ditolak
    uint32_t v;
    CHECK(!m.read(0x0FFF, 1, v) && !m.read(0x1010, 1, v) && !m.read(0x100E, 4, v));
    CHECK(!m.write(0x1001, 2, 1) && !m.write(0x1000, 3, 1) && m.start(3, false, 0) == 0);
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
    CHECK(e.memory.start(4, true, 100) >= 1 && contains(e.memory, HP));
    run(e, A, 3); run(e, 0, 3);
    CHECK(e.memory.filter(MemSearch::EQUAL, 99) == 1 && e.memory.address(0) == HP);

    // cari nilai tak diketahui
    CHECK(e.memory.start(4, false, 0) == (0x40000 + 0x8000) / 4);
    run(e, A, 3); run(e, 0, 3);
    CHECK(e.memory.filter(MemSearch::DECREASED, 0) >= 1 && contains(e.memory, HP));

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
    CHECK(!e.isOpen() && e.memory.start(4, false, 0) == 0);
    CHECK(e.open(argv[1], argv[2], 44100));  // buka ulang
    std::puts("SEMUA UJI LULUS");
}
