# Tahap 0: Bukti konsep

## Hasil build dan uji emulator

28 Desember 2026. Build berhasil di macOS ARM64 dengan JDK 21, Gradle 8.9, Android SDK 35 dan NDK 29.0.14033849.

- Skrip membangun llama.cpp b13752 (commit `252282aaaa6bd9c04b2c07d3c9f6963640cb0643`). APK debug berisi `libllama-server.so` dan tujuh varian CPU ARM64.
- Seluruh 16 berkas native dalam APK (15 hasil skrip dan 1 dari AndroidX) lolos pemeriksaan alignment segmen ELF 16 KB. Emulator memakai halaman 4 KB. Uji pada perangkat 16 KB masih diperlukan.
- Emulator Android 14 ARM64 dengan 6 inti dan RAM 3.922 MB berhasil menyalin `TinyLlama-Indo-Chat-v.02.Q4_K_M.gguf` (637 MiB). Aplikasi memperkirakan kebutuhan RAM sekitar 980 MB dengan konteks 2048.
- SHA-256 model di penyimpanan aplikasi sama dengan file asli di Mac. Pemeriksaan ini dilakukan manual saat pengujian.
- Model menjawab lewat API lokal di `127.0.0.1:8080`. Isi jawaban kurang relevan dengan pertanyaan perkenalan. Permintaan `/v1/models` tanpa API key mendapat HTTP 401.
- Setelah 10 menit di layar Home, proses server yang sama masih aktif. Tombol **Cek server** menampilkan **Server hidup** dan endpoint `/health` mengembalikan HTTP 200.

| Thread | Token/detik di emulator | Token/detik di HP |
|---|---:|---:|
| 2 | 43,6 | — |
| 4 | 33,0 | — |
| 6 | 23,6 | — |

Angka ini berasal dari satu kali benchmark. Kecepatan dan kemampuan bertahan di latar belakang perlu diukur lagi di HP.

## Cara build (macOS)
1. Pasang Android Studio. Di SDK Manager > SDK Tools, pasang **NDK (r28 atau lebih baru)**.
2. `brew install cmake ninja git`
3. `./scripts/build-llama.sh`
4. Jalankan `ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew assembleDebug` dari folder proyek. Sesuaikan lokasi SDK jika berbeda.
5. APK tersedia di `app/build/outputs/apk/debug/app-debug.apk`. Sambungkan HP dengan USB debugging, cek `adb devices`, lalu jalankan `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Cara tes di HP
1. Unduh model GGUF kecil (di bawah 1 GB, kuantisasi Q4) ke HP.
2. Pilih file, tekan **Tes jawab**, lalu **Benchmark**.
3. Benchmark menghentikan server setelah selesai. Tekan **Tes jawab** lagi dan tunggu jawaban. Tekan Home, tunggu 10 menit, buka aplikasi, lalu tekan **Cek server**.

## Kriteria berhasil di HP
- [x] Skrip menghasilkan tujuh `libggml-cpu-*.so` dan APK memuat semuanya.
- [ ] Model menjawab
- [ ] Token/detik tercatat: 2 = ___, 4 = ___, 6 = ___
- [ ] Server masih hidup setelah di background

## Keterbatasan
Android dapat mematikan server di latar belakang karena aplikasi belum memakai foreground service. Cadangan RAM 300 MB dan ambang 80% masih berupa perkiraan. Aplikasi hanya menguji jumlah thread yang tersedia pada perangkat.

## Log error
`adb logcat -d > logcat.txt` dan `adb shell run-as id.siberllm.mobile cat files/server.log`
