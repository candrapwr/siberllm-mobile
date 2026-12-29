# Tahap 1 · Chat offline

Rancangan disetujui. APK debug versi 0.1 berhasil dibangun. Uji di HP ditunda. Pengujian dilakukan di emulator dengan jendela terbuka.

## Penyempurnaan tampilan

Header chat kini menampilkan tombol Riwayat, nama model beserta statusnya, dan tombol Chat baru. Ketuk nama model untuk membuka detail. Navigasi bawah memakai ikon dan label sejajar. Saat keyboard terbuka, navigasi disembunyikan agar ruang baca lebih luas. Pada layar sempit atau saat ukuran teks diperbesar, navigasi mengutamakan label.

Jarak antar pesan 12 dp, margin percakapan 14 dp, dan gelembung mengikuti panjang pesan hingga batas 86% lebar area chat. Tombol Kirim dan Stop menggunakan area sentuh 48 dp di dalam kolom pesan. Tampilan terang dan gelap, input keyboard, serta ukuran teks 150% dan 200% diperiksa di emulator.

Radius sudut gelembung kini 8 dp, kolom pesan 10 dp, dan tombol 7 dp. Detail model, pilihan tema, panjang konteks, jumlah thread, dan pesan kesalahan muncul sebagai panel dari bawah. Geser ke bawah, ketuk area di luar panel, atau tekan **Tutup** untuk menutupnya. Pilihan aktif ditandai dengan warna aksen dan centang.

Di emulator, panel detail model bisa ditutup dengan gestur. Perubahan tema dan jumlah thread berhasil diterapkan. File GGUF rusak memunculkan panel kesalahan dan model Gemma tetap terpilih.

## Layar dan alur

### Chat saat pertama dibuka

Pengguna memilih satu file GGUF dari perangkat. Setelah penyalinan dan pemeriksaan RAM, aplikasi kembali ke Chat. Model baru dimuat saat pengguna mengirim pesan pertama.

```text
Chat


         Pilih model untuk mulai chat
            [ Pilih file GGUF ]


     Chat          Model       Pengaturan
```

### Chat dengan model terpilih

```text
Riwayat        TinyLlama           Chat baru
               23 t/detik · 36 °C
─────────────────────────────────────────────
                  [ Kenapa langit biru? ]

Cahaya matahari terdiri dari berbagai warna.
Udara lebih banyak menyebarkan cahaya biru
ke segala arah.


Tulis pesan…                          [Kirim]
     Chat          Model       Pengaturan
```

Pesan pengguna memakai gelembung. Jawaban muncul bertahap sepanjang lebar layar. Tombol **Kirim** berubah menjadi **Stop** selama jawaban berlangsung. Ketuk baris status untuk melihat detail model, penggunaan RAM, dan kecepatan. Tampilkan suhu hanya jika perangkat menyediakannya, dengan sumber pengukuran di detail. Angka di atas hanya contoh.

### Riwayat chat

Ketuk ikon Riwayat di kiri atas untuk membuka riwayat. Pilih percakapan untuk melanjutkannya. Judul diambil dari pesan pertama.

```text
‹ Chat            Riwayat         [Chat baru]

Kenapa langit biru?                    Hari ini
Cara merawat tanaman                    Kemarin
```

### Model

```text
Model                        [Pilih file GGUF]

TinyLlama · 637 MB
Dipilih

Perkiraan kebutuhan RAM              980 MB
Estimasi RAM untuk model              2 GB

     Chat          Model       Pengaturan
```

Saat menyalin, tampilkan progres dan ukuran yang sudah disalin. Jika file rusak atau RAM kurang, jelaskan penyebabnya dan tawarkan pilihan file lain. Jika aplikasi berhenti saat memuat model, tampilkan tombol **Coba lagi** saat dibuka kembali.

### Pengaturan

