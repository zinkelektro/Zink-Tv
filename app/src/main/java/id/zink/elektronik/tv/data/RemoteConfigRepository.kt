package id.zink.elektronik.tv.data

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class RemoteConfigRepository(context: Context) {
    private val preferences = context.getSharedPreferences("zink_remote_config", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .callTimeout(12, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    fun load(): ConfigResult {
        val url = AppConfig.REMOTE_CONFIG_URL
        val cacheKey = "config:$url"
        val defaults = RemoteConfig(listOf(ServerDefinition(
            "artv", "ARTv", "api", AppConfig.DEFAULT_CATALOG_URL, true, 1
        )))
        return ConfigResolver.resolve(
            fetch = { fetch(url) },
            readCache = { preferences.getString(cacheKey, null) },
            saveCache = { preferences.edit().putString(cacheKey, it).commit(); Unit },
            defaults = defaults
        )
    }

    private fun fetch(url: String): String {
        require(RemoteConfig.isHttpsUrl(url)) { "Remote Config belum dikonfigurasi." }
        val request = Request.Builder().url(url)
            .header("Accept", "application/json, text/plain")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", AppConfig.APP_USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP ${response.code}" }
            val source = response.body?.source() ?: error("Konfigurasi kosong.")
            check(!source.request(262145L)) { "Konfigurasi melebihi 256 KiB." }
            return source.readUtf8()
        }
    }
}
