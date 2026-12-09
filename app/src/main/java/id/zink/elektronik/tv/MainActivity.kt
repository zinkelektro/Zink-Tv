package id.zink.elektronik.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import id.zink.elektronik.tv.data.AppConfig
import id.zink.elektronik.tv.data.RemoteConfig
import id.zink.elektronik.tv.data.RemoteConfigRepository
import id.zink.elektronik.tv.data.ServerResolver
import id.zink.elektronik.tv.data.PlaylistSelection
import id.zink.elektronik.tv.data.SourceStore
import id.zink.elektronik.tv.model.Channel
import id.zink.elektronik.tv.model.PlaylistSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val ZinkNavy = Color(0xFF071426)
private val ZinkPanel = Color(0xFF10243B)
private val ZinkCyan = Color(0xFF00D7F5)
private val ZinkText = Color(0xFFF5FAFF)
private val ZinkMuted = Color(0xFF9EB4C8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ZinkCyan,
                    secondary = Color(0xFF7CEBFF),
                    background = ZinkNavy,
                    surface = ZinkPanel,
                    onPrimary = ZinkNavy,
                    onBackground = ZinkText,
                    onSurface = ZinkText
                )
            ) {
                ZinkApp()
            }
        }
    }
}

private enum class AppTab { LIVE, SERVERS, FAVORITES }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZinkApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { SourceStore(context) }
    val remoteRepository = remember { RemoteConfigRepository(context) }
    var loadJob by remember { mutableStateOf<Job?>(null) }
    var configStatus by remember { mutableStateOf("Konfigurasi belum dimuat") }

    var manualSources by remember { mutableStateOf(store.loadManualSources()) }
    var catalogSources by remember { mutableStateOf(emptyList<PlaylistSource>()) }
    var selectedSource by remember { mutableStateOf<PlaylistSource?>(null) }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var favorites by remember { mutableStateOf(store.loadFavorites()) }
    var activeTab by remember { mutableStateOf(AppTab.LIVE) }
    var search by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("Semua") }
    var status by remember { mutableStateOf("Menghubungkan katalog server…") }
    var isLoading by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var playerChannel by remember { mutableStateOf<Channel?>(null) }

    val allSources = remember(catalogSources, manualSources) {
        (catalogSources + manualSources).distinctBy { it.url }
    }

    fun showSelection(result: PlaylistSelection?) {
        selectedSource = result?.source
        channels = result?.channels.orEmpty()
        selectedGroup = "Semua"
        status = if (result == null) "Tidak ada playlist aktif yang dapat dimuat."
            else if (result.failedCount > 0) "Beralih ke ${result.source.name} • ${channels.size} channel"
            else "${channels.size} channel dari ${result.source.name}"
    }

    fun loadSource(preferredId: String?) {
        loadJob?.cancel()
        val candidates = (catalogSources + manualSources).distinctBy { it.url }
        loadJob = scope.launch {
            isLoading = true
            channels = emptyList()
            selectedSource = candidates.firstOrNull { it.id == preferredId }
            status = "Memuat playlist…"
            val result = withContext(Dispatchers.IO) {
                val ctx = coroutineContext
                ServerResolver.loadFirst(candidates, preferredId, checkActive = { ctx.ensureActive() })
            }
            showSelection(result)
            isLoading = false
        }
    }

    fun refreshCatalog() {
        loadJob?.cancel()
        loadJob = scope.launch {
            isLoading = true
            status = "Memuat konfigurasi dan katalog server…"
            channels = emptyList()
            selectedSource = null
            catalogSources = emptyList()
            val (config, discovered) = withContext(Dispatchers.IO) {
                val ctx = coroutineContext
                val config = remoteRepository.load()
                ctx.ensureActive()
                config to ServerResolver.discover(config.config, checkActive = { ctx.ensureActive() })
            }
            configStatus = "Konfigurasi: ${config.origin} • ${config.config.activeServers.size} endpoint aktif" +
                if (discovered.failedCount > 0) " • ${discovered.failedCount} katalog gagal" else ""
            catalogSources = discovered.sources
            status = "Mencoba playlist berdasarkan prioritas…"
            val candidates = (catalogSources + manualSources).distinctBy { it.url }
            val result = withContext(Dispatchers.IO) {
                val ctx = coroutineContext
                ServerResolver.loadFirst(candidates, null, checkActive = { ctx.ensureActive() })
            }
            showSelection(result)
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { refreshCatalog() }

    val groups = remember(channels) {
        listOf("Semua") + channels.map { it.group }.distinct().sorted()
    }
    val visibleChannels = remember(channels, search, selectedGroup, activeTab, favorites) {
        channels.filter { channel ->
            val matchesSearch = channel.name.contains(search, ignoreCase = true) ||
                channel.group.contains(search, ignoreCase = true)
            val matchesGroup = selectedGroup == "Semua" || channel.group == selectedGroup
            val matchesTab = activeTab != AppTab.FAVORITES || favorites.contains(channel.id)
            matchesSearch && matchesGroup && matchesTab
        }
    }

    Scaffold(
        containerColor = ZinkNavy,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.zink_logo),
                            contentDescription = "Logo Zink Elektronik",
                            modifier = Modifier.size(42.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "ZINK ELEKTRONIK",
                                color = ZinkText,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                "LIVE TV • MULTI SERVER",
                                color = ZinkCyan,
                                fontSize = 10.sp,
                                letterSpacing = 1.8.sp
                            )
                        }
                    }
                },
                actions = {
                    TextButton(onClick = { refreshCatalog() }) {
                        Text("REFRESH", color = ZinkCyan)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(ZinkNavy)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TabButton("LIVE TV", activeTab == AppTab.LIVE) { activeTab = AppTab.LIVE }
                TabButton("SERVER", activeTab == AppTab.SERVERS) { activeTab = AppTab.SERVERS }
                TabButton("FAVORIT", activeTab == AppTab.FAVORITES) { activeTab = AppTab.FAVORITES }
            }
            Spacer(Modifier.height(12.dp))

            when (activeTab) {
                AppTab.SERVERS -> ServerScreen(
                    sources = allSources,
                    selectedSource = selectedSource,
                    isLoading = isLoading,
                    status = "$configStatus\n$status",
                    onSelect = {
                        loadSource(it.id)
                        activeTab = AppTab.LIVE
                    },
                    onAdd = { showAddDialog = true },
                    onRemove = { source ->
                        if (source.origin == "manual") {
                            manualSources = manualSources.filterNot { it.id == source.id }
                            store.saveManualSources(manualSources)
                            if (selectedSource?.id == source.id) {
                                loadSource(null)
                            }
                        }
                    }
                )

                AppTab.LIVE, AppTab.FAVORITES -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                selectedSource?.name ?: "Belum ada server aktif",
                                color = ZinkText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(status, color = ZinkMuted, fontSize = 12.sp)
                            Text(configStatus, color = ZinkMuted, fontSize = 11.sp)
                        }
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ZinkCyan,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Cari channel") }
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(groups) { group ->
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = { selectedGroup = group },
                                label = { Text(group) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (visibleChannels.isEmpty()) {
                        EmptyState(
                            message = if (isLoading) "Sedang memuat channel…" else
                                "Belum ada channel. Periksa server atau tambahkan playlist M3U/M3U8.",
                            onAddServer = { activeTab = AppTab.SERVERS; if (!isLoading) showAddDialog = true }
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 150.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(visibleChannels, key = { it.id }) { channel ->
                                ChannelCard(
                                    channel = channel,
                                    isFavorite = favorites.contains(channel.id),
                                    onClick = { playerChannel = channel },
                                    onFavorite = {
                                        favorites = if (favorites.contains(channel.id)) {
                                            favorites - channel.id
                                        } else {
                                            favorites + channel.id
                                        }
                                        store.saveFavorites(favorites)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddSourceDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, url ->
                val source = PlaylistSource(
                    id = "manual:${UUID.randomUUID()}",
                    name = name,
                    url = url,
                    origin = "manual"
                )
                manualSources = manualSources + source
                store.saveManualSources(manualSources)
                loadSource(source.id)
                showAddDialog = false
                activeTab = AppTab.LIVE
            }
        )
    }

    playerChannel?.let { channel ->
        PlayerDialog(channel = channel, onDismiss = { playerChannel = null })
    }
}

@Composable
private fun TabButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) ZinkCyan else ZinkPanel
    val foreground = if (selected) ZinkNavy else ZinkText
    Surface(
        color = background,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            color = foreground,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun ServerScreen(
    sources: List<PlaylistSource>,
    selectedSource: PlaylistSource?,
    isLoading: Boolean,
    status: String,
    onSelect: (PlaylistSource) -> Unit,
    onAdd: () -> Unit,
    onRemove: (PlaylistSource) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Daftar server", color = ZinkText, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(status, color = ZinkMuted, fontSize = 12.sp)
        }
        Button(onClick = onAdd, enabled = !isLoading) { Text("Tambah server") }
    }
    Spacer(Modifier.height(12.dp))
    if (sources.isEmpty()) {
        EmptyState("Belum ada server tambahan.", onAdd)
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(sources, key = { it.id }) { source ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ZinkPanel),
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !isLoading) { onSelect(source) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, color = ZinkText, fontWeight = FontWeight.Bold)
                            Text(
                                source.url,
                                color = ZinkMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (source.origin == "manual") "SERVER LOKAL" else "SERVER TERPUSAT",
                                color = ZinkCyan,
                                fontSize = 10.sp
                            )
                        }
                        if (selectedSource?.id == source.id) {
                            Text("AKTIF", color = ZinkCyan, fontWeight = FontWeight.Bold)
                        }
                        if (source.origin == "manual") {
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { onRemove(source) }, enabled = !isLoading) {
                                Text("HAPUS", color = Color(0xFFFF8A80))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelCard(
    channel: Channel,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ZinkPanel),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF172F49)),
                contentAlignment = Alignment.Center
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        channel.name.take(2).uppercase(),
                        color = ZinkCyan,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        channel.name,
                        color = ZinkText,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        channel.group,
                        color = ZinkMuted,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                TextButton(onClick = onFavorite) {
                    Text(if (isFavorite) "★" else "☆", color = ZinkCyan, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun EmptyState(message: String, onAddServer: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, color = ZinkMuted)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onAddServer) {
                Text("Kelola server", color = ZinkCyan)
            }
        }
    }
}

@Composable
private fun AddSourceDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah server siaran") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Nama server") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.trim(); error = null },
                    label = { Text("URL playlist M3U/M3U8") },
                    singleLine = true
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = Color(0xFFFF8A80), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) error = "Nama server wajib diisi."
                    else if (!RemoteConfig.isHttpsUrl(url)) error = "Gunakan URL HTTPS untuk playlist."
                    else onSave(name.trim(), url.trim())
                }
            ) { Text("SIMPAN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("BATAL") }
        }
    )
}

@Composable
private fun PlayerDialog(channel: Channel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val exoPlayer = remember(channel.url) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(false)
            .setUserAgent(channel.headers["User-Agent"] ?: AppConfig.APP_USER_AGENT)
            .setDefaultRequestProperties(channel.headers)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(channel.url) {
        exoPlayer.setMediaItem(MediaItem.fromUri(channel.url))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = exoPlayer
                        useController = true
                    }
                },
                update = { it.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            ) {
                Text("TUTUP", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(
                channel.name,
                color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(18.dp),
                fontWeight = FontWeight.Bold
            )
        }
    }
}
