package com.ymport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.fetchHome
import uniffi.ytm_core.CoreCard
import uniffi.ytm_core.CoreShelf
import uniffi.ytm_core.fetchHomeMore
import uniffi.ytm_core.fetchCharts
import uniffi.ytm_core.fetchNewAlbums
import androidx.compose.ui.draw.alpha

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    signedIn: Boolean,
    hideExplicit: Boolean = false,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit
) {
    var shelves by remember { mutableStateOf<List<CoreShelf>>(emptyList()) }
    var chartTracks by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var chartPlaylists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var newAlbums by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    val homeContext = LocalContext.current
    var pins by remember { mutableStateOf<List<SpeedDialPin>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var continuation by remember { mutableStateOf("") }
    var loadingMore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var hiddenSections by remember {
        mutableStateOf(
            homeContext.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                .getStringSet("hidden_home_sections", emptySet())?.toSet() ?: emptySet()
        )
    }
    fun hideSection(sectionTitle: String) {
        val next = hiddenSections + sectionTitle
        hiddenSections = next
        homeContext.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .edit().putStringSet("hidden_home_sections", next).apply()
    }
    val visibleShelves = shelves.filterNot { it.title.ifBlank { "Home" } in hiddenSections }

    var collection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember { mutableStateOf("") }

    LaunchedEffect(reloadKey) {
        pins = SpeedDialPins.load(homeContext)
        loading = true
        error = null
        continuation = ""
        try {
            val home = withContext(Dispatchers.IO) { fetchHome() }
            shelves = home.shelves
            continuation = home.continuation
            error = home.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
        // Explore: charts and new releases trail the feed; either failing
        // leaves the feed as it was.
        try {
            val charts = withContext(Dispatchers.IO) { fetchCharts() }
            chartTracks = charts.top.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            chartPlaylists = charts.playlists
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            chartTracks = emptyList()
            chartPlaylists = emptyList()
        }
        try {
            newAlbums = withContext(Dispatchers.IO) { fetchNewAlbums() }.cards
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            newAlbums = emptyList()
        }
        loading = false
    }

    if (collection != null) {
        val (id, kind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = id,
            kind = kind,
            signedIn = signedIn,
            onSelectTrack = onSelectTrack,
            onBack = { collection = null },
            onOpenCollection = { t, i, k -> collectionTitle = t; collection = i to k }
        )
        return
    }

    if (loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (error != null) {
                item {
                    Column {
                        Text("Couldn't load Home: $error", color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { reloadKey++ }) { Text("Retry") }
                    }
                }
            } else if (shelves.isEmpty() && pins.isEmpty()) {
                item {
                    Text(
                        text = "Nothing on Home right now. Check your internet connection.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                if (pins.isNotEmpty()) {
                    item {
                        Column {
                            Text("Speed dial", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(pins) { pin ->
                                    Column(
                                        modifier = Modifier.width(140.dp).clickable {
                                            if (pin.kind == "song") {
                                                val item = TrackItem(pin.id, pin.title, "", "", pin.thumbUrl, "")
                                                onSelectTrack(item, listOf(item), 0)
                                            } else {
                                                collectionTitle = pin.title
                                                collection = pin.id to pin.kind
                                            }
                                        }
                                    ) {
                                        AsyncThumb(
                                            pin.thumbUrl,
                                            Modifier.size(140.dp).clip(
                                                if (pin.kind == "artist") RoundedCornerShape(50) else RoundedCornerShape(10.dp)
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(pin.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
                itemsIndexed(visibleShelves) { _, shelf ->
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = shelf.title.ifBlank { "Home" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            var sectionMenu by remember(shelf.title) { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { sectionMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Section options")
                                }
                                DropdownMenu(expanded = sectionMenu, onDismissRequest = { sectionMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Hide section") },
                                        onClick = {
                                            sectionMenu = false
                                            hideSection(shelf.title.ifBlank { "Home" })
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (shelf.kind == "cards") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(shelf.cards) { card ->
                                    Column(
                                        modifier = Modifier
                                            .width(150.dp)
                                            .clickable {
                                                when (card.kind) {
                                                    "song" -> {
                                                        val item = TrackItem(card.id, card.title, card.subtitle, "", card.thumbUrl, "")
                                                        onSelectTrack(item, listOf(item), 0)
                                                    }
                                                    else -> {
                                                        collectionTitle = card.title
                                                        collection = card.id to card.kind
                                                    }
                                                }
                                            }
                                    ) {
                                        AsyncThumb(
                                            card.thumbUrl,
                                            Modifier.size(150.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            card.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (card.subtitle.isNotBlank()) {
                                            Text(
                                                card.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val tracks = shelf.tracks.map { it.toItem() }.hideExplicitTracks(hideExplicit)
                            tracks.forEachIndexed { index, track ->
                                TrackRow(track = track, onClick = { onSelectTrack(track, tracks, index) })
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
                if (chartTracks.isNotEmpty() && "Charts" !in hiddenSections) {
                    item {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Charts",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                var chartsMenu by remember { mutableStateOf(false) }
                                Box {
                                    IconButton(onClick = { chartsMenu = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "Section options")
                                    }
                                    DropdownMenu(expanded = chartsMenu, onDismissRequest = { chartsMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("Hide section") },
                                            onClick = {
                                                chartsMenu = false
                                                hideSection("Charts")
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            chartTracks.forEachIndexed { index, track ->
                                TrackRow(track = track, onClick = { onSelectTrack(track, chartTracks, index) })
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
                if (chartPlaylists.isNotEmpty()) {
                    item {
                        Column {
                            Text("Chart playlists", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(chartPlaylists) { card ->
                                    LibraryCard(card) {
                                        collectionTitle = card.title
                                        collection = card.id to card.kind
                                    }
                                }
                            }
                        }
                    }
                }
                if (newAlbums.isNotEmpty()) {
                    item {
                        Column {
                            Text("New releases", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(newAlbums) { card ->
                                    LibraryCard(card) {
                                        collectionTitle = card.title
                                        collection = card.id to card.kind
                                    }
                                }
                            }
                        }
                    }
                }
                if (continuation.isNotBlank()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            OutlinedButton(
                                enabled = !loadingMore,
                                onClick = {
                                    loadingMore = true
                                    scope.launch {
                                        try {
                                            val more = withContext(Dispatchers.IO) { fetchHomeMore(continuation) }
                                            shelves = shelves + more.shelves
                                            continuation = more.continuation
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


@Composable
fun MoodCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
