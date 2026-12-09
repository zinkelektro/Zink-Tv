package id.zink.elektronik.tv.data

import android.content.Context
import id.zink.elektronik.tv.model.PlaylistSource
import org.json.JSONArray
import org.json.JSONObject

class SourceStore(context: Context) {
    private val preferences = context.getSharedPreferences("zink_electronic_prefs", Context.MODE_PRIVATE)

    fun loadManualSources(): List<PlaylistSource> {
        val raw = preferences.getString("manual_sources", "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    val url = item.optString("url").trim()
                    val id = item.optString("id").ifBlank { "manual-$i" }
                    if (name.isNotBlank() && RemoteConfig.isHttpsUrl(url)) {
                        add(PlaylistSource(id, name, url, "manual"))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveManualSources(sources: List<PlaylistSource>) {
        val array = JSONArray()
        sources.filter { it.origin == "manual" }.forEach { source ->
            array.put(
                JSONObject()
                    .put("id", source.id)
                    .put("name", source.name)
                    .put("url", source.url)
            )
        }
        preferences.edit().putString("manual_sources", array.toString()).apply()
    }

    fun loadFavorites(): Set<String> {
        return preferences.getStringSet("favorite_channels", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFavorites(favorites: Set<String>) {
        preferences.edit().putStringSet("favorite_channels", favorites.toSet()).apply()
    }
}
