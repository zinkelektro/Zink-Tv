# Panduan pengelola server ZINK ELEKTRONIK 1.0.2

## Aktivasi sekali saja

1. Buat repository GitHub bernama `zink-elektronik` (nama lain juga boleh), dengan branch `main`.
2. Ekstrak ZIP dan unggah **isi folder** proyek ke root repository, termasuk folder tersembunyi `.github`.
3. Untuk cara paling mudah, repository harus public agar Android dapat membaca konfigurasi tanpa token. Jika kode perlu private, gunakan repo konfigurasi public terpisah atau hosting HTTPS yang dapat diakses tanpa login.
4. Workflow `Android build` otomatis menentukan URL konfigurasi sebagai `https://raw.githubusercontent.com/OWNER/REPO/main/config/servers.json` saat build. Jika memakai repo/hosting terpisah, isi repository variable `ZINK_REMOTE_CONFIG_URL` di Settings > Secrets and variables > Actions > Variables (bukan Secrets), dengan URL HTTPS file JSON public. Jalankan workflow lagi.
5. Ambil artifact `zink-elektronik-debug-apk` jika build dan unit test berhasil. Pasang APK debug untuk uji coba. Distribusi produksi membutuhkan APK release yang ditandatangani dengan kunci milik Anda. APK debug dari mesin CI berbeda dapat memakai kunci berbeda; upgrade mungkin memerlukan uninstall yang menghapus pengaturan lokal.
6. Buka aplikasi, tekan **REFRESH**, pastikan status menunjukkan `Konfigurasi: GitHub` (nama ini juga dipakai jika memakai hosting HTTPS terpisah). Jika muncul `cache lokal` atau `bawaan APK`, periksa akses URL dan validitas JSON.

Build lokal: `gradle -PremoteConfigUrl=https://raw.githubusercontent.com/OWNER/REPO/main/config/servers.json testDebugUnitTest assembleDebug`. Tanpa URL saat build lokal, aplikasi memakai konfigurasi ARTv bawaan.

## Mengganti API tanpa rebuild

Buka `config/servers.json` di GitHub, klik Edit, ubah `url` pada entri `artv` atau tambahkan entri API baru. Commit ke branch main. Aplikasi mengambil konfigurasi saat dibuka pertama kali (aktivitas dibuat) atau tombol REFRESH ditekan. Raw GitHub/CDN dapat menunda propagasi beberapa saat; bukan push notification realtime. Perubahan yang hanya menyentuh `config/servers.json` tidak memicu workflow build APK, tetapi memicu validasi JSON.

Contoh server baru (alamat contoh, ganti dengan endpoint sah):

```json
{
  "id": "zink",
  "name": "ZINK Server",
  "type": "api",
  "url": "https://example.org/api/playlists",
  "enabled": true,
  "priority": 1
}
```

Ubah prioritas ARTv menjadi 2 agar ZINK didahulukan. Untuk menghentikan ARTv, ubah `enabled` menjadi `false`. Nilai `priority` kecil dicoba dahulu, urutan file menjadi pemecah seri. Pertahankan `id` unik dan stabil. `type` dapat berupa `api` atau `m3u`. Untuk menghapus server terpusat, hapus entri atau set `enabled: false`. Untuk menghapus semua server terpusat, gunakan `"servers": []`; server manual lokal tetap ada.

## Menambah playlist

Isi `type: "m3u"` dan URL HTTPS yang mengembalikan playlist M3U/M3U8. Contoh `https://example.org/playlist.m3u` hanya placeholder. Aktifkan setelah mengganti dengan URL yang Anda berhak pakai. Playlist manual juga bisa ditambahkan melalui tab SERVER pada masing-masing perangkat.

## Format API ZINK yang kompatibel

API harus mengembalikan daftar URL playlist, bukan daftar channel per video. Contoh:

```json
{
  "success": true,
  "data": [
    {"id":"local","name":"TV Lokal","source_url":"https://example.org/local.m3u","is_active":true},
    {"id":"news","name":"Berita","source_url":"https://example.org/news.m3u","is_active":true}
  ]
}
```

Adapter lama menerima `data`, `playlists`, `online_playlists`, `sources`, `items` atau array langsung. Jika API baru memakai format lain, buat adapter di `CatalogRepository.kt`; perpindahan URL saja tidak menjamin kompatibilitas.

## Cara kerja fallback

- Remote Config valid → simpan ke SharedPreferences pada perangkat.
- Gagal unduh/JSON salah → gunakan konfigurasi valid terakhir untuk URL yang sama; jika belum ada, ARTv bawaan.
- API katalog gagal/kosong → lanjut ke endpoint lain yang aktif.
- Playlist gagal/kosong → coba playlist berikutnya menurut prioritas; server manual berada setelah server terpusat. Pilihan manual oleh pengguna dicoba pertama saat memilih server.
- REFRESH mengulang dari server prioritas tertinggi.
- Cache hanya menyimpan konfigurasi daftar server, bukan channel atau video. Saat offline, perubahan penonaktifan baru belum dapat diterima. Failover tidak otomatis mengganti channel saat video sedang diputar; pengguna dapat menutup pemutar dan menekan REFRESH/pilih server.
- Server diakses berurutan, jadi banyak endpoint bermasalah dapat memperlambat pemuatan. Batas per request katalog/playlist 25 detik, config 12 detik. Maksimal 20 endpoint dalam JSON.

## Keamanan dan pengujian

Gunakan HTTPS, jangan simpan password/API key/token/URL bertanda tangan rahasia dalam repo public. Hanya gunakan katalog dan siaran yang berizin. GitHub di sini hanya menyimpan konfigurasi, bukan menjadi server streaming atau proxy. Admin adalah pemilik/kolaborator repository, bukan menu admin di APK.

Validasi lokal: `python3 scripts/validate_servers.py`. Unit test Kotlin: `gradle testDebugUnitTest`. Uji perangkat: muat ARTv, aktifkan server M3U sah kedua, set API utama ke endpoint yang tidak tersedia, REFRESH dan pastikan server alternatif terpilih; kemudian nonaktifkan server melalui JSON dan pastikan perubahan muncul; uji cache dengan memblokir akses config pada jaringan uji (bukan mematikan semua koneksi). Tes juga remote D-pad, Android 6 dan versi Android TV yang lebih baru.

Status penyerahan: source dan workflow tersedia. JSON dan skrip validasi telah diuji lokal. Build Android, unit test Kotlin, instalasi, akses API ARTv, playback, dan navigasi remote belum diuji karena SDK/Gradle/dependensi dan DNS tidak tersedia di lingkungan pengembangan ini. Jangan anggap APK sudah lulus pengujian sebelum Actions dan perangkat berhasil.
