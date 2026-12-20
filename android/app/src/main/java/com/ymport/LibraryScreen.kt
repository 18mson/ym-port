package com.ymport

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreCard
import uniffi.ytm_core.fetchLibrary
import uniffi.ytm_core.createPlaylist
import uniffi.ytm_core.uploadAudioFile
import uniffi.ytm_core.deleteUpload
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@Composable
fun LibraryScreen(
    signedIn: Boolean,
    hideExplicit: Boolean = false,
    podcastsOn: Boolean = false,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloads by remember { mutableStateOf<List<DownloadedTrack>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var libPlaylists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libAlbums by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libArtists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libHistory by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var libUploads by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var libPodcasts by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libLoading by remember { mutableStateOf(false) }
    var libError by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var uploadStatus by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }

    // Upload music: copy the picked files to cache (the core uploads by path),
    // then hand each to the account's uploads one at a time.
    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uploading = true
            uploadStatus = "Uploading 0/${uris.size}…"
            scope.launch {
                var done = 0
                var firstError: String? = null
                try {
                    for (uri in uris) {
                        val err = withContext(Dispatchers.IO) {
                            try {
                                val name = queryDisplayName(context, uri) ?: "upload-${System.currentTimeMillis()}"
                                val dir = java.io.File(context.cacheDir, "uploads").apply { mkdirs() }
                                val dest = java.io.File(dir, name)
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    dest.outputStream().use { input.copyTo(it) }
                                } ?: throw IllegalStateException("Couldn't open $name")
                                uploadAudioFile(dest.absolutePath)
                            } catch (e: Exception) {
                                e.message ?: "upload failed"
                            }
                        }
                        if (err.isNotBlank() && firstError == null) firstError = err
                        done++
                        uploadStatus = "Uploading $done/${uris.size}…"
                    }
                } catch (e: CancellationException) {
                    throw e
                }
                uploading = false
                uploadStatus = firstError ?: "Uploaded $done song(s) — they appear here once processed"
                refreshKey++
            }
        }
    }

    var collection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember { mutableStateOf("") }

    LaunchedEffect(refreshKey) {
        downloads = try {
            withContext(Dispatchers.IO) { Downloads.list(context) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    LaunchedEffect(signedIn, refreshKey, podcastsOn, hideExplicit) {
        if (!signedIn) return@LaunchedEffect
        libLoading = true
        libError = null
        try {
            val lib = withContext(Dispatchers.IO) { fetchLibrary() }
            libPlaylists = lib.playlists
            libAlbums = lib.albums
            libArtists = lib.artists
            libHistory = lib.history.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            libUploads = lib.uploads.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            libPodcasts = lib.podcasts
            libError = lib.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            libError = e.message ?: "unknown error"
        }
        libLoading = false
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title ->
                showCreateDialog = false
                scope.launch {
                    try {
                        val made = withContext(Dispatchers.IO) { createPlaylist(title, "") }
                        if (made.error.isBlank()) {
                            refreshKey++
                            collectionTitle = title
                            collection = made.id to "playlist"
                        } else {
                            libError = made.error
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        libError = e.message ?: "couldn't create playlist"
                    }
                }
            }
        )
    }

    if (collection != null) {
        val (id, kind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = id,
            kind = kind,
            signedIn = signedIn,
            hideExplicit = hideExplicit,
            onSelectTrack = onSelectTrack,
            onBack = { collection = null },
            onOpenCollection = { t, i, k -> collectionTitle = t; collection = i to k }
        )
        return
    }

    fun openCard(card: CoreCard) {
        collectionTitle = card.title
        collection = card.id to card.kind
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Downloads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (downloads.isEmpty()) {
            item {
                Text(
                    "No downloads yet. Open a song and tap Download in the player.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // Grouped by the folder each file was saved in (its list's folder
            // when folder-per-list is on, else the loose Downloads folder).
            val queue = downloads.map {
                TrackItem(it.id, it.title, it.artist, "", it.thumbUrl, localUri = Uri.fromFile(it.file).toString())
            }
            for ((folder, group) in Downloads.groupByFolder(downloads)) {
                item(key = "dl-folder-$folder") {
                    Text(
                        folder,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(group) { d ->
                val index = downloads.indexOf(d).coerceAtLeast(0)
                val item = queue.getOrNull(index) ?: TrackItem(
                    id = d.id,
                    title = d.title,
                    artist = d.artist,
                    duration = "",
                    thumbUrl = d.thumbUrl,
                    localUri = Uri.fromFile(d.file).toString()
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { onSelectTrack(queue[index], queue, index) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncThumb(item.thumbUrl, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(
                                    d.file.parentFile?.takeIf { it.name != "downloads" }?.name,
                                    item.artist.takeIf { it.isNotBlank() },
                                    formatDownloadSize(d.sizeBytes).takeIf { d.sizeBytes > 0 }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { Downloads.share(context, d) }) {
                            Icon(Icons.Default.Share, contentDescription = "Share download")
                        }
                        IconButton(onClick = {
                            Downloads.delete(context, d)
                            refreshKey++
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete download")
                        }
                    }
                }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your library", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (signedIn) {
                    TextButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New playlist")
                    }
                }
            }
        }

        if (!signedIn) {
            val sections = listOf("Liked Songs", "Playlists", "Albums", "Artists")
            items(sections) { section ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenSettings() }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(section, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            "Sign-in required — open Settings to sign in",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        collectionTitle = "Liked Songs"
                        collection = "FEmusic_liked_videos" to "playlist"
                    }
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liked Songs", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("Songs you liked, plus songs from saved albums and playlists", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (libLoading) {
                item { Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            if (libError != null) {
                item { Text("Library: $libError", color = MaterialTheme.colorScheme.error) }
            }
            if (libPlaylists.isNotEmpty()) {
                item { Text("Playlists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libPlaylists) { card -> LibraryCard(card) { openCard(card) } }
                    }
                }
            }
            if (libAlbums.isNotEmpty()) {
                item { Text("Albums", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libAlbums) { card -> LibraryCard(card) { openCard(card) } }
                    }
                }
            }
            if (libArtists.isNotEmpty()) {
                item { Text("Artists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libArtists) { card -> LibraryCard(card, round = true) { openCard(card) } }
                    }
                }
            }
            if (podcastsOn && libPodcasts.isNotEmpty()) {
                item { Text("Podcasts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libPodcasts) { card -> LibraryCard(card) { openCard(card) } }
                    }
                }
            }
            if (libHistory.isNotEmpty()) {
                item { Text("History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                itemsIndexed(libHistory) { index, track ->
                    TrackRow(track = track, onClick = { onSelectTrack(track, libHistory, index) })
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Uploads", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(
                        enabled = !uploading,
                        onClick = { uploadLauncher.launch(arrayOf("audio/*")) }
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upload music")
                    }
                }
            }
            if (uploadStatus != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uploading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(uploadStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (libUploads.isEmpty() && !libLoading) {
                item {
                    Text(
                        "No uploads yet. Upload MP3, M4A, FLAC or OGG files to listen to them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            itemsIndexed(libUploads) { index, track ->
                TrackRow(
                    track = track,
                    onClick = { onSelectTrack(track, libUploads, index) },
                    onDeleteUpload = { victim ->
                        scope.launch {
                            val err = withContext(Dispatchers.IO) { deleteUpload(victim.uploadEntity) }
                            if (err.isBlank()) {
                                refreshKey++
                            } else {
                                libError = err
                            }
                        }
                    }
                )
            }
            if (!libLoading && libPlaylists.isEmpty() && libAlbums.isEmpty() && libArtists.isEmpty() && libHistory.isEmpty() && libUploads.isEmpty()) {
                item {
                    Text(
                        "Nothing saved yet. Like songs or save albums and playlists to see them here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}


@Composable
fun LibraryCard(card: CoreCard, round: Boolean = false, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp).clickable { onClick() }) {
        AsyncThumb(
            card.thumbUrl,
            Modifier.size(140.dp).clip(if (round) RoundedCornerShape(50) else RoundedCornerShape(10.dp))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(card.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (card.subtitle.isNotBlank()) {
            Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
