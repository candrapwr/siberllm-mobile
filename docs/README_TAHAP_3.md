# Tahap 3 · Bind Service

APK debug 0.3.1 menyediakan API kompatibel OpenAI melalui **Hanya HP**, **Jaringan lokal**, atau **ngrok**. Reverse SSH ke VPS ditunda.

## Menjalankan server

1. Pilih model di tab **Model**. Buka tab **Server**, lalu ketuk **Mode**.
2. Pilih **Hanya HP** untuk mengakses `http://127.0.0.1:8080/v1` dari perangkat yang sama. Pilih **Jaringan lokal** untuk menerima koneksi melalui IP Wi-Fi yang ditampilkan aplikasi.
3. Tekan **Mulai**, lalu izinkan notifikasi agar tombol **Hentikan** muncul di sana. Tunggu status **Aktif**.
4. Salin alamat API dan API key ke aplikasi klien. Pilih nama model yang diberikan oleh `GET /v1/models`. Gunakan `POST /v1/chat/completions` dengan `stream: true` untuk jawaban bertahap.
5. Tekan **Hentikan** di tab Server atau di notifikasi sebelum mengganti mode, model, atau konfigurasi konteks dan thread.

Kunci baru dibuat setiap kali server dimulai. Gunakan header `Authorization: Bearer <API key>`. HTTP biasa mengirim isi chat dan kunci tanpa enkripsi. Gunakan Wi-Fi tepercaya. Jika alamat IP berubah atau Wi-Fi terputus, server berhenti dan harus dimulai kembali secara manual.

## Statistik dan log

Layar Server menampilkan jumlah permintaan API, permintaan yang sedang diproses, kegagalan, kecepatan jawaban terakhir, dan suhu baterai. Log menyimpan 100 permintaan terakhir di memori dengan waktu, rute, status HTTP, dan durasi. Log ini tidak menyimpan kunci atau isi percakapan. Statistik direset saat server dimulai kembali.

## Implementasi

