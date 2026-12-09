package id.zink.elektronik.tv.data

import id.zink.elektronik.tv.model.Channel
import id.zink.elektronik.tv.model.PlaylistSource
import org.junit.Assert.*
import org.junit.Test

class RemoteConfigTest {
    private val raw = """{"version":1,"servers":[
        {"id":"backup","name":"Backup","type":"m3u","url":"https://example.org/b.m3u","enabled":true,"priority":2},
        {"id":"main","name":"Main","type":"api","url":"https://example.org/api","enabled":true,"priority":1},
        {"id":"off","name":"Off","type":"m3u","url":"https://example.org/off.m3u","enabled":false,"priority":3}
    ]}"""
    private val defaults = RemoteConfig.parse(raw)
    @Test fun priorityAndDisabled() {
        assertEquals(listOf("main", "backup"), defaults.activeServers.map { it.id })
    }
    @Test fun rejectsInsecureUrl() {
        assertTrue(runCatching { RemoteConfig.parse(raw.replace("https://", "http://")) }.isFailure)
    }
    @Test fun rejectsDuplicateIds() {
        assertTrue(runCatching { RemoteConfig.parse(raw.replace("\"off\"", "\"main\"")) }.isFailure)
    }
    @Test fun freshThenCacheThenDefault() {
        var cache: String? = null
        fun resolve(fetch: () -> String) = ConfigResolver.resolve(fetch, { cache }, { cache = it }, defaults)
        assertEquals("GitHub", resolve { raw }.origin)
        assertEquals(raw, cache)
        assertEquals("cache lokal", resolve { "invalid" }.origin)
        assertEquals(raw, cache)
        cache = null
        assertEquals("bawaan APK", resolve { error("offline") }.origin)
    }
    @Test fun emptyConfigIsNotReplacedByDefault() {
        val empty = """{"version":1,"servers":[]}"""
        val result = ConfigResolver.resolve({ error("offline") }, { empty }, {}, defaults)
        assertTrue(result.config.activeServers.isEmpty())
    }
    @Test fun catalogFailureKeepsBackup() {
        val result = ServerResolver.discover(defaults, catalog = { error("offline") })
        assertEquals(1, result.failedCount)
        assertEquals(listOf("remote:backup"), result.sources.map { it.id })
    }
    @Test fun playlistFailureUsesBackup() {
        val result = ServerResolver.discover(defaults, catalog = {
            listOf(PlaylistSource("catalog:a", "A", "https://example.org/a.m3u", "catalog"))
        })
        val calls = mutableListOf<String>()
        val selection = ServerResolver.loadFirst(result.sources, null, fetch = { url ->
            calls.add(url)
            if (url.endsWith("a.m3u")) error("offline")
            listOf(Channel("1", "Test", "https://example.org/test.m3u8"))
        })
        assertEquals(listOf("https://example.org/a.m3u", "https://example.org/b.m3u"), calls)
        assertEquals("remote:backup", selection?.source?.id)
        assertEquals(1, selection?.failedCount)
    }
}
