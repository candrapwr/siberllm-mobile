<div align="center">

# SiberLLM Mobile

**Jalankan model AI langsung di Android. Gunakan sebagai chat offline atau server API dari HP.**

Impor model GGUF atau unduh langsung dari Hugging Face lewat aplikasi.
Cukup pilih model dan mulai chat. SiberLLM Mobile menangani pemuatan model dan
menjalankannya langsung di HP, bahkan tanpa internet setelah model tersimpan.

[Mulai pakai](#mulai-pakai) · [Tangkapan layar](#tangkapan-layar) · [API](#pakai-sebagai-server-api) · [Stack teknis](#stack-teknis) · [Build APK](#build-apk)

Bagian dari ekosistem [DataSiberLab](https://datasiber.com) · [Lisensi MIT](LICENSE)

</div>

## Tangkapan layar

<table>
  <tr>
    <th>Chat offline</th>
    <th>Model lokal</th>
    <th>Katalog GGUF</th>
    <th>Server API</th>
  </tr>
  <tr>
    <td><img src="docs/screenshots/chat.png" width="210" alt="Jawaban Gemma 3 1B dalam chat lokal" /></td>
    <td><img src="docs/screenshots/local-models.png" width="210" alt="Daftar GGUF tersimpan dengan tanda model aktif" /></td>
    <td><img src="docs/screenshots/catalog-files.png" width="210" alt="Varian GGUF, ukuran file, dan perkiraan kecocokan RAM" /></td>
    <td><img src="docs/screenshots/server.png" width="210" alt="Server API aktif di Wi-Fi beserta statistik dan log" /></td>
  </tr>
</table>

<details>
<summary>Lihat layar lainnya</summary>

| Layar | Pratinjau | Layar | Pratinjau |
| --- | --- | --- | --- |
| Splash screen | <img src="docs/screenshots/splash.png" width="190" alt="Splash screen SiberLLM" /> | Riwayat percakapan | <img src="docs/screenshots/history.png" width="190" alt="Riwayat chat tersimpan" /> |
| Pencarian Hugging Face | <img src="docs/screenshots/catalog-search.png" width="190" alt="Hasil pencarian repositori GGUF" /> | Unduhan terverifikasi | <img src="docs/screenshots/download.png" width="190" alt="Status unduhan GGUF pada versi sebelumnya" /> |
| Tanya jawab gambar | <img src="docs/screenshots/vision.png" width="190" alt="Contoh Gemma 3 4B menjawab pertanyaan tentang gambar pada uji vision" /> | Mode server | <img src="docs/screenshots/server-modes.png" width="190" alt="Pilihan Hanya HP, Jaringan lokal, dan ngrok" /> |
| Konfigurasi ngrok | <img src="docs/screenshots/ngrok.png" width="190" alt="Panel konfigurasi ngrok tanpa token" /> | Pengaturan | <img src="docs/screenshots/settings.png" width="190" alt="Pengaturan tema, Hugging Face, dan perangkat" /> |
| Info perangkat | <img src="docs/screenshots/device.png" width="190" alt="Chipset, CPU, RAM, dan penyimpanan internal" /> | Panjang konteks manual | <img src="docs/screenshots/context.png" width="190" alt="Input panjang konteks dalam token" /> |
| Tentang SiberLLM | <img src="docs/screenshots/about.png" width="190" alt="Info DataSiberLab dan datasiber.com" /> | | |

Screenshot diambil dari emulator Android. Tampilan vision, unduhan, dan server aktif berasal dari pengujian versi sebelumnya.

</details>

## Fitur

- **Chat offline.** Jawaban tampil bertahap dan bisa dihentikan. Panel Thinking bisa dibuka saat model mengirim proses berpikir dan tetap tersedia di riwayat. Chat mengirim riwayat giliran yang selesai dan menampilkan alasan berhenti atau pesan kesalahan dari llama.cpp.
- **Riwayat percakapan.** Buka percakapan lama atau hapus percakapan beserta pesan dan lampirannya dari menu Riwayat.
- **Model GGUF lokal.** Simpan beberapa model dan pilih mana yang aktif. Aplikasi memperkirakan kebutuhan RAM dari model dan panjang konteks. Kamu juga bisa mengatur jumlah thread dan konteks secara manual.
- **Katalog Hugging Face.** Cari repositori, bandingkan ukuran varian, lalu unduh dari aplikasi. Unduhan bisa dijeda dan dilanjutkan. Setelah verifikasi SHA-256, file masuk ke Model lokal. Varian yang sudah tersimpan ditandai di katalog.
- **Tanya jawab gambar.** Lampirkan gambar dari chat dengan Gemma 3 4B dan file proyektor `mmproj` yang cocok. Model vision memerlukan RAM lebih besar daripada model teks 1B.
- **Server kompatibel OpenAI.** Akses model dari HP yang sama, perangkat lain di Wi-Fi yang sama, atau melalui URL HTTPS ngrok. Tab **Server** menampilkan alamat API, jumlah permintaan, status HTTP, durasi, serta kecepatan jawaban terakhir.
- **Info perangkat.** Lihat chipset, CPU logis, arsitektur, RAM yang dilaporkan Android, dan kapasitas penyimpanan. Tema bisa mengikuti sistem atau dipilih manual.

## Mulai pakai

SiberLLM Mobile menargetkan **Android 10 atau lebih baru** pada perangkat **ARM64**. APK memuat mesin inferensi. File model diimpor atau diunduh terpisah.

1. [Build APK](#build-apk), lalu pasang ke HP atau emulator ARM64.
2. Buka **Model → Pilih file GGUF** untuk mengimpor file, atau **Model → Cari model** untuk mengunduh dari Hugging Face. Untuk percobaan awal, pilih **Gemma 3 1B Q4**.
3. Jika mengunduh, tunggu pemberitahuan **Unduhan berhasil**. Ketuk model di **Model lokal** untuk mengaktifkannya. Ikon tempat sampah di daftar yang sama menghapus model dari penyimpanan aplikasi setelah konfirmasi.
4. Buka **Chat** dan kirim pesan. Di **Pengaturan → Lanjutan**, **Context window** menentukan ruang untuk pesan, riwayat, dan keluaran. **Maks. token keluaran** diteruskan ke llama.cpp, dan pilihan Otomatis menggunakan bawaan mesin inferensi. Thinking effort diteruskan sebagai pilihan mode, sesuai dukungan model.

## Pakai sebagai server API

Pilih model terlebih dahulu. Di tab **Server**, pilih mode dan tekan **Mulai**.

| Mode | Akses |
| --- | --- |
| **Hanya HP** | Klien di HP yang sama, lewat `http://127.0.0.1:8080/v1` |
| **Jaringan lokal** | Klien di Wi-Fi yang sama, lewat alamat IP yang ditampilkan aplikasi |
| **ngrok** | Klien dari internet, lewat URL HTTPS ngrok. Memerlukan kredensial ngrok. |

Salin alamat dan API key dari aplikasi. Gunakan `GET /v1/models` untuk mendapatkan ID model dan `POST /v1/chat/completions` untuk chat. Contoh dari klien yang bisa menjangkau alamat API:

```bash
BASE_URL='http://127.0.0.1:8080/v1'
SIBERLLM_API_KEY='<API key dari tab Server>'
MODEL_ID='<ID dari respons GET /v1/models>'

curl "$BASE_URL/models" \
  -H "Authorization: Bearer $SIBERLLM_API_KEY"

curl -N "$BASE_URL/chat/completions" \
  -H "Authorization: Bearer $SIBERLLM_API_KEY" \
  -H 'Content-Type: application/json' \
  --data "{\"model\":\"$MODEL_ID\",\"messages\":[{\"role\":\"user\",\"content\":\"Halo, SiberLLM!\"}],\"stream\":true}"
```

Mode Wi-Fi memakai HTTP. Gunakan jaringan tepercaya untuk membawa isi percakapan dan API key. Saat server selesai dipakai, ketuk **Hentikan** di aplikasi atau notifikasi. [Panduan server, ngrok, dan hasil uji](docs/README_TAHAP_3.md)

## Stack teknis

| Komponen | Teknologi |
| --- | --- |
| Aplikasi Android | Kotlin, Jetpack Compose, dan Material 3 |
| Inferensi lokal | `llama.cpp` b13752, dikompilasi dengan Android NDK dan CMake untuk ARM64 |
| Riwayat dan model | Room (SQLite) untuk percakapan, penyimpanan internal aplikasi untuk file GGUF |
| Katalog dan unduhan | OkHttp untuk koneksi Hugging Face, WorkManager untuk unduhan dan proses verifikasi di latar belakang |
| Server API | Android Service yang dipakai bersama oleh Chat dan Server, dengan NanoHTTPD sebagai gateway API |
| Tunnel dan kredensial | SDK Java ngrok untuk akses HTTPS, Android Keystore untuk kunci enkripsi token |

Chat dan server memakai proses inferensi yang sama. Saat mode server aktif, aplikasi menjalankan layanan foreground dengan notifikasi dan tombol **Hentikan**. [Detail implementasi server](docs/README_TAHAP_3.md)

## Build APK

Siapkan JDK 17 atau lebih baru, Android SDK 35, NDK r28 atau lebih baru, CMake, Ninja, dan Git. Pada macOS, lokasi SDK bawaan Android Studio adalah `$HOME/Library/Android/sdk`.

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
./scripts/build-llama.sh
./gradlew assembleDebug
```

APK ada di `app/build/outputs/apk/debug/app-debug.apk`. Perintah pemasangan bila ADB sudah terhubung:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Jalankan unit test dengan `./gradlew testDebugUnitTest`. Tes mencakup pengiriman riwayat, parameter dan kesalahan inferensi, akhir streaming, serta batas koneksi.

## Status proyek

Chat offline, impor dan aktivasi model, unduhan Hugging Face, vision, serta API lokal dan ngrok sudah diuji di emulator ARM64. Pengujian lintas HP fisik lewat Wi-Fi dan kompatibilitas runtime pada perangkat dengan halaman memori 16 KiB masih diperlukan.

- [Tahap 0 · Build native dan uji dasar](docs/README_TAHAP_0.md)
- [Tahap 1 · Chat offline, model lokal, dan vision](docs/README_TAHAP_1.md)
- [Tahap 2 · Katalog dan unduhan Hugging Face](docs/README_TAHAP_2.md)
- [Tahap 3 · API lokal, Wi-Fi, dan ngrok](docs/README_TAHAP_3.md)
