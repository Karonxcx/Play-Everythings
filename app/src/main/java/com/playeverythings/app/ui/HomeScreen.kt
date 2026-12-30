package com.playeverythings.app.ui

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.playeverythings.app.LibraryAccess
import com.playeverythings.app.data.AppSettings
import com.playeverythings.app.data.MediaFolder
import com.playeverythings.app.data.MediaItem
import com.playeverythings.app.data.MediaRepository
import com.playeverythings.app.data.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class SortOrder(val label: String) {
    RECENT("Ajout récent"),
    NAME("Nom"),
    DURATION("Durée"),
    SIZE("Taille")
}

private object ThumbnailCache : LruCache<String, Bitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    videos: List<MediaItem>,
    settings: AppSettings,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearResumeHistory: () -> Unit,
    onRefresh: () -> Unit,
    onPlayMedia: (List<MediaItem>, Int) -> Unit,
    libraryAccess: LibraryAccess,
    onRequestAccess: () -> Unit
) {
    val context = LocalContext.current

    var isNetworkTab by rememberSaveable { mutableStateOf(false) }
    var selectedFolderKey by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFolders by rememberSaveable(settings.showFoldersFirst) {
        mutableStateOf(settings.showFoldersFirst)
    }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var sortOrder by rememberSaveable { mutableStateOf(SortOrder.RECENT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var streamUrl by rememberSaveable { mutableStateOf("") }
    var recentStreams by rememberSaveable { mutableStateOf(ArrayList<String>()) }

    BackHandler(enabled = !isNetworkTab && selectedFolderKey != null) {
        selectedFolderKey = null
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val resolved = MediaRepository.resolveExternalMedia(context, uri, null)
            if (resolved.type == MediaType.AUDIO) {
                Toast.makeText(context, "Choisissez une vidéo.", Toast.LENGTH_SHORT).show()
            } else {
                onPlayMedia(listOf(resolved), 0)
            }
        }
    }

    val sortedVideos = remember(videos, favorites, favoritesOnly, sortOrder) {
        val base = if (favoritesOnly) {
            videos.filter { it.uri.toString() in favorites }
        } else {
            videos
        }
        when (sortOrder) {
            SortOrder.RECENT -> base
            SortOrder.NAME -> base.sortedBy { it.title.lowercase(Locale.ROOT) }
            SortOrder.DURATION -> base.sortedByDescending { it.durationMs }
            SortOrder.SIZE -> base.sortedByDescending { it.sizeBytes }
        }
    }

    val currentFolderTitle = selectedFolderKey?.let { key ->
        videos.firstOrNull { it.folderKey == key }?.folderName
    }

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.height(52.dp),
                title = {
                    Text(
                        text = if (!isNetworkTab && currentFolderTitle != null) {
                            currentFolderTitle
                        } else {
                            "Play Everythings"
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    if (!isNetworkTab && selectedFolderKey != null) {
                        IconButton(onClick = { selectedFolderKey = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Retour"
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualiser"
                        )
                    }
                    IconButton(onClick = { openDocumentLauncher.launch(arrayOf("video/*")) }) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Ouvrir une vidéo"
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Réglages"
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(modifier = Modifier.height(64.dp)) {
                NavigationBarItem(
                    selected = !isNetworkTab,
                    onClick = { isNetworkTab = false },
                    icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                    label = { Text("Vidéos") }
                )
                NavigationBarItem(
                    selected = isNetworkTab,
                    onClick = { isNetworkTab = true },
                    icon = { Icon(Icons.Default.WifiTethering, contentDescription = null) },
                    label = { Text("Réseau") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isNetworkTab) {
                NetworkStreamTab(
                    url = streamUrl,
                    onUrlChange = { streamUrl = it },
                    recentStreams = recentStreams,
                    onPlayStream = { rawLink ->
                        val trimmed = rawLink.trim()
                        val uri = Uri.parse(trimmed)
                        val resolved = MediaRepository.resolveExternalMedia(context, uri, null)
                        if (resolved.type == MediaType.AUDIO) {
                            Toast.makeText(
                                context,
                                "Les flux audio seuls ne sont pas pris en charge.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            val updated = ArrayList<String>()
                            updated.add(trimmed)
                            updated.addAll(recentStreams.filter { it != trimmed }.take(9))
                            recentStreams = updated
                            onPlayMedia(listOf(resolved), 0)
                        }
                    }
                )
            } else {
                if (!libraryAccess.video || libraryAccess.limited) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (libraryAccess.limited) {
                                "Accès limité aux vidéos"
                            } else {
                                "Autorisez l’accès aux vidéos."
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = onRequestAccess) {
                            Text("Autoriser")
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text("Rechercher une vidéo") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showFolders,
                        onClick = {
                            showFolders = !showFolders
                            selectedFolderKey = null
                        },
                        label = { Text("Dossiers") }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = {
                            favoritesOnly = !favoritesOnly
                            selectedFolderKey = null
                        },
                        label = { Text("Favoris") }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Trier"
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${if (sortOrder == order) "✓ " else ""}${order.label}")
                                    },
                                    onClick = {
                                        sortOrder = order
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                LibrarySection(
                    items = sortedVideos,
                    query = searchQuery,
                    showFolders = showFolders,
                    selectedFolderKey = selectedFolderKey,
                    onSelectFolder = { selectedFolderKey = it },
                    emptyText = if (favoritesOnly) {
                        "Aucun favori dans la médiathèque."
                    } else {
                        "Aucune vidéo trouvée."
                    },
                    onOpenExternal = { openDocumentLauncher.launch(arrayOf("video/*")) },
                    onClearSearch = { searchQuery = "" },
                    favorites = favorites,
                    onToggleFavorite = onToggleFavorite,
                    onOpenPlaylist = onPlayMedia
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
            onClearResumeHistory = onClearResumeHistory,
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
private fun LibrarySection(
    items: List<MediaItem>,
    query: String,
    showFolders: Boolean,
    selectedFolderKey: String?,
    onSelectFolder: (String) -> Unit,
    emptyText: String,
    onOpenExternal: () -> Unit,
    onClearSearch: () -> Unit,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onOpenPlaylist: (List<MediaItem>, Int) -> Unit
) {
    val filtered = remember(items, query) {
        if (query.isBlank()) {
            items
        } else {
            items.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.folderName.contains(query, ignoreCase = true)
            }
        }
    }

    if (filtered.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (query.isBlank()) Icons.Default.FolderOpen else Icons.Default.Search,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (query.isBlank()) emptyText else "Aucun résultat pour cette recherche.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = if (query.isBlank()) onOpenExternal else onClearSearch) {
                    Text(if (query.isBlank()) "Ouvrir un fichier" else "Effacer la recherche")
                }
            }
        }
        return
    }

    if (selectedFolderKey != null) {
        val folderItems = remember(filtered, selectedFolderKey) {
            filtered.filter { it.folderKey == selectedFolderKey }
        }
        VideoList(
            items = folderItems,
            favorites = favorites,
            onToggleFavorite = onToggleFavorite,
            onOpenPlaylist = onOpenPlaylist
        )
        return
    }

    if (showFolders && query.isBlank()) {
        val folders = remember(filtered) { MediaRepository.groupByFolder(filtered) }
        FolderList(folders = folders, onSelectFolder = onSelectFolder)
    } else {
        VideoList(
            items = filtered,
            favorites = favorites,
            onToggleFavorite = onToggleFavorite,
            onOpenPlaylist = onOpenPlaylist
        )
    }
}

@Composable
private fun FolderList(
    folders: List<MediaFolder>,
    onSelectFolder: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(folders, key = { it.key }) { folder ->
            Card(
                onClick = { onSelectFolder(folder.key) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        val countLabel = if (folder.items.size > 1) {
                            "${folder.items.size} fichiers"
                        } else {
                            "1 fichier"
                        }
                        val totalSize = folder.items.sumOf { it.sizeBytes }
                        Text(
                            text = "$countLabel • ${MediaRepository.formatFileSize(totalSize)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoList(
    items: List<MediaItem>,
    favorites: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onOpenPlaylist: (List<MediaItem>, Int) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        itemsIndexed(items, key = { _, item -> item.uri.toString() }) { index, item ->
            Card(
                onClick = { onOpenPlaylist(items, index) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoThumbnail(item = item)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = item.subtitle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = if (item.durationMs > 0L) {
                            MediaRepository.formatTime(item.durationMs)
                        } else {
                            ""
                        },
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    val uriString = item.uri.toString()
                    val isFav = uriString in favorites
                    IconButton(onClick = { onToggleFavorite(uriString) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isFav) {
                                "Retirer des favoris"
                            } else {
                                "Ajouter aux favoris"
                            },
                            tint = if (isFav) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoThumbnail(item: MediaItem) {
    val context = LocalContext.current
    var bitmap by remember(item.uri) {
        mutableStateOf(ThumbnailCache.get(item.uri.toString()))
    }

    LaunchedEffect(item.uri) {
        if (bitmap == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && item.uri.scheme == "content") {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.loadThumbnail(item.uri, Size(160, 90), null)
                }.getOrNull()
            }
            if (loaded != null) {
                ThumbnailCache.put(item.uri.toString(), loaded)
                bitmap = loaded
            }
        }
    }

    Box(
        modifier = Modifier
            .size(width = 80.dp, height = 46.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun NetworkStreamTab(
    url: String,
    onUrlChange: (String) -> Unit,
    recentStreams: ArrayList<String>,
    onPlayStream: (String) -> Unit
) {
    var invalidUrl by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text(
            text = "Lire un flux réseau (Stream)",
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Flux vidéo HTTP/HTTPS, HLS, DASH, RTSP et RTMP.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = url,
            onValueChange = {
                invalidUrl = false
                onUrlChange(it)
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://exemple.com/flux.m3u8") },
            isError = invalidUrl,
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
        if (invalidUrl) {
            Text(
                text = "Saisissez une adresse HTTP, HTTPS, RTSP ou RTMP valide.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = {
                val parsed = Uri.parse(url.trim())
                val scheme = parsed.scheme?.lowercase(Locale.ROOT)
                val host = parsed.host
                val isBad = scheme !in setOf("http", "https", "rtsp", "rtmp") || host.isNullOrBlank()
                invalidUrl = isBad
                if (!isBad) {
                    onPlayStream(url)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = url.isNotBlank(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Lancer le stream", fontWeight = FontWeight.SemiBold)
        }

        if (recentStreams.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Liens récents",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentStreams) { link ->
                    Card(
                        onClick = { onPlayStream(link) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = link,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
