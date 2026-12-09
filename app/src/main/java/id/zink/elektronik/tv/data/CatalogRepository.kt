package id.zink.elektronik.tv.data

import id.zink.elektronik.tv.model.PlaylistSource
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.TimeUnit

object CatalogRepository {
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun fetchCatalog(url: String): List<PlaylistSource> {
        require(RemoteConfig.isHttpsUrl(url)) { "URL katalog harus menggunakan HTTPS." }

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, application/x-mpegURL, */*")
            .header("User-Agent", AppConfig.APP_USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Server katalog membalas HTTP ${response.code}.")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) throw IllegalStateException("Respons katalog kosong.")

            if (body.trimStart('\uFEFF', ' ', '\n', '\r', '\t').startsWith("#EXTM3U")) {
                return listOf(
                    PlaylistSource(
                        id = "legacy-direct",
                        name = "Katalog utama",
                        url = url,
                        origin = "catalog"
                    )
                )
            }

            return parseCatalog(body)
        }
    }

    internal fun parseCatalog(body: String): List<PlaylistSource> {
        val root = JSONTokener(body).nextValue()
        if (root is JSONObject && root.has("success") && !root.optBoolean("success", false)) {
            throw IllegalStateException("Katalog ditolak oleh API ARTv.")
        }
        val items = when (root) {
            is JSONArray -> root
            is JSONObject -> findArray(root)
                ?: throw IllegalStateException("Format respons katalog belum dikenali.")
            else -> throw IllegalStateException("Respons katalog bukan JSON yang didukung.")
        }

        val sources = mutableListOf<PlaylistSource>()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.has("is_active") && !item.isEnabled()) continue
            val name = item.firstNonBlank(
                "name", "title", "label", "playlist_name", "server_name", "dashboard_name"
            ) ?: "Server ${item.optInt("server_number", index + 1)}"
            val url = item.firstNonBlank(
                "url", "source_url", "playlist_url", "m3u_url", "m3u", "endpoint"
            ) ?: continue
            val uri = runCatching { java.net.URI(url) }.getOrNull() ?: continue
            if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null || uri.userInfo != null) continue

            val id = item.firstNonBlank("id", "playlist_id", "server_slot")
                ?: "catalog-$index"
            sources += PlaylistSource(
                id = "catalog:$id",
                name = name,
                url = url,
                origin = "catalog"
            )
        }
        return sources.distinctBy { it.id }.distinctBy { it.url }
    }

    private fun findArray(root: JSONObject): JSONArray? {
        val keys = listOf("online_playlists", "playlists", "sources", "items", "data")
        keys.forEach { key ->
            root.optJSONArray(key)?.let { return it }
            val nested = root.optJSONObject(key)
            if (nested != null) {
                keys.forEach { nestedKey ->
                    nested.optJSONArray(nestedKey)?.let { return it }
                }
            }
        }
        return null
    }

    private fun JSONObject.isEnabled(): Boolean = when (val value = opt("is_active")) {
        is Boolean -> value
        is Number -> value.toInt() == 1
        is String -> value.trim().lowercase() in setOf("1", "true")
        else -> false
    }

    private fun JSONObject.firstNonBlank(vararg keys: String): String? {
        keys.forEach { key ->
            val value = optString(key, "").trim()
            if (value.isNotBlank() && value != "null") return value
        }
        return null
    }
}
