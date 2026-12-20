package com.ymport

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch

/** Queue page: now playing, upcoming tracks (tap to jump), clear upcoming,
 *  with Semua/Streaming/Offline filters like the reference. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueuePage(
    queue: List<TrackItem>,
    currentIndex: Int,
    isPlaying: Boolean,
    onClose: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onClearUpcoming: () -> Unit,
    onRemove: (Int) -> Unit = {},
    onMove: (Int, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("All") }
    var find by remember { mutableStateOf("") }
    val downloadedIds = remember(queue) {
        queue.map { it.id }.toSet().filter { Downloads.isDownloaded(context, it) }.toSet()
    }
    fun isOffline(t: TrackItem): Boolean = t.localUri != null || downloadedIds.contains(t.id)

    // Drag reorder (long-press the ≡ handle): the dragged row translates
    // over the others, and the move commits once on release via onMove.
    // Only with no filter/find active, so visible indexes map 1:1 to queue
    // indexes; the ↑/↓ buttons remain as the accessible fallback.
    val listState = rememberLazyListState()
    val dragScope = rememberCoroutineScope()
    var dragRealIndex by remember { mutableStateOf<Int?>(null) }
    var dragOrdinal by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragTargetReal by remember { mutableIntStateOf(-1) }

    fun dragTargetFor(offsetY: Float, upcomingNow: List<Int>): Int {
        val info = listState.layoutInfo.visibleItemsInfo
        val dragged = info.firstOrNull { it.key == "upcoming-$dragOrdinal" } ?: return dragRealIndex ?: -1
        val center = dragged.offset + dragged.size / 2 + offsetY
        val visibleUpcoming = info.filter { (it.key as? String)?.startsWith("upcoming-") == true }
        val nearest = visibleUpcoming.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - center) } ?: return dragRealIndex ?: -1
        val ordinal = (nearest.key as String).removePrefix("upcoming-").toIntOrNull() ?: return dragRealIndex ?: -1
        // Keys encode the position in `upcoming` at composition time; map via
        // the current upcoming list captured with that key (see itemsIndexed).
        return upcomingNow.getOrNull(ordinal) ?: dragRealIndex ?: -1
    }

    BackHandler { onClose() }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(40.dp).clickable { onClose() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                "Queue & Library",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Streaming", "Offline").forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) })
            }
        }
        AppTextField(
            value = find,
            onValueChange = { find = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Find in queue",
            leadingIcon = Icons.Default.Search
        )

        val current = queue.getOrNull(currentIndex)
        val upcoming = queue.indices.filter { it > currentIndex }
            .filter { idx ->
                val t = queue[idx]
                val matchesFind = find.isBlank() ||
                    t.title.contains(find, ignoreCase = true) || t.artist.contains(find, ignoreCase = true)
                matchesFind && when (filter) {
                    "Offline" -> isOffline(queue[idx])
                    "Streaming" -> !isOffline(queue[idx])
                    else -> true
                }
            }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (current != null) {
                item {
                    Text("Now Playing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncThumb(current.thumbUrl, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(current.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${current.artist} · " + (if (isOffline(current)) "Offline" else "Streaming") + if (current.album.isNotBlank()) " · ${current.album}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                if (isPlaying) Icons.Default.GraphicEq else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            if (upcoming.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Up Next in Queue", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearUpcoming) { Text("Clear") }
                    }
                }
                itemsIndexed(upcoming, key = { _, ordinal -> "upcoming-$ordinal" }) { ordinal, idx ->
                    val t = queue[idx]
                    val isDragging = dragRealIndex == idx
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                            .clickable { onPlayIndex(idx) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            val dragEnabled = filter == "All" && find.isBlank()
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .alpha(if (dragEnabled) 1f else 0.3f)
                                    .then(
                                        if (dragEnabled) Modifier.pointerInput(ordinal) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    dragRealIndex = idx
                                                    dragOrdinal = ordinal
                                                    dragTargetReal = idx
                                                    dragOffsetY = 0f
                                                },
                                                onDragEnd = {
                                                    val from = dragRealIndex
                                                    val to = dragTargetReal
                                                    dragRealIndex = null
                                                    dragOffsetY = 0f
                                                    if (from != null && to in queue.indices && from != to) {
                                                        onMove(from, to)
                                                    }
                                                },
                                                onDragCancel = {
                                                    dragRealIndex = null
                                                    dragOffsetY = 0f
                                                },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    dragOffsetY += amount.y
                                                    dragTargetReal = dragTargetFor(dragOffsetY, upcoming)
                                                    val info = listState.layoutInfo
                                                    val draggedInfo = info.visibleItemsInfo.firstOrNull { it.key == "upcoming-$ordinal" }
                                                    if (draggedInfo != null) {
                                                        val center = draggedInfo.offset + draggedInfo.size / 2 + dragOffsetY
                                                        val edge = 80.dp.toPx()
                                                        val delta = when {
                                                            center < info.viewportStartOffset + edge -> -12f
                                                            center > info.viewportEndOffset - edge -> 12f
                                                            else -> 0f
                                                        }
                                                        if (delta != 0f) {
                                                            dragScope.launch {
                                                                listState.scrollBy(delta)
                                                                dragOffsetY -= delta
                                                            }
                                                        }
                                                    }
                                                }
                                            )
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.DragHandle,
                                    contentDescription = "Drag to reorder",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AsyncThumb(t.thumbUrl, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${t.artist} · " + if (isOffline(t)) "Offline" else "Streaming",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (t.duration.isNotBlank()) {
                                Text(t.duration, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onMove(idx, idx - 1) }, enabled = idx > currentIndex + 1) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onMove(idx, idx + 1) }, enabled = idx < queue.lastIndex) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onRemove(idx) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove from queue", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else if (current != null) {
                item {
                    Text(
                        "No upcoming songs in the queue.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (queue.isEmpty()) {
                item {
                    Text("Queue is empty. Play a song from Home or Search.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
