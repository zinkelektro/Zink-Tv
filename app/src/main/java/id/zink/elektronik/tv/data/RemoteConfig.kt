package id.zink.elektronik.tv.data

import org.json.JSONObject
import java.net.URI

data class ServerDefinition(
    val id: String, val name: String, val type: String, val url: String,
    val enabled: Boolean, val priority: Int
)

data class RemoteConfig(val servers: List<ServerDefinition>) {
    val activeServers: List<ServerDefinition>
        get() = servers.filter { it.enabled }.sortedBy { it.priority }

    companion object {
        fun parse(raw: String): RemoteConfig {
            val root = JSONObject(raw)
            require(root.getInt("version") == 1) { "Versi konfigurasi tidak didukung." }
            val array = root.getJSONArray("servers")
            require(array.length() <= 20) { "Maksimal 20 endpoint terpusat." }
            val servers = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val id = item.getString("id").trim()
                val name = item.getString("name").trim()
                val type = item.getString("type").trim().lowercase()
                val url = item.getString("url").trim()
                val enabled = item.get("enabled")
                val priority = item.getInt("priority")
                require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")) && name.isNotBlank())
                require(type in setOf("api", "m3u") && isHttpsUrl(url))
                require(enabled is Boolean && priority in 1..10000)
                ServerDefinition(id, name, type, url, enabled, priority)
            }
            require(servers.map { it.id }.distinct().size == servers.size) { "ID server duplikat." }
            return RemoteConfig(servers)
        }

        fun isHttpsUrl(url: String): Boolean = runCatching {
            val uri = URI(url)
            uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null
        }.getOrDefault(false)
    }
}

/** An intentionally empty/disabled configuration is valid and must not restore defaults. */
data class ConfigResult(val config: RemoteConfig, val origin: String)

object ConfigResolver {
    fun resolve(fetch: () -> String, readCache: () -> String?, saveCache: (String) -> Unit,
                defaults: RemoteConfig): ConfigResult {
        val fresh = runCatching {
            val raw = fetch()
            raw to RemoteConfig.parse(raw)
        }.getOrNull()
        if (fresh != null) {
            runCatching { saveCache(fresh.first) }
            return ConfigResult(fresh.second, "GitHub")
        }
        val cached = runCatching { readCache()?.let(RemoteConfig::parse) }.getOrNull()
        return if (cached != null) ConfigResult(cached, "cache lokal")
        else ConfigResult(defaults, "bawaan APK")
    }
}
