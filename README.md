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
1. Tekan **MEMORI** (game dijeda), pilih 16 bit, isi `100`, tekan **= Angka** di bagian *Pencarian BARU*.
2. Kembali ke game sampai HP berubah, misalnya jadi 85.
3. Buka **MEMORI**, isi `85`, tekan **= Angka** di bagian *SARING*. Ulangi sampai hasilnya sedikit.
4. Ketuk alamatnya: ubah, kunci, beri nama, atau simpan ke daftar.

| Fitur | Kegunaan |
|---|---|
| Tak diketahui, lalu Naik / Turun / Berubah / Tetap | Nilai yang angkanya tidak terlihat, misalnya bar HP |
| Naik sebesar / Turun sebesar | Tahu selisihnya (kena damage 15), tidak tahu totalnya |
| ≠, >, <, Rentang | Tahu perkiraan nilai (rentang memakai dua kolom angka) |
| Bandingkan dengan nilai AWAL | Naik/turun/berubah/tetap dibanding saat pencarian dimulai |
| Bertanda (+/-) | Nilai yang bisa minus |
| Semua RAM / EWRAM / IWRAM | Mempersempit area |
| Urutan nilai, contoh `100,?,50` | Nilai bersebelahan dengan lebar yang sama; `?` bebas |
| Urungkan | Batalkan sampai 8 saringan terakhir |
| Ubah / kunci SEMUA | Muncul bila hasil 100 atau kurang |
| Penampil hex | Lihat dan ubah memori per byte |
| Tambah alamat | Buka alamat yang sudah diketahui |

Lebar, tanda, dan area dipilih saat pencarian baru. Saringan mengikuti pencarian yang berjalan.
Kalau tidak ketemu, coba lebar bit lain. Sebagian game menyamarkan nilai yang disimpan.

Yang dicari: EWRAM (`0x02000000`, 256 KB) dan IWRAM (`0x03000000`, 32 KB), pada alamat yang
sejajar dengan lebarnya. Kunci hilang saat game ditutup; daftar alamat tetap tersimpan.
Mengubah memori (terutama semua hasil sekaligus) bisa membuat game crash, jadi simpan dulu.

## Uji
`tests/run.sh <source mGBA> <folder build>` menjalankan uji dengan ROM buatan sendiri (`tests/testrom.s`).

## Lisensi
mGBA berlisensi MPL 2.0 (tidak diubah di proyek ini).