Buka **Pengaturan → Info perangkat** untuk melihat chipset, jumlah CPU logis, arsitektur, RAM, serta kapasitas dan sisa penyimpanan internal. Pada Android 14 ke atas, **RAM fisik** tampil jika Android menyediakan kapasitas spesifikasi perangkat. **RAM terbaca Android** menunjukkan total yang dapat diakses sistem, termasuk pada versi Android sebelumnya.

Di **Pengaturan → Lanjutan → Panjang konteks**, masukkan jumlah token secara manual. Batas mengikuti metadata GGUF model yang aktif jika tersedia. Aplikasi memeriksa estimasi RAM saat konteks dinaikkan. **Pengaturan → Tentang SiberLLM** memuat informasi DataSiberLab dan tautan ke datasiber.com.

Tab **Model** menampilkan **Model lokal** dan menandai model aktif. Impor baru serta unduhan yang sudah dipilih lewat **Gunakan model** disimpan berdampingan dengan model sebelumnya. Model dari instalasi sebelum fitur ini ikut tampil, termasuk proyektor yang sudah dipasangkan.

Chat mengirim seluruh giliran yang sudah dijawab beserta pesan terbaru. Thinking tersedia di riwayat lokal. llama.cpp menghitung token dan melaporkan kesalahan jika konteks tidak mencukupi. Jika llama.cpp mengakhiri jawaban dengan `finish_reason: length`, chat menandai jawaban itu, termasuk saat percakapan dibuka kembali.

```text
Pengaturan

Tampilan                      Ikuti sistem  ›
Lanjutan                                    ›

     Chat          Model       Pengaturan
```

### Lanjutan

```text
‹ Pengaturan                      Lanjutan

Panjang konteks                     2.048  ›
Konteks yang lebih panjang butuh lebih banyak RAM.

Jumlah thread                           4  ›
Jumlah thread memengaruhi kecepatan dan suhu.
```

## Tampilan

IBM Plex Sans dibundel di APK. Gunakan latar terang #F6F8F8 atau gelap #17212A dan aksen #0B6E75 atau #6FC5CC. Ikuti ukuran teks sistem, gunakan target sentuh minimal 48 dp, dan beri label TalkBack untuk tombol ikon.

## Implementasi

- `MainActivity.kt` dan `ui/` untuk navigasi, layar, dan tema Compose.
- `ChatViewModel.kt` mengatur percakapan, pemuatan model, dan pemulihan setelah aplikasi berhenti.
- `LlamaServerProcess.kt` menggunakan OkHttp untuk menerima jawaban bertahap dari API lokal. Tombol Stop membatalkan permintaan dan menyimpan teks yang sudah diterima.
- `GgufReader.kt`, `ModelFit.kt` dan `DeviceInfo.kt` untuk validasi model dan pemeriksaan RAM.
- `data/` untuk riwayat chat di Room dan penyalinan model. Pengaturan tersimpan di SharedPreferences.

## Build dan uji

Jika pustaka native belum tersedia, ikuti [panduan Tahap 0](README_TAHAP_0.md). Jalankan `ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew assembleDebug` dari folder proyek. APK ada di `app/build/outputs/apk/debug/app-debug.apk`.

1. Buka emulator ARM64 dalam mode grafis, pasang APK, dan matikan Wi-Fi serta data seluler.
2. Pilih file GGUF dari Downloads. Setelah penyalinan, kirim pesan. Periksa jawaban bertahap dan tekan **Stop**.
3. Ketuk ikon Riwayat di kiri atas. Buat chat baru, lalu buka kembali percakapan sebelumnya.
4. Ubah tema, panjang konteks, dan thread di Pengaturan. Tutup dan buka ulang aplikasi untuk memeriksa riwayat dan pengaturan.
5. Hentikan aplikasi saat model sedang dimuat. Saat dibuka lagi, aplikasi harus menunggu tindakan pengguna sebelum memuat ulang.

## Hasil emulator · 28 Desember 2026

Android 14 ARM64, 6 inti, RAM 4 GB, TinyLlama Indo Chat Q4. Mode pesawat aktif, Wi-Fi mati, dan Android melaporkan tidak ada jaringan aktif.

