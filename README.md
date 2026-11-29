# GBA Memori

Emulator Game Boy Advance untuk Android 7.0+ dengan pencarian memori.
Inti emulasinya [mGBA](https://github.com/mgba-emu/mgba) 0.10.5.

Repo dan APK **tidak berisi ROM**. Pakai homebrew atau dump dari kartu milik Anda.

## Mengambil APK
Tab **Actions** → run terbaru yang sukses → artifact `gba-memori-apk` → ekstrak → pasang.

## Bermain
- Tambah game lewat **Pilih folder ROM** atau **+ File**. File `.gba` dan `.zip` didukung.
- **SIMPAN / MUAT**: save state cepat ke slot pilihan. Save di dalam game disimpan otomatis.
- **CEPAT**: percepat sampai 4x, tanpa suara. Kecepatan nyata tergantung HP.
- Gamepad dan keyboard juga didukung.

## Tema aplikasi
**Kustomisasi → Tema warna** mengatur warna (Konsol Gelap, Konsol Terang, Ungu Senja,
Teal Klasik) dan tampilan: **Beranda konsol** (bawaan; pratinjau besar dengan rak cover yang
digeser ke samping) atau **Kisi**. Warna berlaku juga untuk menu dan panel memori.
Semua desain dibuat sendiri. Tema tombol layar saat bermain diatur terpisah.

## Paket dan slot skin
**Kustomisasi → Paket dan slot skin** menyediakan lima paket bawaan (Bahari, Antariksa,
Rimba Senja, Neon Kota, Tionghoa), lima **Slot Saya** untuk gambar sendiri, dan *Tanpa skin*. Skin tombol
game dan skin tampilan bisa dipilih terpisah. Paket tampilan membawa warna tulisannya sendiri.
Mengubah gambar saat memakai paket atau tanpa skin akan menyalinnya dulu ke Slot Saya yang kosong.
Semua gambar paket disusun dari bentuk buatan sendiri oleh `design/make_skins.py`.

**Paket Tionghoa**: tombol A/B berbentuk bunga plum, tombol bahu dengan gulungan ruyi, tombol menu
berbingkai jendela kisi, tombol arah dengan koin di tengah, serta latar malam purnama, pagoda, lampion,
dan karakter gadis berbusana hanfu (ilustrasi orisinal). Gambarnya dibuat oleh `design/make_tionghoa.py`
(`pip install cairosvg pillow`) dan dijalankan otomatis oleh Gradle sebelum build (perlu `python3` dan `pip`), jadi PNG-nya tidak ikut di repo.
Untuk melihat hasilnya tanpa build, jalankan skripnya sendiri.

## Mengatur tombol dan skin
Semua diatur dari beranda lewat tombol **Kustomisasi**, bukan saat bermain.

**Tombol game: posisi, ukuran, dan skin** membuka editor. Ketuk tombol untuk memilih dan geser
untuk memindahkan. Ukuran 50% sampai 200%. Tombol selain MENU bisa disembunyikan. Perubahan
disimpan otomatis. Ikon pencarian memori digeser langsung saat bermain seperti sebelumnya.

Skin tombol: **PNG dengan latar transparan** paling bagus. Gambar ditampilkan utuh di dalam
kotak tombol tanpa melar, dan daerah sentuhnya tetap kotak tombol itu. *Skin ditekan* opsional.
Untuk tombol arah pakai satu gambar salib persegi. Kejelasan tombol juga berlaku pada skin.

| Skin tampilan | Saran ukuran gambar |
|---|---|
| Latar beranda, latar menu, latar sekitar layar game | landscape, sekitar 1600x720 |
| Bar atas beranda | lebar, sekitar 1280x120 |
| Tombol aplikasi dan tombol utama | lebar, sekitar 384x128 (diregangkan mengikuti tombol) |
| Ikon pencarian memori | persegi, sekitar 192x192 |

Gambar yang besar otomatis diperkecil. Pakai gambar buatan sendiri atau yang boleh Anda gunakan.

## Daftar game
- Folder dibaca sampai 4 tingkat subfolder. ROM baru disalin ke aplikasi saat pertama kali dipilih.
  Sesudah menambah file ke folder, ketuk **Pindai**. Dari ZIP diambil file `.gba` pertama.
  Nama file menjadi nama game; file bernama sama dianggap game yang sama.
- Ketuk game untuk **pratinjau bergerak**; game baru bisa dimainkan setelah **Mainkan**.
  Pratinjau berupa cuplikan sekitar 3 detik terakhir dimainkan. Bila belum ada, ROM dijalankan
  sebagai demo dari awal tanpa suara, tanpa membaca atau menulis save.
- **Cover** otomatis mengikuti layar terakhir dimainkan. Bisa diganti dari galeri lewat
  **Ganti cover**, atau saat bermain lewat **MENU → State → Jadikan layar ini cover**.
- **Hapus dari daftar** tidak menghapus file asli, save, atau state.
- **Turbo**: aktifkan di **MENU → Pengaturan** untuk tombol **A»** dan **B»** (tahan untuk menekan
  berulang). Pada gamepad, tombol X dan Y menjadi turbo A dan B.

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
`tests/java.sh <folder build>` menguji penyalinan ROM dan ZIP.

## Lisensi
mGBA berlisensi MPL 2.0 (tidak diubah di proyek ini).
