package com.ymport

import android.content.Context
import android.widget.Toast
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreCard
import uniffi.ytm_core.addToPlaylist
import uniffi.ytm_core.createPlaylist
import uniffi.ytm_core.fetchLibrary
import uniffi.ytm_core.fetchPlaylistSuggestions
import uniffi.ytm_core.playlistsContaining

/** Share a song as a YouTube Music link, like the player's Share button. */
fun shareTrack(context: Context, track: TrackItem) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}\nhttps://music.youtube.com/watch?v=${track.id}")
    }
    context.startActivity(Intent.createChooser(intent, "Share"))
}


/** A radio-list dialog (sleep timer, playback speed, …). */
@Composable
fun <T> RadioChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onPick(value) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == value, onClick = { onPick(value) })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/**
 * Pick one of the account's playlists to add a song to (the desktop's
 * "Add to playlist" menu). Playlists already containing the song are marked;
 * duplicates the account already has there follow the desktop's skip rule
 * unless the user taps again.
 */
@Composable
fun AddToPlaylistDialog(trackId: String, onDismiss: () -> Unit, onResult: (String?) -> Unit) {
    val scope = rememberCoroutineScope()
    var playlists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var containing by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var newTitle by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val lib = withContext(Dispatchers.IO) { fetchLibrary() }
            if (lib.error.isNotBlank()) {
                error = lib.error
            } else {
                playlists = lib.playlists
                containing = withContext(Dispatchers.IO) { playlistsContaining(trackId) }.toSet()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load your playlists"
        }
        loading = false
    }

    fun addTo(card: CoreCard, forceAdd: Boolean) {
        scope.launch {
            val err = withContext(Dispatchers.IO) {
                addToPlaylist(card.id, listOf(trackId), if (forceAdd) "add" else "skip")
            }
            onResult(err.takeIf { it.isNotBlank() })
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to playlist") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                if (loading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                } else {
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(playlists) { card ->
                            val hasIt = containing.contains(card.id)
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { addTo(card, hasIt) }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncThumb(card.thumbUrl, Modifier.size(40.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(card.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                    if (hasIt) {
                                        Text("Already in this playlist — tap to add a copy", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (hasIt) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (playlists.isEmpty()) {
                        Text("No playlists yet — create one below.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "New playlist title"
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            enabled = !creating && newTitle.isNotBlank(),
                            onClick = {
                                creating = true
                                scope.launch {
                                    try {
                                        val made = withContext(Dispatchers.IO) { createPlaylist(newTitle.trim(), trackId) }
                                        creating = false
                                        onResult(made.error.takeIf { it.isNotBlank() })
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        creating = false
                                        onResult(e.message ?: "Couldn't create the playlist")
                                    }
                                }
                            }
                        ) { Text("Create") }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/** Title/description/privacy editor for an owned playlist. */
@Composable
fun EditPlaylistDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, privacy: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf("") }
    var privacy by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                AppTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Title"
                )
                AppTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Description",
                    singleLine = false,
                    minLines = 2
                )
                Text("Privacy", style = MaterialTheme.typography.labelLarge)
                listOf("" to "Unchanged", "public" to "Public", "private" to "Private").forEach { (value, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { privacy = value }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = privacy == value, onClick = { privacy = value })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onSave(title.trim(), description, privacy) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/** Name a new playlist (Library › New playlist). */
@Composable
fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New playlist") },
        text = {
            AppTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Playlist title"
            )
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onCreate(title.trim()) }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/** The desktop's "Suggested songs" for an own playlist: tap to add. */
@Composable
fun PlaylistSuggestionsDialog(playlistId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var token by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun load(refresh: Boolean) {
        loading = true
        scope.launch {
            try {
                val page = withContext(Dispatchers.IO) {
                    fetchPlaylistSuggestions(playlistId, token, refresh)
                }
                val fresh = page.tracks.map { it.toItem() }
                tracks = if (refresh) (tracks + fresh).distinctBy { it.id } else fresh
                token = page.continuation
                error = page.error.takeIf { it.isNotBlank() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load suggestions"
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suggested songs") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                if (loading && tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (error != null && tracks.isEmpty()) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                } else {
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(tracks) { track ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (!adding.contains(track.id)) {
                                        adding = adding + track.id
                                        scope.launch {
                                            val err = withContext(Dispatchers.IO) {
                                                addToPlaylist(playlistId, listOf(track.id), "skip")
                                            }
                                            adding = adding - track.id
                                            Toast.makeText(
                                                context,
                                                if (err.isBlank()) "Added “${track.title}”" else err,
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncThumb(track.thumbUrl, Modifier.size(44.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (adding.contains(track.id)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(Icons.Default.Add, contentDescription = "Add to playlist")
                                }
                            }
                        }
                    }
                    if (tracks.isEmpty()) {
                        Text("No suggestions right now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (token.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            enabled = !loading,
                            onClick = { load(true) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (loading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("More suggestions")
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
