# Audit teknis APK referensi

File yang diperiksa: `ARTV 1.1.3 OS6-14.apk`

## Fakta yang terbaca dari APK

- Package Android: `com.arif.aplikasitv`
- UI utama menggunakan Kotlin dan Jetpack Compose.
- Manifest menyatakan min SDK 23, target SDK 37, dan `versionName` 1.0.
- Manifest APK asal juga menandai `debuggable=true`, `allowBackup=true`, dan `usesCleartextTraffic=true`; proyek baru menonaktifkan ketiganya.
- APK memiliki beberapa DEX (`classes.dex` sampai `classes11.dex`).
- Asset memuat playlist M3U, backup playlist, dan beberapa gambar splash/launcher.
- String pada DEX memuat endpoint:
  - `https://artv.mannafstore.com/api/v1/android/playlists`
  - `https://artv.mannafstore.com/api/v1/android/heartbeat`
  - `https://artv.mannafstore.com/api/v1/android/app-update`

## Keputusan clean-room

Proyek ZINK ELEKTRONIK:
- memakai package dan implementasi baru;
- tidak menggunakan ulang kode hasil dekompilasi;
- tidak menggunakan ulang logo/banner aplikasi asal;
- hanya menyimpan endpoint katalog playlist sebagai konfigurasi, dengan syarat izin penggunaan;
- tidak mengirim heartbeat atau installation ID ke server aplikasi asal;
- tidak mengimpor license key/DRM atau stream pihak ketiga dari asset APK.

## Batas verifikasi

Endpoint katalog tidak dapat dibuka melalui pemeriksaan eksternal saat audit. Karena itu, struktur JSON aktual belum terkonfirmasi. `CatalogRepository.kt` memakai parser fleksibel untuk beberapa nama properti umum. Jika API mengembalikan struktur lain, diperlukan contoh respons JSON resmi agar adapter dapat disesuaikan.

## Pemeriksaan lanjutan

Referensi string pada metode `PlaylistCatalog.parse` di `classes8.dex` memuat `success`, `data`, `is_active`, `name`, `server_slot`, `server_number`, `id`, `source_url`, dan `epg_url`. Ini bukan bukti struktur JSON lengkap. Percobaan HTTP dari lingkungan audit gagal pada resolusi DNS, bukan bukti layanan sedang mati. Pemilik proyek menyatakan memiliki izin untuk menggunakan API katalog.
