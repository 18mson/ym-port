package com.ymport

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreShelf
import uniffi.ytm_core.fetchRelated

/** Related songs/playlists/artists for the playing track, in shelves like Home. */
@Composable
fun RelatedPage(
    track: TrackItem,
    signedIn: Boolean,
    onClose: () -> Unit,
    onPlayQueue: (TrackItem, List<TrackItem>, Int) -> Unit
) {
    var shelves by remember(track.id) { mutableStateOf<List<CoreShelf>?>(null) }
    var error by remember(track.id) { mutableStateOf<String?>(null) }
    var collection by remember(track.id) { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember(track.id) { mutableStateOf("") }

    BackHandler { onClose() }

    LaunchedEffect(track.id) {
        try {
            val home = withContext(Dispatchers.IO) { fetchRelated(track.id) }
            shelves = home.shelves
            error = home.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
    }

    if (collection != null) {
        val (id, kind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = id,
            kind = kind,
            signedIn = signedIn,
            onSelectTrack = onPlayQueue,
            onBack = { collection = null },
            onOpenCollection = { t, i, k -> collectionTitle = t; collection = i to k }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.ExpandMore, contentDescription = "Back to player")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Related", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${track.title} — ${track.artist}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val sh = shelves
        when {
            sh == null && error == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            sh.isNullOrEmpty() -> Text(
                "No related content for this song.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(sh) { _, shelf ->
                    Column {
                        if (shelf.title.isNotBlank()) {
                            Text(shelf.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (shelf.kind == "cards") {
                            shelf.cards.forEach { card ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        when (card.kind) {
                                            "song" -> {
                                                val item = TrackItem(card.id, card.title, card.subtitle, "", card.thumbUrl, "")
                                                onPlayQueue(item, listOf(item), 0)
                                            }
                                            else -> {
                                                collectionTitle = card.title
                                                collection = card.id to card.kind
                                            }
                                        }
                                    }
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AsyncThumb(card.thumbUrl, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(card.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (card.subtitle.isNotBlank()) {
                                                Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        } else {
                            val tracks = shelf.tracks.map { it.toItem() }
                            tracks.forEachIndexed { index, t ->
                                TrackRow(track = t, onClick = { onPlayQueue(t, tracks, index) })
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