- [x] Model disalin dengan progres. Chat offline menampilkan jawaban bertahap, kecepatan, dan suhu baterai.
- [x] Stop membatalkan generasi di server. Riwayat tersimpan saat APK dipasang ulang dan aplikasi dibuka kembali.
- [x] Mode gelap dan jumlah thread tersimpan. Panjang konteks mengikuti batas model, maksimal 2.048 token pada TinyLlama.
- [x] Saat aplikasi dihentikan paksa ketika memuat model, aplikasi menampilkan **Coba lagi**. Server baru berjalan setelah tombol ditekan.
- [x] File GGUF rusak ditolak. SHA-256 model sebelumnya tetap sama.
- [x] Qwen3 4B Q4_K_M ditolak sebelum disalin karena RAM kurang. TinyLlama tetap terpilih.

### Gemma 3 1B

`gemma-3-1b-it-Q4_0.gguf` (688 MiB) berhasil disalin dari Mac. SHA-256 file asli dan salinan aplikasi cocok. Estimasi RAM 1,0 GB dengan konteks 2.048 token dan 2 thread.

| Pesan | Hasil | Token/detik |
|---|---|---:|
| Sebutkan tiga warna pelangi | Merah, oranye, kuning | 40,8 |
| Urutkan ketiga warna tadi dari belakang | Kuning, oranye, merah | 46,1 |

Kedua angka berasal dari satu percakapan di emulator. Aplikasi menampilkan teks tebal dari penanda `**teks**`. Percakapan tetap tersedia setelah APK dipasang ulang.

## Uji gambar offline dengan Gemma 3 4B

Emulator SiberVision memakai Android 14 ARM64, RAM 8 GB, penyimpanan 16 GB, 4 thread, dan konteks 2.048 token. Aplikasi membaca model dan proyektor dari file lokal.

1. Di **Model**, pilih `gemma-3-4b-it-Q4_0.gguf`.
2. Kembali ke **Model**, ketuk **Pilih file mmproj**, lalu pilih `mmproj-model-gemma.gguf`.
3. Di **Chat**, ketuk **+** dan pilih gambar. Kirim pertanyaan atau langsung tekan Kirim untuk meminta deskripsi dalam bahasa Indonesia.

Gambar disimpan sebagai JPEG di penyimpanan aplikasi, dengan sisi terpanjang hingga 896 piksel. Riwayat menyimpan referensi ke gambar agar model bisa menjawab pertanyaan lanjutan. Dukungan proyektor saat ini terbatas pada Gemma 3 dengan dimensi embedding 2560.

Hasil uji tanpa jaringan pada 28 Desember 2026. Gemma mengenali pilihan **Gelap** tetapi awalnya menyebut judul halaman **Pengaturan**. Pertanyaan lanjutan tentang teks di kiri tombol X pada panel bawah menghasilkan jawaban yang tepat, **Tampilan**.

- Pemuatan model dan proyektor sekitar 12 detik. Pemrosesan gambar dan pertanyaan pertama sekitar 54 detik, lalu 35 token dihasilkan dalam 2,9 detik (11,6 token/detik).
- Pertanyaan lanjutan membutuhkan sekitar 2,9 detik dengan konteks yang sudah ada.
- Puncak memori proses server sekitar 5,5 GiB (RSS, termasuk pemetaan file). Cadangan estimasi RAM untuk vision dinaikkan menjadi 2 GiB di luar ukuran proyektor dan perkiraan kebutuhan model teks.

## Batasan

Estimasi RAM menggunakan ukuran file, cache konteks, dan cadangan 300 MB. Validasi GGUF memeriksa header dan metadata, sedangkan llama.cpp memeriksa data model saat dimuat. Jawaban TinyLlama dalam bahasa Indonesia kadang kurang relevan. Pengujian TalkBack dan pengujian fisik di HP masih tertunda.
