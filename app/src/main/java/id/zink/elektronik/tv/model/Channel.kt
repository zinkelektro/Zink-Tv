package id.zink.elektronik.tv.model

data class Channel(
    val id: String,
    val name: String,
    val url: String,
    val logoUrl: String? = null,
    val group: String = "Lainnya",
    val tvgId: String = "",
    val headers: Map<String, String> = emptyMap()
)

data class PlaylistSource(
    val id: String,
    val name: String,
    val url: String,
    val origin: String = "manual"
)
