package id.zink.elektronik.tv.data

import id.zink.elektronik.tv.model.Channel
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object PlaylistRepository {
    private val client = OkHttpClient.Builder()
        .callTimeout(25, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun fetch(url: String): List<Channel> {
        require(RemoteConfig.isHttpsUrl(url)) {
            "URL playlist tidak valid."
        }

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/x-mpegURL, audio/x-mpegurl, text/plain, */*")
            .header("User-Agent", AppConfig.APP_USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Playlist gagal dimuat (HTTP ${response.code}).")
            }
            val content = response.body?.string().orEmpty()
            if (!content.trimStart('\uFEFF', ' ', '\n', '\r', '\t').startsWith("#EXTM3U")) {
                throw IllegalStateException("Sumber tidak mengembalikan playlist M3U.")
            }
            // A standalone HLS manifest is one stream, not a list of TV channels.
            if (content.lineSequence().any { it.trimStart().startsWith("#EXT-X-") }) {
                return listOf(Channel(id = url, name = "Live TV", url = url))
            }
            val channels = M3uParser.parse(content, response.request.url.toString())
            if (channels.isEmpty()) {
                throw IllegalStateException("Tidak ada channel yang dapat diputar dari playlist ini.")
            }
            return channels
        }
    }
}
