package id.zink.elektronik.tv.data

import id.zink.elektronik.tv.model.Channel
import id.zink.elektronik.tv.model.PlaylistSource

data class ResolvedServers(val sources: List<PlaylistSource>, val failedCount: Int)
data class PlaylistSelection(val source: PlaylistSource, val channels: List<Channel>, val failedCount: Int)

object ServerResolver {
    /** Each configured API is an adapter to a list of M3U sources. IDs are namespaced. */
    fun discover(config: RemoteConfig, catalog: (String) -> List<PlaylistSource> = CatalogRepository::fetchCatalog,
                 checkActive: () -> Unit = {}): ResolvedServers {
        val sources = mutableListOf<PlaylistSource>()
        var failures = 0
        for (server in config.activeServers) {
            checkActive()
            val result = runCatching {
                if (server.type == "m3u") {
                    listOf(PlaylistSource("remote:${server.id}", server.name, server.url, "remote"))
                } else {
                    catalog(server.url).map {
                        it.copy(id = "remote:${server.id}:${it.id}", name = "${server.name} / ${it.name}", origin = "catalog")
                    }.also { check(it.isNotEmpty()) }
                }
            }
            checkActive()
            result.onSuccess { sources.addAll(it) }.onFailure { failures++ }
        }
        return ResolvedServers(sources.distinctBy { it.id }.distinctBy { it.url }, failures)
    }

    /** Try preferred source first, then remaining sources in priority order. */
    fun loadFirst(sources: List<PlaylistSource>, preferredId: String?,
                  fetch: (String) -> List<Channel> = PlaylistRepository::fetch,
                  checkActive: () -> Unit = {}): PlaylistSelection? {
        val preferred = sources.firstOrNull { it.id == preferredId }
        val ordered = (listOfNotNull(preferred) + sources).distinctBy { it.url }
        var failures = 0
        for (source in ordered) {
            checkActive()
            val result = runCatching { fetch(source.url) }
            checkActive()
            val channels = result.getOrNull().orEmpty()
            if (channels.isNotEmpty()) return PlaylistSelection(source, channels.distinctBy { it.id }, failures)
            failures++
        }
        return null
    }
}
