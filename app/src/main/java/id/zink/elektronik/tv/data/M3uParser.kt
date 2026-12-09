package id.zink.elektronik.tv.data

import id.zink.elektronik.tv.model.Channel
import org.json.JSONObject
import java.net.URI

object M3uParser {
    private val attributePattern = Regex("""([A-Za-z0-9_-]+)\s*=\s*"([^"]*)"""")

    fun parse(content: String, playlistUrl: String): List<Channel> {
        val result = mutableListOf<Channel>()
        var title: String? = null
        var tvgId = ""
        var logo: String? = null
        var group = "Lainnya"
        var headers = linkedMapOf<String, String>()
        var skipProtectedEntry = false

        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    title = line.substringAfterLast(',').trim().ifBlank { "Channel" }
                    val metadata = line.substringBeforeLast(',', line)
                    val attributes = attributePattern.findAll(metadata)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }

                    tvgId = attributes["tvg-id"].orEmpty()
                    logo = attributes["tvg-logo"]?.takeIf { it.isNotBlank() }
                    group = attributes["group-title"]?.takeIf { it.isNotBlank() } ?: "Lainnya"
                    if (title == "Channel") {
                        title = attributes["tvg-name"]?.takeIf { it.isNotBlank() } ?: title
                    }
                    headers = linkedMapOf()
                    skipProtectedEntry = false
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val option = line.substringAfter(':')
                    val key = option.substringBefore('=').trim().lowercase()
                    val value = option.substringAfter('=', "").trim()
                    val headerName = when (key) {
                        "http-user-agent", "user-agent" -> "User-Agent"
                        "http-referrer", "http-referer", "referer", "referrer" -> "Referer"
                        "http-origin", "origin" -> "Origin"
                        else -> null
                    }
                    if (headerName != null && value.isNotBlank()) headers[headerName] = value
                }

                line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                    val json = line.substringAfter(':').trim()
                    runCatching {
                        val obj = JSONObject(json)
                        listOf(
                            "user-agent" to "User-Agent",
                            "referer" to "Referer",
                            "referrer" to "Referer",
                            "origin" to "Origin"
                        ).forEach { (key, header) ->
                            obj.optString(key).takeIf { it.isNotBlank() }?.let {
                                headers[header] = it
                            }
                        }
                    }
                }

                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val lower = line.lowercase()
                    // Jangan menyalin atau menjalankan konfigurasi license/DRM dari playlist.
                    if (
                        lower.contains("license_key") ||
                        lower.contains("license_type") ||
                        lower.contains("widevine") ||
                        lower.contains("drm")
                    ) {
                        skipProtectedEntry = true
                    }
                }

                line.isBlank() || line.startsWith("#") -> Unit

                else -> {
                    val channelName = title
                    if (channelName != null && !skipProtectedEntry) {
                        val resolvedUrl = resolveUrl(playlistUrl, line)
                        if (resolvedUrl.startsWith("https://")) {
                            val stableId = tvgId.ifBlank { channelName.lowercase() }
                            result += Channel(
                                id = "$stableId|$resolvedUrl",
                                name = channelName,
                                url = resolvedUrl,
                                logoUrl = logo,
                                group = group,
                                tvgId = tvgId,
                                headers = headers.toMap()
                            )
                        }
                    }
                    title = null
                    tvgId = ""
                    logo = null
                    group = "Lainnya"
                    headers = linkedMapOf()
                    skipProtectedEntry = false
                }
            }
        }
        return result
    }

    private fun resolveUrl(base: String, candidate: String): String {
        return runCatching { URI(base).resolve(candidate).toString() }.getOrDefault(candidate)
    }
}
