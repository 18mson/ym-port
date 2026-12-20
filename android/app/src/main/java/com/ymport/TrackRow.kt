package com.ymport

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.setSpeedDial
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: TrackItem,
    onClick: () -> Unit,
    onOpenCollection: ((String, String, String) -> Unit)? = null,
    onDeleteUpload: ((TrackItem) -> Unit)? = null,
    showDragHandle: Boolean = false,
    dragHandleModifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showMenu by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showDeleteUpload by remember { mutableStateOf(false) }
    var pinned by remember(track.id) { mutableStateOf(SpeedDialPins.isPinned(context, "song", track.id)) }
    if (showDeleteUpload) {
        AlertDialog(
            onDismissRequest = { showDeleteUpload = false },
            title = { Text("Delete upload?") },
            text = { Text("“${track.title}” will be deleted from your uploads. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteUpload = false
                    onDeleteUpload?.invoke(track)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteUpload = false }) { Text("Cancel") } }
        )
    }
    if (showAddToPlaylist) {
        AddToPlaylistDialog(
            trackId = track.id,
            onDismiss = { showAddToPlaylist = false },
            onResult = { err ->
                showAddToPlaylist = false
                if (err != null) {
                    android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_LONG).show()
                } else {
                    android.widget.Toast.makeText(context, "Added to playlist", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
    val isHidden = HiddenTracks.idsState.value.contains(track.id)
    val ratingsDim = remember(context) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .getBoolean("ratings_dim_disliked", false)
    }
    val isDimmed = isHidden || (ratingsDim && RatingsCache.ratingsState.value[track.id] == "dislike")
    Box {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
                .alpha(if (isDimmed) 0.45f else 1f)
                .combinedClickable(onClick = onClick, onLongClick = { showMenu = true })
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDragHandle) {
                    Box(
                        modifier = Modifier.size(48.dp).then(dragHandleModifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AsyncThumb(track.thumbUrl, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (track.explicit) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Text(
                            "E",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                if (track.duration.isNotBlank()) {
                    Text(
                        text = track.duration,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text("Add to playlist") },
                onClick = {
                    showMenu = false
                    showAddToPlaylist = true
                }
            )
            DropdownMenuItem(
                text = { Text("Share") },
                onClick = {
                    showMenu = false
                    shareTrack(context, track)
                }
            )
            DropdownMenuItem(
                text = { Text(if (isHidden) "Unhide this song" else "Hide this song") },
                onClick = {
                    showMenu = false
                    HiddenTracks.setHidden(track.id, !isHidden)
                }
            )
            DropdownMenuItem(
                text = { Text(if (pinned) "Unpin from Speed dial" else "Pin to Speed dial") },
                onClick = {
                    showMenu = false
                    pinned = SpeedDialPins.toggle(context, SpeedDialPin("song", track.id, track.title, track.thumbUrl))
                    scope.launch {
                        try { withContext(Dispatchers.IO) { setSpeedDial("song", track.id, pinned) } } catch (e: Exception) { AppLog.swallowed("speed-dial-sync", e) }
                    }
                }
            )
            if (onDeleteUpload != null && track.uploadEntity.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("Delete upload", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        showMenu = false
                        showDeleteUpload = true
                    }
                )
            }
            if (onOpenCollection != null && track.artistId.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("View artist") },
                    onClick = {
                        showMenu = false
                        onOpenCollection(track.artist, track.artistId, "artist")
                    }
                )
            }
            if (onOpenCollection != null && track.albumId.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text("View album") },
                    onClick = {
                        showMenu = false
                        onOpenCollection(track.album, track.albumId, "album")
                    }
                )
            }
        }
    }
}
