# ZINK ELEKTRONIK 1.0.2

Aplikasi Android TV / Google TV untuk memutar playlist M3U dan M3U8 dari sumber yang Anda miliki atau berhak gunakan.

## Baru: Remote Config & failover 1.0.2

- Ubah API utama atau tambah API/M3U secara terpusat melalui `config/servers.json` tanpa rebuild APK setelah pemasangan awal.
- ARTv aktif secara default; dua contoh server lain dinonaktifkan hingga URL sah dimasukkan.
- Prioritas server, penonaktifan, failover katalog/playlist, cache konfigurasi persisten dan fallback bawaan APK.
- GitHub Actions otomatis menyesuaikan URL Remote Config dengan repository public pada branch `main`. Untuk repo private, gunakan file konfigurasi public terpisah dan repository variable `ZINK_REMOTE_CONFIG_URL`.
- Workflow validasi JSON terpisah; build tidak dipicu oleh perubahan yang hanya menyentuh `config/servers.json`.
- Buka [PANDUAN-SERVER.md](PANDUAN-SERVER.md) untuk panduan langkah demi langkah, format API, cara build lokal, dan batasan.

## Fitur awal

- Identitas aplikasi baru: **ZINK ELEKTRONIK**
- Logo launcher dan banner Android TV baru.
- Kotlin + Jetpack Compose.
- Media3 / ExoPlayer dengan dukungan HLS dan DASH non-DRM.
- Katalog playlist utama diarahkan ke endpoint katalog yang ditemukan pada APK referensi.
- Tambah beberapa server M3U/M3U8 langsung dari menu **SERVER**.
- Pencarian channel, kategori, dan favorit.
- Mendukung metadata `tvg-logo`, `tvg-id`, dan `group-title`.
- Mendukung header standar `User-Agent`, `Referer`, dan `Origin` dari playlist.
- Tidak menyalin endpoint heartbeat, installation ID, sistem update, kode proprietary, atau aset branding APK asal.

## Catatan integrasi katalog utama

Endpoint katalog yang ditemukan pada APK referensi:

```text
https://artv.mannafstore.com/api/v1/android/playlists
```

Aplikasi ini hanya mencoba membaca katalog playlist dari endpoint tersebut. Akses endpoint dan penggunaan playlist/siaran tetap harus mendapat izin dari pemilik layanan dan pemegang hak siar.

Respons endpoint tidak dapat diverifikasi pada saat proyek disiapkan. Adapter JSON menerima array langsung atau array di dalam salah satu properti umum: `online_playlists`, `playlists`, `sources`, `items`, atau `data`. Setiap item diharapkan memiliki nama (`name`, `title`, `label`, atau variasinya) dan URL (`url`, `source_url`, `playlist_url`, `m3u_url`, atau variasinya).

Jika struktur API sebenarnya berbeda, sesuaikan `CatalogRepository.kt` berdasarkan contoh JSON resmi dari pemilik API. Jangan menambahkan API key atau kredensial milik aplikasi lain tanpa izin.

## Menambah server siaran lain

1. Jalankan aplikasi.
2. Buka tab **SERVER**.
3. Pilih **Tambah server**.
4. Isi nama server dan URL HTTPS playlist M3U/M3U8.
5. Pilih server yang ingin digunakan.

Playlist dan URL stream harus menggunakan HTTPS serta sah untuk digunakan. Pemutar tidak mengimpor `license_key`, `license_type`, atau instruksi DRM dari playlist. Stream yang membutuhkan DRM tidak akan diputar oleh versi awal ini.

## Build lokal

Persyaratan:
- Android Studio yang mendukung Android Gradle Plugin 8.7.3.
- JDK 17.
- Android SDK Platform 35.
- Gradle 8.9.

Langkah:
1. Buka folder proyek ini di Android Studio.
2. Pastikan SDK Platform 35 terpasang.
3. Sync Gradle.
4. Jalankan konfigurasi `app` pada perangkat Android TV, Google TV, atau emulator.

Atau dari terminal setelah Gradle dan Android SDK tersedia:

```bash
gradle assembleDebug
```

APK debug akan dibuat di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Build otomatis GitHub Actions

Workflow di `.github/workflows/android.yml` membangun APK debug dan mengunggahnya sebagai artifact setiap kali workflow dijalankan.

## Push ke GitHub

```bash
git init
git add .
git commit -m "Initial Zink Elektronik Android TV app"
git branch -M main
git remote add origin https://github.com/USERNAME/zink-elektronik.git
git push -u origin main
```

Ganti `USERNAME` dan URL repository dengan repository GitHub Anda.

## Struktur proyek

```text
app/
  src/main/
    java/id/zink/elektronik/tv/
      MainActivity.kt
      data/
        AppConfig.kt
        CatalogRepository.kt
        M3uParser.kt
        PlaylistRepository.kt
        SourceStore.kt
      model/
        Channel.kt
    res/
      drawable/
      mipmap-anydpi-v26/
      values/
.github/workflows/
```

## Audit ringkas APK referensi

- Package lama: `com.arif.aplikasitv`
- Implementasi UI terdeteksi: Kotlin dan Jetpack Compose.
- Manifest: min SDK 23, target SDK 37.
- Aset berisi beberapa playlist M3U dan backup playlist.
- String aplikasi memuat endpoint katalog playlist, heartbeat, dan app update. Hanya URL katalog playlist yang disiapkan sebagai konfigurasi opsional pada proyek baru.
- APK referensi juga memuat sejumlah instruksi DRM. Kunci DRM dan URL stream pihak ketiga tidak disalin ke proyek ini.

## Lisensi dan hak konten

Kode aplikasi baru ini dibuat terpisah dari APK referensi. Hak atas endpoint katalog, logo channel, metadata, dan stream tetap berada pada pemilik masing-masing. Pastikan izin penggunaan dan distribusi sudah diperoleh sebelum merilis aplikasi.

## Pembaruan 1.0.1

Pemilik proyek menyatakan memiliki izin penggunaan API katalog ARTv. Endpoint utama tetap sama. Pemeriksaan statis APK menemukan field `success`, `data`, `is_active`, `name`, `server_slot`, `server_number`, `id`, dan `source_url`; adapter kini memperhitungkan status aktif, penolakan API, dan identitas server. Struktur respons aktual masih perlu dikonfirmasi dengan sampel resmi. Server manual tetap tersedia jika katalog gagal dimuat; katalog terakhir dipertahankan dalam memori selama aplikasi berjalan. Workflow menjalankan unit test parser sebelum menghasilkan APK debug.

Uji lokal: `gradle testDebugUnitTest assembleDebug`. Tes menggunakan data sintetis, bukan respons API asli. Build dan tes Android belum dijalankan di lingkungan audit karena SDK/Gradle tidak tersedia.
