package id.zink.elektronik.tv.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogRepositoryTest {
    @Test fun acceptsActiveArtvSources() {
        val body = """{"success":true,"data":{"online_playlists":[
          {"id":"a","name":"Utama","source_url":"https://example.org/a.m3u","is_active":1},
          {"id":"b","name":"Nonaktif","source_url":"https://example.org/b.m3u","is_active":false},
          {"id":"c","server_number":3,"source_url":"https://example.org/c.m3u","is_active":true},
          {"id":"d","source_url":"https://user:secret@example.org/d.m3u"}
        ]}}"""
        val sources = CatalogRepository.parseCatalog(body)
        assertEquals(listOf("Utama", "Server 3"), sources.map { it.name })
        assertEquals(listOf("catalog:a", "catalog:c"), sources.map { it.id })
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsUnsuccessfulCatalog() {
        CatalogRepository.parseCatalog("""{"success":false,"data":[]}""")
    }

    @Test fun acceptsPlainArray() {
        val sources = CatalogRepository.parseCatalog("""[{"name":"Test","url":"https://example.org/test.m3u"}]""")
        assertEquals(1, sources.size)
    }
}
