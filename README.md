# GBA Memori

Emulator Game Boy Advance untuk Android 7.0+ dengan pencarian memori.
Inti emulasinya [mGBA](https://github.com/mgba-emu/mgba) 0.10.5.

Repo dan APK **tidak berisi ROM**. Pakai homebrew atau dump dari kartu milik Anda.

## Mengambil APK
Tab **Actions** → run terbaru yang sukses → artifact `gba-memori-apk` → ekstrak → pasang.

## Bermain
- **Tambah ROM (.gba)** lalu ketuk nama ROM. Tekan lama untuk menghapus.
- **SIMPAN / MUAT**: save state cepat ke slot pilihan. Save di dalam game disimpan otomatis.
- **CEPAT**: percepat sampai 4x, tanpa suara. Kecepatan nyata tergantung HP.
- Gamepad dan keyboard juga didukung.

## Save state dan rewind
Tombol **MENU** membuka tiga tab; tombol **REWIND** langsung ke tab Rewind. Game dijeda selama menu terbuka.

- **State**: 10 slot bergambar dan bertanggal, ditambah slot *Otomatis* bila ada.
  State satu slot dari versi lama menjadi Slot 1 (tanpa gambar sampai disimpan ulang).
- **Rewind**: pilih titik lewat geseran atau deretan gambar, lalu *Kembali ke titik ini*.
- **Pengaturan**: slot cepat, konfirmasi muat, simpan dan muat otomatis, jarak dan jumlah rekaman rewind.
- **Batalkan muat / rewind terakhir** mengembalikan kondisi sebelumnya (satu tingkat).

Rekaman rewind disimpan di RAM (bawaan: tiap 1 detik, 60 gambar, kira-kira 32 MB) dan hilang
saat game ditutup. Rewind memutar balik kondisi konsol, tetapi tidak file save dalam game.
Simpan otomatis baru aktif setelah sekitar 10 detik bermain.

## Tampilan
Di **MENU → Pengaturan**: peningkatan gambar (asli, Scale2x/3x/4x), ukuran layar (pas, kelipatan
bulat, penuh), efek scanline atau kisi LCD, dan penghalusan. Resolusi asli GBA tetap 240x160;
pengaturan ini mengubah cara gambar diperbesar, tidak menambah detail.

## Tema tombol dan ikon
Di **MENU → Pengaturan → Tombol layar**: tema Genggam Gelap, Genggam Perak, atau Klasik, dengan
tiga tingkat kepekatan. Tombol arah berupa satu salib; sentuh di sudutnya untuk arah diagonal.
Tema dan ikon aplikasi adalah desain sendiri. Ikon aplikasi dibuat oleh `design/make_icons.py`.

## Mencari memori
Ketuk **ikon kaca pembesar** (bisa digeser). Game dijeda selama panel terbuka.

| Tab | Isi |
|---|---|
| **Cari** | Cari baru, Saring, Urungkan, dan daftar hasil |
| **Tersimpan** | Alamat yang disimpan per game, tambah alamat manual |
| **Memori** | Penampil hex EWRAM dan IWRAM |

- **Ketuk baris** untuk ubah, kunci, beri nama, atau lihat di tab Memori.
- **Centang** beberapa baris, lalu pakai bar bawah: Ubah, Kunci, Lepas, Simpan, Buang.
  **Buang** menghapus dari daftar di tab Tersimpan; di tab Cari hanya mengosongkan pilihan.
- **Semua** memilih semua hasil bila jumlahnya 100 atau kurang, selain itu hanya halaman yang terlihat.

Contoh HP = 100: **Cari baru** → 16 bit, *Sama dengan*, `100` → main sampai HP 85 →
**Saring** → *Sama dengan* `85` → ulangi sampai hasil sedikit.
Bar HP tanpa angka: **Cari baru** *Tidak diketahui*, lalu **Saring** *Turun* / *Tetap*.

Pencarian mencakup EWRAM (`0x02000000`, 256 KB) dan IWRAM (`0x03000000`, 32 KB), pada alamat
yang sejajar dengan lebarnya. Kunci hilang saat game ditutup; daftar alamat tetap tersimpan.
Mengubah memori bisa membuat game crash, jadi simpan state dulu.

## Uji
`tests/run.sh <source mGBA> <folder build>` menjalankan uji dengan ROM buatan sendiri (`tests/testrom.s`).

## Lisensi
mGBA berlisensi MPL 2.0 (tidak diubah di proyek ini).
