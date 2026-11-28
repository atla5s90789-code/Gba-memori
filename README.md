# GBA Memori

Emulator Game Boy Advance untuk Android 7.0+ dengan pencarian memori.
Inti emulasinya [mGBA](https://github.com/mgba-emu/mgba) 0.10.5.

Repo dan APK **tidak berisi ROM**. Pakai homebrew atau dump dari kartu milik Anda.

## Mengambil APK
Tab **Actions** → run terbaru yang sukses → artifact `gba-memori-apk` → ekstrak → pasang.

## Bermain
- **Tambah ROM (.gba)** lalu ketuk nama ROM. Tekan lama untuk menghapus.
- **SIMPAN / MUAT**: satu slot save state per game. Save di dalam game disimpan otomatis.
- **CEPAT**: percepat sampai 4x, tanpa suara. Kecepatan nyata tergantung HP.
- Gamepad dan keyboard juga didukung.

## Mencari memori (contoh HP = 100)
1. Tekan **MEMORI** (game dijeda), pilih 16 bit, isi `100`, tekan **Cari angka (baru)**.
2. Kembali ke game sampai HP berubah, misalnya jadi 85.
3. Buka **MEMORI**, isi `85`, tekan **= Angka**. Ulangi sampai hasilnya sedikit.
4. Ketuk alamatnya: **Ubah**, **Kunci**, atau **Simpan ke daftar**.

Kalau angkanya tidak terlihat (misalnya bar HP): tekan **Nilai tak diketahui (baru)**,
lalu saring dengan **Turun**, **Naik**, **Berubah**, atau **Tetap**.
Kalau tidak ketemu, coba lebar bit lain. Sebagian game menyimpan nilai dalam bentuk yang disamarkan.

Yang dicari: EWRAM (`0x02000000`, 256 KB) dan IWRAM (`0x03000000`, 32 KB).
Nilai dibaca tanpa tanda, pada alamat yang sejajar dengan lebarnya.
Kunci hilang saat game ditutup; daftar alamat tetap tersimpan. Mengubah memori bisa membuat
game rusak atau crash, jadi simpan dulu.

## Uji
`tests/run.sh <source mGBA> <folder build>` menjalankan uji dengan ROM buatan sendiri (`tests/testrom.s`).

## Lisensi
mGBA berlisensi MPL 2.0 (tidak diubah di proyek ini).
