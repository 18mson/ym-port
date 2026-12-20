package com.ymport

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreShelf
import uniffi.ytm_core.artistInfo
import uniffi.ytm_core.saveCollectionToLibrary
import uniffi.ytm_core.setSubscribe
import uniffi.ytm_core.fetchCollectionTracks
import uniffi.ytm_core.editPlaylist
import uniffi.ytm_core.deletePlaylist
import uniffi.ytm_core.removeFromPlaylist
import uniffi.ytm_core.moveInPlaylist
import uniffi.ytm_core.exportPlaylist
import uniffi.ytm_core.fetchPlaylistSorts
import uniffi.ytm_core.applyPlaylistSort
import uniffi.ytm_core.setPlaylistCover
import uniffi.ytm_core.removePlaylistCover
import uniffi.ytm_core.fetchCollaboration
import uniffi.ytm_core.setCollaboration
import uniffi.ytm_core.setSpeedDial
import uniffi.ytm_core.fetchArtistDetail
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

/** An album/playlist view, or an artist's top songs, opened from a card. */
@Composable
fun CollectionScreen(
    title: String,
    id: String,
    kind: String,
    signedIn: Boolean,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit,
    onBack: () -> Unit,
    hideExplicit: Boolean = false,
    onOpenCollection: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tracks by remember(id) { mutableStateOf<List<TrackItem>>(emptyList()) }
    var artistShelves by remember(id) { mutableStateOf<List<CoreShelf>>(emptyList()) }
    var showSuggestions by remember(id) { mutableStateOf(false) }
    var refreshKey by remember(id) { mutableIntStateOf(0) }
    var find by remember(id) { mutableStateOf("") }
    var showPlaylistMenu by remember(id) { mutableStateOf(false) }
    var showEditDialog by remember(id) { mutableStateOf(false) }
    var showDeleteDialog by remember(id) { mutableStateOf(false) }
    var exportText by remember(id) { mutableStateOf<Pair<String, String>?>(null) }
    var busyAction by remember(id) { mutableStateOf(false) }
    var showSortDialog by remember(id) { mutableStateOf(false) }
    var sortItems by remember(id) { mutableStateOf<List<uniffi.ytm_core.CoreSortOption>>(emptyList()) }
    var showCollabDialog by remember(id) { mutableStateOf(false) }
    var collab by remember(id) { mutableStateOf<uniffi.ytm_core.CoreCollaboration?>(null) }

    var downloadingAll by remember(id) { mutableStateOf(false) }
    var downloadAllText by remember(id) { mutableStateOf<String?>(null) }
    var actionError by remember(id) { mutableStateOf<String?>(null) }
    // Kept-downloaded playlist: songs added to it later download automatically.
    var keptPlaylist by remember(id, kind) {
        mutableStateOf(kind == "playlist" && Downloads.keptPlaylists(context).contains(id))
    }
    var keptSynced by remember(id) { mutableStateOf(false) }
    // Liked Songs rides the download-liked setting instead of the per-list
    // toggle: while it's on, this list syncs like a kept playlist ("LM" upstream).
    val isLikedCollection = id == Downloads.LIKED_VIDEOS_ID
    fun effectiveKeptNow(): Boolean =
        keptPlaylist || (isLikedCollection && Downloads.likedDownloadsEnabled(context))
    fun keptListId(): String = if (isLikedCollection) Downloads.LIKED_MUSIC_ID else id
    // Playlist drag reorder (long-press the ≡ handle; commits once on
    // release via moveInPlaylist). Only with no find text, so visible
    // ordinals map 1:1 to track indexes; ↑/↓ buttons remain as fallback.
    val collListState = androidx.compose.foundation.lazy.rememberLazyListState()
    var collDragRealIndex by remember { mutableStateOf<Int?>(null) }
    var collDragOrdinal by remember { mutableIntStateOf(-1) }
    var collDragOffsetY by remember { mutableFloatStateOf(0f) }
    var collDragTargetReal by remember { mutableIntStateOf(-1) }

    fun collDragTargetFor(offsetY: Float, visibleNow: List<IndexedValue<TrackItem>>): Int {
        val info = collListState.layoutInfo.visibleItemsInfo
        val dragged = info.firstOrNull { it.key == "coll-$collDragOrdinal" } ?: return collDragRealIndex ?: -1
        val center = dragged.offset + dragged.size / 2 + offsetY
        val visibleColl = info.filter { (it.key as? String)?.startsWith("coll-") == true }
        val nearest = visibleColl.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - center) } ?: return collDragRealIndex ?: -1
        val ordinal = (nearest.key as String).removePrefix("coll-").toIntOrNull() ?: return collDragRealIndex ?: -1
        return visibleNow.getOrNull(ordinal)?.index ?: collDragRealIndex ?: -1
    }

    fun commitCollDrag() {
        val from = collDragRealIndex
        val to = collDragTargetReal
        collDragRealIndex = null
        collDragOffsetY = 0f
        if (from == null || to !in tracks.indices || from == to || busyAction) return
        val before = when {
            to >= tracks.lastIndex -> ""
            from < to -> tracks.getOrNull(to + 1)?.setId.orEmpty()
            else -> tracks[to].setId
        }
        busyAction = true
        scope.launch {
            val err = withContext(Dispatchers.IO) { moveInPlaylist(id, tracks[from].setId, before) }
            busyAction = false
            if (err.isBlank()) refreshKey++ else actionError = err
        }
    }

    val playlistSuggestionsPref = remember(context, id) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .getBoolean("playlist_suggestions", true)
    }

    fun startDownloadAll(snapshot: List<TrackItem>) {
        // Settings › Downloads › Keep downloaded playlists synced: downloading
        // a playlist turns its Keep downloaded on (upstream's global switch).
        if (kind == "playlist" && !isLikedCollection && !keptPlaylist &&
            context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                .getBoolean("keep_downloaded_playlists", false)
        ) {
            keptPlaylist = true
            Downloads.setKeptPlaylist(context, id, true)
        }
        val keptNow = effectiveKeptNow()
        downloadingAll = true
        actionError = null
        scope.launch {
            var done = 0
            var firstError: String? = null
            var cancelled = false
            for (t in snapshot) {
                if (t.localUri == null && !Downloads.isDownloaded(context, t.id)) {
                    val err = Downloads.download(
                        context, t,
                        listId = id, listTitle = title, listAlbum = kind == "album",
                        keptPlaylistId = if (keptNow) keptListId() else null
                    ) { }
                    if (err == "Download cancelled") {
                        cancelled = true
                        break
                    }
                    if (err != null && firstError == null) firstError = err
                }
                done++
                downloadAllText = "Downloading $done/${snapshot.size}"
            }
            if (keptNow && !cancelled) {
                withContext(Dispatchers.IO) {
                    Downloads.relist(context, mapOf(keptListId() to snapshot.map { it.id }))
                }
            }
            downloadingAll = false
            downloadAllText = null
            if (firstError != null) actionError = firstError
        }
    }
    var loading by remember(id) { mutableStateOf(true) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var subscribed by remember(id) { mutableStateOf<Boolean?>(null) }
    var channelId by remember(id) { mutableStateOf("") }
    var savedCollection by remember(id) { mutableStateOf(false) }
    var collectionPinned by remember(id, kind) { mutableStateOf(SpeedDialPins.isPinned(context, kind, id)) }

    // A kept playlist downloads whatever it now lists that isn't on disk yet.
    LaunchedEffect(tracks) {
        if (effectiveKeptNow() && !keptSynced && tracks.isNotEmpty()) {
            keptSynced = true
            startDownloadAll(tracks)
        }
    }

    BackHandler { onBack() }

    LaunchedEffect(id, kind, refreshKey, hideExplicit) {
        loading = true
        error = null
        try {
            val page = withContext(Dispatchers.IO) { fetchCollectionTracks(id, kind) }
            tracks = page.tracks.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            error = page.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
        if (kind == "artist") {
            try {
                artistShelves = withContext(Dispatchers.IO) { fetchArtistDetail(id) }.shelves
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                artistShelves = emptyList()
            }
        }
        loading = false
    }

    fun reload() {
        refreshKey++
    }

    // Cover-photo picker: downscale to JPEG here, the core uploads the bytes.
    val coverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busyAction = true
            scope.launch {
                val err = try {
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Couldn't open that image")
                        val bmp = stream.use { BitmapFactory.decodeStream(it) }
                            ?: throw IllegalStateException("That file is not an image")
                        val scaled = if (maxOf(bmp.width, bmp.height) > 1024) {
                            val scale = 1024f / maxOf(bmp.width, bmp.height)
                            android.graphics.Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * scale).toInt().coerceAtLeast(1),
                                (bmp.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else bmp
                        val out = java.io.ByteArrayOutputStream()
                        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
                        setPlaylistCover(id, out.toByteArray())
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: "Couldn't set the cover"
                }
                busyAction = false
                if (err.isBlank()) reload() else actionError = err
            }
        }
    }

    LaunchedEffect(id, kind, signedIn) {
        if (kind == "artist" && signedIn) {
            try {
                val info = withContext(Dispatchers.IO) { artistInfo(id) }
                if (info.error.isBlank()) {
                    subscribed = info.subscribed
                    channelId = info.channelId
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                subscribed = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (kind == "playlist" && tracks.isNotEmpty() && !isLikedCollection) {
                TextButton(
                    enabled = !downloadingAll,
                    onClick = {
                        val target = !keptPlaylist
                        keptPlaylist = target
                        Downloads.setKeptPlaylist(context, id, target)
                        if (target) {
                            keptSynced = true
                            startDownloadAll(tracks)
                        }
                    }
                ) {
                    Text(if (keptPlaylist) "Kept downloaded" else "Keep downloaded")
                }
            }
            if ((kind == "album" || kind == "playlist") && tracks.isNotEmpty()) {
                IconButton(
                    enabled = !downloadingAll,
                    onClick = { startDownloadAll(tracks) }
                ) {
                    if (downloadingAll) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Icon(Icons.Default.Download, contentDescription = "Download all")
                }
            }
            if (signedIn && kind == "artist" && subscribed != null) {
                TextButton(onClick = {
                    val target = !(subscribed ?: false)
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { setSubscribe(channelId, target) }
                        if (err.isBlank()) subscribed = target else actionError = err
                    }
                }) {
                    Text(if (subscribed == true) "Subscribed" else "Subscribe")
                }
            }
            if (signedIn && (kind == "album" || kind == "playlist")) {
                IconButton(onClick = {
                    val target = !savedCollection
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { saveCollectionToLibrary(id, kind, target) }
                        if (err.isBlank()) savedCollection = target else actionError = err
                    }
                }) {
                    Icon(
                        if (savedCollection) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save to library"
                    )
                }
            }
            if (signedIn && (kind == "album" || kind == "playlist" || kind == "artist")) {
                IconButton(onClick = {
                    collectionPinned = SpeedDialPins.toggle(
                        context,
                        SpeedDialPin(kind, id, title, tracks.firstOrNull()?.thumbUrl.orEmpty())
                    )
                    val pinnedNow = collectionPinned
                    scope.launch {
                        try { withContext(Dispatchers.IO) { setSpeedDial(kind, id, pinnedNow) } } catch (e: Exception) { AppLog.swallowed("speed-dial-sync", e) }
                    }
                }) {
                    Icon(
                        if (collectionPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (collectionPinned) "Unpin from Speed dial" else "Pin to Speed dial",
                        tint = if (collectionPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (signedIn && kind == "playlist") {
                Box {
                    IconButton(onClick = { showPlaylistMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Playlist options")
                    }
                    DropdownMenu(expanded = showPlaylistMenu, onDismissRequest = { showPlaylistMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit playlist") },
                            onClick = {
                                showPlaylistMenu = false
                                showEditDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export playlist…") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    try {
                                        val out = withContext(Dispatchers.IO) { exportPlaylist(id, title, "csv") }
                                        if (out.error.isBlank()) exportText = out.filename to out.text else actionError = out.error
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "export failed"
                                    }
                                    busyAction = false
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Set cover photo") },
                            onClick = {
                                showPlaylistMenu = false
                                coverLauncher.launch("image/*")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove cover photo") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) { removePlaylistCover(id) }
                                    busyAction = false
                                    if (err.isBlank()) reload() else actionError = err
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort playlist…") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    try {
                                        val sorts = withContext(Dispatchers.IO) { fetchPlaylistSorts(id) }
                                        if (sorts.error.isBlank()) {
                                            sortItems = sorts.items
                                            showSortDialog = true
                                        } else actionError = sorts.error
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "Couldn't load sort options"
                                    }
                                    busyAction = false
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Collaborate…") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    try {
                                        val info = withContext(Dispatchers.IO) { fetchCollaboration(id) }
                                        if (info.error.isBlank()) {
                                            collab = info
                                            showCollabDialog = true
                                        } else actionError = info.error
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "Couldn't load collaboration"
                                    }
                                    busyAction = false
                                }
                            }
                        )
                        if (playlistSuggestionsPref) {
                            DropdownMenuItem(
                                text = { Text("Add suggested songs…") },
                                onClick = {
                                    showPlaylistMenu = false
                                    showSuggestions = true
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete playlist") },
                            onClick = {
                                showPlaylistMenu = false
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }
        if (busyAction) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Working…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (showEditDialog) {
            EditPlaylistDialog(
                initialTitle = title,
                onDismiss = { showEditDialog = false },
                onSave = { newTitle, description, privacy ->
                    showEditDialog = false
                    busyAction = true
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { editPlaylist(id, newTitle, description, privacy) }
                        busyAction = false
                        if (err.isBlank()) reload() else actionError = err
                    }
                }
            )
        }
        if (showSuggestions) {
            PlaylistSuggestionsDialog(
                playlistId = id,
                onDismiss = { showSuggestions = false }
            )
        }
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Delete playlist?") },
                text = { Text("“$title” will be deleted from your library. This cannot be undone.") },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        busyAction = true
                        scope.launch {
                            val err = withContext(Dispatchers.IO) { deletePlaylist(id) }
                            busyAction = false
                            if (err.isBlank()) onBack() else actionError = err
                        }
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
                }
            )
        }
        if (showSortDialog) {
            AlertDialog(
                onDismissRequest = { showSortDialog = false },
                title = { Text("Sort playlist") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        if (sortItems.isEmpty()) {
                            Text("YouTube Music offers no sort orders for this playlist.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        sortItems.forEach { option ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showSortDialog = false
                                    busyAction = true
                                    scope.launch {
                                        val err = withContext(Dispatchers.IO) { applyPlaylistSort(id, option.actionsJson) }
                                        busyAction = false
                                        if (err.isBlank()) reload() else actionError = err
                                    }
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = option.on, onClick = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(option.name + if (option.manual) " (custom order)" else "")
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { showSortDialog = false }) { Text("Cancel") } }
            )
        }
        if (showCollabDialog) {
            val info = collab
            AlertDialog(
                onDismissRequest = { showCollabDialog = false },
                title = { Text("Collaborate") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (info == null) {
                            Text("Loading…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            if (info.private) {
                                Text("This playlist is private — make it public in Edit playlist before collaborating.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            SettingsToggleRow(
                                "Collaborate",
                                "People with the link can add and remove songs",
                                info.on
                            ) { on ->
                                busyAction = true
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) { setCollaboration(id, if (on) "on" else "off") }
                                    busyAction = false
                                    if (err.isBlank()) {
                                        collab = withContext(Dispatchers.IO) { fetchCollaboration(id) }
                                    } else actionError = err
                                }
                            }
                            SettingsToggleRow(
                                "Allow new collaborators",
                                "Anyone with the link can join",
                                info.allowNew
                            ) { on ->
                                busyAction = true
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) { setCollaboration(id, if (on) "allow" else "disallow") }
                                    busyAction = false
                                    if (err.isBlank()) {
                                        collab = withContext(Dispatchers.IO) { fetchCollaboration(id) }
                                    } else actionError = err
                                }
                            }
                            if (info.inviteLink.isNotBlank()) {
                                Text(info.inviteLink, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (info.collaborators.isNotEmpty()) {
                                Text("Collaborators: " + info.collaborators.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                },
                confirmButton = {
                    val link = collab?.inviteLink.orEmpty()
                    if (link.isNotBlank()) {
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Playlist invite", link))
                            android.widget.Toast.makeText(context, "Invite link copied", android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text("Copy invite link") }
                    }
                },
                dismissButton = { TextButton(onClick = { showCollabDialog = false }) { Text("Close") } }
            )
        }
        exportText?.let { (filename, text) ->
            AlertDialog(
                onDismissRequest = { exportText = null },
                title = { Text(filename) },
                text = {
                    Text(
                        text.take(4000) + if (text.length > 4000) "\n…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(filename, text))
                        android.widget.Toast.makeText(context, "Export copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                        exportText = null
                    }) { Text("Copy") }
                },
                dismissButton = {
                    TextButton(onClick = { exportText = null }) { Text("Close") }
                }
            )
        }
        if (tracks.isNotEmpty()) {
            AppTextField(
                value = find,
                onValueChange = { find = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = "Find in this list",
                leadingIcon = Icons.Default.Search
            )
        }
        if (actionError != null) {
            Text(actionError!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (downloadAllText != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(downloadAllText!!, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { Downloads.cancelActive() }) { Text("Cancel") }
            }
        }
        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Text(
                "Couldn't load tracks: $error",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )
            tracks.isEmpty() -> Text(
                "No tracks in this collection.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            else -> {
                val visible = tracks.withIndex().filter { (_, t) ->
                    find.isBlank() || t.title.contains(find, ignoreCase = true) || t.artist.contains(find, ignoreCase = true)
                }
                LazyColumn(
                    state = collListState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(visible, key = { ordinal, _ -> "coll-$ordinal" }) { ordinal, (index, track) ->
                        val isDragging = collDragRealIndex == index
                        Column(
                            modifier = Modifier
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer { translationY = if (isDragging) collDragOffsetY else 0f }
                        ) {
                            val collDragEnabled = find.isBlank() && kind == "playlist" && signedIn && track.setId.isNotBlank()
                            val handleModifier = if (collDragEnabled) Modifier.pointerInput(ordinal) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        collDragRealIndex = index
                                        collDragOrdinal = ordinal
                                        collDragTargetReal = index
                                        collDragOffsetY = 0f
                                    },
                                    onDragEnd = { commitCollDrag() },
                                    onDragCancel = {
                                        collDragRealIndex = null
                                        collDragOffsetY = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        collDragOffsetY += amount.y
                                        collDragTargetReal = collDragTargetFor(collDragOffsetY, visible)
                                        val info = collListState.layoutInfo
                                        val draggedInfo = info.visibleItemsInfo.firstOrNull { it.key == "coll-$ordinal" }
                                        if (draggedInfo != null) {
                                            val center = draggedInfo.offset + draggedInfo.size / 2 + collDragOffsetY
                                            val edge = 80.dp.toPx()
                                            val delta = when {
                                                center < info.viewportStartOffset + edge -> -12f
                                                center > info.viewportEndOffset - edge -> 12f
                                                else -> 0f
                                            }
                                            if (delta != 0f) {
                                                scope.launch {
                                                    collListState.scrollBy(delta)
                                                    collDragOffsetY -= delta
                                                }
                                            }
                                        }
                                    }
                                )
                            } else Modifier
                            TrackRow(
                                track = track,
                                onClick = { onSelectTrack(track, tracks, index) },
                                showDragHandle = collDragEnabled,
                                dragHandleModifier = handleModifier
                            )
                            // Owned-playlist rows carry their setVideoId: offer
                            // reorder/remove like the desktop's row actions.
                            if (kind == "playlist" && signedIn && track.setId.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        enabled = !busyAction && index > 0,
                                        onClick = {
                                            val before = tracks.getOrNull(index - 1)?.setId.orEmpty()
                                            busyAction = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) { moveInPlaylist(id, track.setId, before) }
                                                busyAction = false
                                                if (err.isBlank()) reload() else actionError = err
                                            }
                                        }
                                    ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    IconButton(
                                        enabled = !busyAction && index < tracks.lastIndex,
                                        onClick = {
                                            val before = tracks.getOrNull(index + 2)?.setId.orEmpty()
                                            busyAction = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) { moveInPlaylist(id, track.setId, before) }
                                                busyAction = false
                                                if (err.isBlank()) reload() else actionError = err
                                            }
                                        }
                                    ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    IconButton(
                                        enabled = !busyAction,
                                        onClick = {
                                            busyAction = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) { removeFromPlaylist(id, listOf(track.setId), listOf(track.id)) }
                                                busyAction = false
                                                if (err.isBlank()) reload() else actionError = err
                                            }
                                        }
                                    ) { Icon(Icons.Default.Close, contentDescription = "Remove from playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                            }
                        }
                    }
                    if (kind == "artist") {
                        items(artistShelves) { shelf ->
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text(shelf.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(shelf.cards) { card ->
                                        LibraryCard(card, round = card.kind == "artist") {
                                            onOpenCollection(card.title, card.id, card.kind)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
