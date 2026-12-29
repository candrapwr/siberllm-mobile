# Tahap 2 · Unduh model dari Hugging Face

APK debug 0.2 sudah dibangun dan diuji di emulator Android 14 ARM64 dengan jendela terbuka. Uji di HP ditunda.

## Layar Model

```text
Model
Gemma 3 1B                           Dipilih
688 MB · RAM sekitar 1 GB

[ Cari model ]       [ Pilih file GGUF ]
──────────────────────────────────────────
Unduhan
Gemma 3 1B · Q4_0
240 dari 688 MB                      Jeda
━━━━━━━━━━━━─────────────────────────────

   Chat         Model          Pengaturan
```

Bagian Unduhan menampilkan progres, jeda, atau kendala transfer. Setelah file tersimpan, layar Model menampilkan pemberitahuan sukses dan file muncul di daftar Model lokal. Jika model aktif mendukung gambar, kontrol proyektor tetap muncul di layar ini.

## Pencarian

```text
‹  Cari model
[ gemma 3 1b                         × ]

gemma-3-1b-it-GGUF                      ›
unsloth
─────────────────────────────────────────
gemma-3-1b-it-qat-q4_0-gguf             ›
google · Akses terbatas
```

Cari repositori GGUF lewat API Hugging Face. Tampilkan pemilik model dan status akses. Jika jaringan terputus, tampilkan **Coba lagi** dan akses ke file lokal. Nama repositori di atas merupakan contoh. Status akses diambil dari API.

## File model

```text
‹  File model

unsloth
gemma-3-1b-it-GGUF
Estimasi RAM untuk model · 2,1 GB

File GGUF (2)
gemma-3-1b-it-Q4_0.gguf                  ›
688 MB · Sudah tersimpan
gemma-3-1b-it-Q4_K_M.gguf                ›
769 MB · Kemungkinan muat
```

Ukuran dan kelayakan di atas adalah contoh. Katalog menandai file lokal yang cocok berdasarkan ukuran dan SHA-256. Sebelum mengunduh, aplikasi membandingkan ukuran file dan cadangan RAM dengan memori tersedia. Kebutuhan cache sesuai konteks diperiksa saat model diaktifkan.

## Panel unduhan

```text
Unduh model                            ×
gemma-3-1b-it-Q4_0.gguf
Ukuran                            688 MB
Ruang kosong                       5 GB
RAM                      Kemungkinan muat

            [ Unduh 688 MB ]
```

Panel digeser ke bawah untuk ditutup. Saat transfer berjalan, pengguna bisa memilih **Jeda**, **Lanjutkan**, atau **Batalkan**. Setelah pemeriksaan ukuran, SHA-256, dan GGUF berhasil, aplikasi menyimpan file ke **Model lokal**. Pengguna memilih model aktif dari daftar tersebut. Bila checksum tidak tersedia, aplikasi menampilkan alasan dan menonaktifkan unduhan.

## Akses terbatas

```text
Hugging Face                           ×
[ Token akses                     Tampilkan ]
[ Simpan token ]

              Hapus token
```

Model publik bisa diunduh tanpa token. Untuk model terbatas, sediakan tautan ke halaman permintaan akses dan pilihan menyimpan token di Pengaturan. Gunakan Android Keystore untuk mengenkripsi token dan hindari menyertakannya dalam log.

## Implementasi

- `ui/` untuk pencarian, daftar file, dan panel unduhan memakai komponen Panel yang sudah ada.
- `data/` untuk katalog Hugging Face dengan OkHttp, status unduhan di Room, dan token terenkripsi.
- WorkManager untuk transfer, jeda, pemulihan setelah aplikasi ditutup, dan verifikasi file. Simpan revisi sumber dan periksa respons HTTP sebelum menambahkan data ke file parsial.
- `ModelStore.kt` untuk pemeriksaan GGUF dan RAM. `ChatViewModel.kt` mengaktifkan file yang telah diverifikasi dan membuka chat baru.

## Build dan cara uji

Jika pustaka native belum tersedia, ikuti [panduan Tahap 0](README_TAHAP_0.md). Jalankan `ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew assembleDebug`, lalu pasang APK dari `app/build/outputs/apk/debug/app-debug.apk`.

1. Buka **Model → Cari model**, cari `gemma 3 1b`, lalu pilih repositori `unsloth` dan file Q4_0.
2. Tekan **Unduh**, lalu **Jeda**. Setelah aplikasi dibuka kembali, pilih **Lanjutkan**.
3. Tunggu status **Unduhan berhasil**, pilih model dari **Model lokal**, matikan jaringan, lalu kirim pesan.
4. Di Pengaturan → Hugging Face, simpan atau hapus token akses bila diperlukan.

## Hasil pengujian

Metadata [Gemma 3 1B dari unsloth](https://huggingface.co/unsloth/gemma-3-1b-it-GGUF/tree/main) menunjukkan ukuran 721.918.496 byte untuk Q4_0. SHA-256 cocok dengan file lokal yang dipakai di Tahap 1. Pemeriksaan ini dilakukan dari Mac.

- [x] Pencarian Gemma 3 1B menampilkan varian dan ukuran file dari Hugging Face.
- [x] Jeda pada 36 MB. Setelah aplikasi dihentikan paksa dan dibuka kembali, unduhan dilanjutkan dari posisi tersebut.
- [x] Ukuran 721.918.496 byte dan SHA-256 cocok. Salinan sementara dengan satu byte yang diubah ditolak dan dihapus. SHA-256 model aktif tetap sama.
- [x] Model terverifikasi menjawab pertanyaan tentang buah tropis tanpa jaringan dengan kecepatan 45,1 token/detik pada satu percakapan.
- [x] Token dummy tersimpan sebagai data terenkripsi dan berhasil dihapus.
- [ ] Uji akses model terbatas dengan akun yang telah mendapat izin.

## Batasan

Aplikasi menangani satu unduhan pada satu waktu. Katalog menampilkan hingga 50 repositori per pencarian dan hanya mendukung file GGUF tunggal dengan checksum SHA-256. Proyektor gambar masih dipilih melalui file lokal. Estimasi RAM sebelum unduhan memakai ukuran file dan cadangan 300 MB. Pemeriksaan cache konteks dilakukan saat aktivasi.

Referensi [Hub API](https://huggingface.co/docs/hub/en/api), [unduhan file](https://huggingface.co/docs/huggingface_hub/en/package_reference/file_download), dan [model terbatas](https://huggingface.co/docs/hub/en/models-gated).
