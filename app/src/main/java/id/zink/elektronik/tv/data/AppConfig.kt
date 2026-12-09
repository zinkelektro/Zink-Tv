package id.zink.elektronik.tv.data

/**
 * URL katalog yang ditemukan pada APK referensi.
 *
 * Gunakan hanya jika Anda memiliki izin dari pemilik layanan untuk memakai endpoint ini.
 * Endpoint ini hanya dipakai untuk membaca katalog playlist; heartbeat, installation ID,
 * dan endpoint update dari aplikasi asal tidak disalin.
 */
object AppConfig {
    const val DEFAULT_CATALOG_URL =
        "https://artv.mannafstore.com/api/v1/android/playlists"

    val REMOTE_CONFIG_URL = id.zink.elektronik.tv.BuildConfig.REMOTE_CONFIG_URL

    const val APP_USER_AGENT = "ZinkElektronik/1.0.2"
}