- `ModelService.kt` mengelola satu proses model untuk Chat dan Server. UI terhubung melalui `bindService`. Saat pengguna menekan **Mulai**, service berjalan di foreground dengan notifikasi dan aksi berhenti.
- `WifiAddress.kt` mengikuti perubahan alamat IPv4 pada jaringan Wi-Fi. `ApiGateway.kt` mendengarkan hanya pada alamat yang dipilih di port 8080. Proses llama-server menggunakan `127.0.0.1:8081` dengan kunci internal tersendiri.
- Gateway melayani dua rute API. NanoHTTPD menerima maksimal 12 koneksi pada satu waktu, termasuk koneksi sebelum pemeriksaan API key. Koneksi di atas batas ditutup. Header dan body dibatasi hingga 15 detik, dengan batas total 6 menit per koneksi. Maksimal empat permintaan diteruskan ke mesin model, dengan body maksimum 4 MiB. Model memproses satu jawaban dalam satu waktu.
- Gateway meneruskan `max_completion_tokens` (diprioritaskan jika `max_tokens` juga dikirim), `seed`, dan `response_format`. Tool bertipe `function` beserta `tool_choice` dan `parallel_tool_calls` diteruskan untuk model dengan template yang mendukung tool calling. Fungsi dijalankan oleh klien. Parameter yang tidak didukung ditolak dengan HTTP 400 dan nama parameter pada `error.param`.
- Tipe foreground service `specialUse` dipakai untuk inferensi lokal yang dimulai pengguna. Jika didistribusikan melalui Google Play, deklarasinya perlu ditinjau. [Tipe layanan Android](https://developer.android.com/develop/background-work/services/fgs/service-types)

## Build dan uji

Jalankan `ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew assembleDebug` dari folder proyek. Jika pustaka native belum ada, ikuti [Tahap 0](README_TAHAP_0.md). APK ada di `app/build/outputs/apk/debug/app-debug.apk`.

Hasil uji di emulator Android 14 ARM64 dengan Gemma 3 1B, 2 thread, dan konteks 2.048 token.

- [x] Mode Hanya HP menjawab daftar model dan chat dengan HTTP 200. Tanpa kunci atau dengan kunci salah, server mengembalikan HTTP 401. Rute di luar API mengembalikan HTTP 404.
- [x] Mode Jaringan lokal mendeteksi `10.0.2.16` dan menerima permintaan pada alamat itu dari dalam emulator. Streaming selesai dengan `[DONE]`. Log mencatat 4 permintaan, 2 penolakan yang disengaja, dan 10,1 token/detik pada jawaban tersebut.
- [x] API tetap merespons setelah menekan Home. Aksi Hentikan di notifikasi dan pemutusan Wi-Fi sama-sama menutup server. Penghentian saat model dimuat juga berhasil.
- [ ] Uji dari laptop ke HP fisik di Wi-Fi yang sama. IP emulator bersifat virtual. Jaringan tamu dapat mengisolasi perangkat.
- [x] Dari Mac, URL HTTPS ngrok mengembalikan HTTP 401 tanpa API key. Dengan API key, daftar model dan chat mengembalikan HTTP 200. Gemma 3 1B mengirim tujuh potongan jawaban SSE, diikuti `[DONE]`.
- [x] Tombol **Hentikan** menutup tunnel. URL publik berhenti melayani API, dan token uji dihapus dari emulator.
- [ ] Reverse SSH ke VPS ditunda.

Uji ulang mode **Hanya HP** dengan Gemma 3 1B mengonfirmasi bahwa `max_completion_tokens=5` menghasilkan lima token dan `finish_reason: length`, `response_format` menghasilkan objek JSON, dan permintaan tool pada model tanpa dukungan mengembalikan HTTP 400 dengan `error.param`. Pembatas koneksi diuji dengan unit test di loopback. Uji ulang tunnel ngrok masih tertunda.

## Mode ngrok

Di tab **Server**, pilih mode **ngrok**, simpan kredensial ngrok, lalu tekan **Mulai**. Anda bisa memakai authtoken atau access token dengan izin `tunnel:start`. Setelah status **Aktif**, salin URL HTTPS yang ditampilkan dan API key SiberLLM ke klien. [Dokumentasi access token ngrok](https://ngrok.com/docs/iam/access-tokens)

SDK Java ngrok membuka koneksi keluar dari perangkat dan meneruskan permintaan ke gateway `127.0.0.1:8080`. Klien memakai API key SiberLLM, sementara kredensial ngrok disimpan terenkripsi melalui Android Keystore.

```text
Server
Gemma 3 1B                         [Mulai]
Mode                               ngrok ›
Koneksi                     Belum terhubung
Authtoken                      Atur token ›
```

Panel pengaturan pertama kali

```text
ngrok                                   ×
Authtoken                    ••••••••••••
[Simpan token]
```

Ketika tersambung

```text
Server
Gemma 3 1B                      [Hentikan]
Mode                                ngrok
Koneksi                             Aktif
Alamat API
https://contoh.ngrok-free.app/v1    Salin
API key                    •••••••• Salin
```

Log dan statistik API juga berlaku untuk permintaan lewat ngrok. Pemantauan saat ngrok kehabisan percobaan sambung ulang sudah ditambahkan dan dikompilasi, tetapi skenario putus jaringan ini belum diuji. Pustaka ngrok bawaan memiliki alignment ELF 4 KiB. Uji runtime pada perangkat dengan halaman 16 KiB masih diperlukan.

Referensi [SDK Java ngrok](https://github.com/ngrok/ngrok-java), [pustaka Android ARM64](https://repo.maven.apache.org/maven2/com/ngrok/ngrok-java-native/1.2.1/), dan [batas paket gratis](https://ngrok.com/docs/pricing-limits/free-plan-limits).
