package com.ymport

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreCard
import uniffi.ytm_core.CoreMood
import uniffi.ytm_core.fetchMood
import uniffi.ytm_core.fetchMoods
import uniffi.ytm_core.fetchTrack
import uniffi.ytm_core.CoreShelf
import uniffi.ytm_core.searchTracksMore
import uniffi.ytm_core.searchTracks
import uniffi.ytm_core.fetchSuggestions
import uniffi.ytm_core.forgetSuggestion
import uniffi.ytm_core.searchInScope
import uniffi.ytm_core.recognizeAudio
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.ui.draw.alpha
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(signedIn: Boolean, hideExplicit: Boolean = false, onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf("all") }
    val hideSearchVideos = remember(context) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .getBoolean("hide_search_videos", false)
    }
    var continuation by remember { mutableStateOf("") }
    var loadingMore by remember { mutableStateOf(false) }
    var downloadedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var moods by remember { mutableStateOf<List<CoreMood>>(emptyList()) }
    var moodShelves by remember { mutableStateOf<List<CoreShelf>?>(null) }
    var moodTitle by remember { mutableStateOf("") }
    var moodLoading by remember { mutableStateOf(false) }
    var collection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember { mutableStateOf("") }
    // Search-box suggestions (terms + likely hits) and Library/Uploads cards.
    var suggestions by remember { mutableStateOf<List<uniffi.ytm_core.CoreSuggestion>>(emptyList()) }
    var suggestionCards by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var scopedCards by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    // Once the search is submitted (keyboard search action, or a suggestion
    // tapped), suggestions hide and the search runs at once.
    var submitted by remember { mutableStateOf(false) }
    var searchNonce by remember { mutableIntStateOf(0) }
    var lastSearchNonce by remember { mutableIntStateOf(0) }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Recognize Song: record a few seconds, fingerprint in the core.
    var recogListening by remember { mutableStateOf(false) }
    var recogWorking by remember { mutableStateOf(false) }
    var recogResult by remember { mutableStateOf<uniffi.ytm_core.CoreRecognizeResult?>(null) }
    val recogCancelled = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    fun startRecognize() {
        recogCancelled.set(false)
        recogListening = true
        recogResult = null
        scope.launch {
            try {
                val samples = withContext(Dispatchers.IO) {
                    val rate = 44100
                    val minBuf = AudioRecord.getMinBufferSize(
                        rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                    )
                    val rec = AudioRecord(
                        MediaRecorder.AudioSource.MIC, rate,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(minBuf, 4096)
                    )
                    if (rec.state != AudioRecord.STATE_INITIALIZED) {
                        rec.release()
                        throw IllegalStateException("Microphone unavailable")
                    }
                    val out = mutableListOf<Float>()
                    val buf = ShortArray(4096)
                    try {
                        rec.startRecording()
                        val target = rate * 6
                        while (out.size < target && !recogCancelled.get()) {
                            val n = rec.read(buf, 0, buf.size)
                            if (n > 0) {
                                for (i in 0 until n) out.add(buf[i] / 32768f)
                            }
                        }
                    } finally {
                        try { rec.stop() } catch (e: Exception) { }
                        rec.release()
                    }
                    out
                }
                recogListening = false
                if (!recogCancelled.get() && samples.isNotEmpty()) {
                    recogWorking = true
                    recogResult = withContext(Dispatchers.IO) { recognizeAudio(samples, 44100L) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                recogResult = uniffi.ytm_core.CoreRecognizeResult(false, "", "", "", e.message ?: "Recognition failed")
            }
            recogListening = false
            recogWorking = false
        }
    }

    val recogPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startRecognize()
        } else {
            recogResult = uniffi.ytm_core.CoreRecognizeResult(
                false, "", "", "", "Microphone permission denied"
            )
        }
    }

    // Debounced suggestions as the user types (signed-in past searches come
    // first, with a forget token each).
    LaunchedEffect(query, mode) {
        if (query.isBlank() || mode == "offline" || mode == "library" || mode == "uploads") {
            suggestions = emptyList()
            suggestionCards = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        try {
            val found = withContext(Dispatchers.IO) { fetchSuggestions(query) }
            suggestions = found.items
            suggestionCards = found.cards
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            suggestions = emptyList()
            suggestionCards = emptyList()
        }
    }

    LaunchedEffect(Unit) {
        try {
            moods = withContext(Dispatchers.IO) { fetchMoods() }
        } catch (e: Exception) {
            moods = emptyList()
        }
    }
    var recents by remember {
        mutableStateOf(
            context.getSharedPreferences("search", Context.MODE_PRIVATE)
                .getString("recents", "")
                ?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
        )
    }

    fun saveRecent(q: String) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + recents.filter { !it.equals(trimmed, ignoreCase = true) }).take(8)
        recents = updated
        context.getSharedPreferences("search", Context.MODE_PRIVATE)
            .edit().putString("recents", updated.joinToString("|")).apply()
    }

    LaunchedEffect(query, mode, hideExplicit, searchNonce) {
        val isSubmitRun = searchNonce != lastSearchNonce
        lastSearchNonce = searchNonce
        error = null
        continuation = ""
        scopedCards = emptyList()
        if (mode == "offline") {
            searching = true
            val all = withContext(Dispatchers.IO) { Downloads.list(context) }
            downloadedIds = all.map { it.id }.toSet()
            val q = query.trim().lowercase()
            results = all
                .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
                .map {
                    TrackItem(
                        id = it.id,
                        title = it.title,
                        artist = it.artist,
                        duration = "",
                        thumbUrl = it.thumbUrl,
                        localUri = Uri.fromFile(it.file).toString()
                    )
                }
            searching = false
            return@LaunchedEffect
        }
        if (query.isBlank()) {
            results = emptyList()
            scopedCards = emptyList()
            searching = false
            downloadedIds = withContext(Dispatchers.IO) { Downloads.list(context).map { it.id }.toSet() }
            return@LaunchedEffect
        }
        if (mode == "library" || mode == "uploads") {
            searching = true
            scopedCards = emptyList()
            delay(if (isSubmitRun) 60 else 400)
            try {
                val scoped = withContext(Dispatchers.IO) { searchInScope(query, mode) }
                results = (scoped.tracks.map { it.toItem() } + scoped.episodes.map { it.toItem() })
                    .hideExplicitTracks(hideExplicit)
                    .distinctBy { it.id }
                scopedCards = scoped.cards
                error = scoped.error.takeIf { it.isNotBlank() }
                if (results.isNotEmpty()) saveRecent(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "unknown error"
            }
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(if (isSubmitRun) 60 else 400)
        try {
            val page = withContext(Dispatchers.IO) { searchTracks(query, mode == "videos") }
            var tracks = page.tracks.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            val dl = withContext(Dispatchers.IO) { Downloads.list(context).map { it.id }.toSet() }
            downloadedIds = dl
            if (mode == "streaming") tracks = tracks.filter { !dl.contains(it.id) }
            results = tracks
            continuation = page.continuation
            error = page.error.takeIf { it.isNotBlank() }
            if (tracks.isNotEmpty()) saveRecent(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
        searching = false
    }

    if (collection != null) {
        val (cid, ckind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = cid,
            kind = ckind,
            signedIn = signedIn,
            onSelectTrack = onSelectTrack,
            onBack = { collection = null },
            onOpenCollection = { t, i, k -> collectionTitle = t; collection = i to k }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextField(
            value = query,
            onValueChange = {
                query = it
                submitted = false
            },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                imeAction = androidx.compose.ui.text.input.ImeAction.Search
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onSearch = {
                    submitted = true
                    searchNonce++
                    keyboardController?.hide()
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape),
            shape = CircleShape,
            placeholder = { Text("Title, artist, or lyric snippet...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecognize()
                        } else {
                            recogPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Icon(Icons.Default.Headphones, contentDescription = "Recognize song")
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )

        if (recogListening || recogWorking) {
            AlertDialog(
                onDismissRequest = { recogCancelled.set(true) },
                title = { Text(if (recogListening) "Listening…" else "Identifying…") },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            if (recogListening) "Point the microphone at the music playing nearby."
                            else "Matching it to a song…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { recogCancelled.set(true) }) { Text("Cancel") }
                }
            )
        }
        recogResult?.let { result ->
            AlertDialog(
                onDismissRequest = { recogResult = null },
                title = { Text(if (result.found) "Song recognized" else "Not recognized") },
                text = {
                    Text(
                        if (result.found) {
                            "${result.title} — ${result.artist}" +
                                if (result.videoId.isBlank()) "\n(No YouTube Music match — search for it instead.)" else ""
                        } else {
                            result.error.ifBlank { "No match found" }
                        }
                    )
                },
                confirmButton = {
                    if (result.found && result.videoId.isNotBlank()) {
                        TextButton(onClick = {
                            recogResult = null
                            scope.launch {
                                try {
                                    val item = withContext(Dispatchers.IO) { fetchTrack(result.videoId) }
                                        .tracks.firstOrNull()?.toItem()
                                    if (item != null) onSelectTrack(item, listOf(item), 0)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) { }
                            }
                        }) { Text("Play") }
                    }
                },
                dismissButton = {
                    Row {
                        if (result.found) {
                            TextButton(onClick = {
                                query = "${result.artist} ${result.title}".trim()
                                submitted = true
                                searchNonce++
                                recogResult = null
                            }) { Text("Search") }
                        }
                        TextButton(onClick = { recogResult = null }) { Text("Close") }
                    }
                }
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf("all" to "All", "videos" to "Video", "offline" to "Offline", "streaming" to "Streaming", "library" to "Library", "uploads" to "Uploads")
                    .filter { !hideSearchVideos || it.first != "videos" }
            ) { (key, label) ->
                FilterChip(
                    selected = mode == key,
                    onClick = { mode = key },
                    label = { Text(label, maxLines = 1, softWrap = false) }
                )
            }
        }

        // Autocomplete: terms (tap to search; the X forgets a past search)
        // and the songs/artists/albums they most likely mean.
        if (!submitted && (suggestions.isNotEmpty() || suggestionCards.isNotEmpty()) && mode != "offline") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.take(6).forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.weight(1f).clickable {
                                query = s.text
                                submitted = true
                                searchNonce++
                                keyboardController?.hide()
                            }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(s.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (s.forget.isNotBlank()) {
                            IconButton(onClick = {
                                suggestions = suggestions.filter { it !== s }
                                scope.launch { try { withContext(Dispatchers.IO) { forgetSuggestion(s.forget) } } catch (e: Exception) { } }
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Forget search", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (suggestionCards.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(suggestionCards.filter { it.kind != "song" }) { card ->
                            LibraryCard(card) {
                                collectionTitle = card.title
                                collection = card.id to card.kind
                            }
                        }
                    }
                }
            }
        }

        if (query.isBlank() && mode != "offline") {
            if (recents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Recent Searches",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            recents = emptyList()
                            context.getSharedPreferences("search", Context.MODE_PRIVATE)
                                .edit().remove("recents").apply()
                        }) {
                            Text("Clear all", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recents.forEach { recent ->
                            SuggestionChip(
                                onClick = {
                                    query = recent
                                    submitted = true
                                    searchNonce++
                                    keyboardController?.hide()
                                },
                                icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(recent) }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Browse Moods",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (moodLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Loading moods…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (moodShelves != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(moodTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { moodShelves = null }) { Text("Close") }
                    }
                    moodShelves!!.forEach { shelf ->
                        if (shelf.title.isNotBlank()) {
                            Text(shelf.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (shelf.kind == "cards") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(shelf.cards) { card ->
                                    LibraryCard(card) {
                                        collectionTitle = card.title
                                        collection = card.id to card.kind
                                    }
                                }
                            }
                        } else {
                            val shelfTracks = shelf.tracks.map { it.toItem() }
                            shelfTracks.forEachIndexed { idx, track ->
                                TrackRow(track = track, onClick = { onSelectTrack(track, shelfTracks, idx) })
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                } else if (moods.isEmpty()) {
                    Text("Moods are not available right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val moodIcons = listOf(
                        Icons.Default.Bedtime, Icons.Default.LocalCafe, Icons.Default.MusicNote,
                        Icons.Default.GraphicEq, Icons.Default.Album, Icons.Default.Favorite
                    )
                    moods.groupBy { it.group }.forEach { (group, items) ->
                        Text(group, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        items.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { mood ->
                                    val globalIdx = moods.indexOf(mood)
                                    MoodCard(
                                        title = mood.title,
                                        subtitle = group,
                                        icon = moodIcons[globalIdx % moodIcons.size],
                                        tint = if (globalIdx % 2 == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        moodTitle = mood.title
                                        moodLoading = true
                                        scope.launch {
                                            try {
                                                val home = withContext(Dispatchers.IO) { fetchMood(mood.params) }
                                                moodShelves = home.shelves
                                                if (home.error.isNotBlank()) error = home.error
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                error = e.message ?: "unknown error"
                                            }
                                            moodLoading = false
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else when {
            searching -> {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            error != null -> {
                Text("Search failed: $error", color = MaterialTheme.colorScheme.error)
            }
            results.isEmpty() -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.MusicOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text("No matching songs or lyrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Try different keywords or change the audio source filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                if (scopedCards.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(scopedCards) { card ->
                            LibraryCard(card, round = card.kind == "artist") {
                                collectionTitle = card.title
                                collection = card.id to card.kind
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Matches in Songs & Lyrics",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${results.size} results",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        results.forEachIndexed { index, track ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                            val offline = track.localUri != null || downloadedIds.contains(track.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTrack(track, results, index) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncThumb(
                                    track.thumbUrl,
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (offline) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                                Text(
                                                    "Offline",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        track.artist + if (offline) " · Offline" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (track.duration.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        track.duration,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (continuation.isNotBlank() && mode != "offline") {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    enabled = !loadingMore,
                                    onClick = {
                                        loadingMore = true
                                        scope.launch {
                                            try {
                                                val more = withContext(Dispatchers.IO) { searchTracksMore(continuation) }
                                                results = (results + more.tracks.map { it.toItem() }).distinctBy { it.id }
                                                continuation = more.continuation
                                                if (more.error.isNotBlank()) error = more.error
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                error = e.message ?: "unknown error"
                                            }
                                            loadingMore = false
                                        }
                                    }
                                ) {
                                    if (loadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text("Show more")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
