package com.ymport

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreComment
import uniffi.ytm_core.fetchComments
import uniffi.ytm_core.fetchCommentsMore
import uniffi.ytm_core.performCommentAction
import androidx.compose.ui.draw.alpha

/** Song comments (first page + paging, like/unlike when signed in), as parsed in the Rust core. */
@Composable
fun CommentsPage(track: TrackItem, signedIn: Boolean = false, onClose: () -> Unit) {
    var items by remember(track.id) { mutableStateOf<List<CoreComment>?>(null) }
    var continuation by remember(track.id) { mutableStateOf("") }
    var error by remember(track.id) { mutableStateOf<String?>(null) }
    var loadingMore by remember(track.id) { mutableStateOf(false) }
    // Like state confirmed this session, keyed by comment id (the page's own
    // liked flag is stale after a toggle).
    var likedOverrides by remember(track.id) { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var likeBusy by remember(track.id) { mutableStateOf<Set<String>>(emptySet()) }
    var likeError by remember(track.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    BackHandler { onClose() }

    LaunchedEffect(track.id) {
        try {
            val page = withContext(Dispatchers.IO) { fetchComments(track.id) }
            items = page.items
            continuation = page.continuation
            error = page.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
            items = emptyList()
        }
    }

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
            Column(modifier = Modifier.weight(1f)) {
                Text("Comments", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(track.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val list = items
        when {
            list == null && error == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null && list.isNullOrEmpty() -> Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            list.isNullOrEmpty() -> Text("No comments for this song.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list) { c ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(c.author, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (c.timeText.isNotBlank()) {
                                    Text(c.timeText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(c.text, style = MaterialTheme.typography.bodyMedium)
                            val liked = likedOverrides[c.id] ?: c.liked
                            val action = if (liked) c.unlikeAction else c.likeAction
                            val canLike = signedIn && action.isNotBlank()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    enabled = canLike && !likeBusy.contains(c.id),
                                    onClick = {
                                        if (c.id.isBlank()) return@IconButton
                                        likeBusy = likeBusy + c.id
                                        likeError = null
                                        scope.launch {
                                            try {
                                                val err = withContext(Dispatchers.IO) { performCommentAction(action) }
                                                if (err.isBlank()) {
                                                    likedOverrides = likedOverrides + (c.id to !liked)
                                                } else {
                                                    likeError = err
                                                }
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                likeError = e.message ?: "Couldn't update the like"
                                            }
                                            likeBusy = likeBusy - c.id
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    if (likeBusy.contains(c.id)) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                                    } else {
                                        Icon(
                                            if (liked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                                            contentDescription = if (liked) "Unlike comment" else "Like comment",
                                            modifier = Modifier.size(16.dp),
                                            tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (c.likes.isNotBlank() && c.likes != "0") {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(c.likes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!signedIn) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sign in to like", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                if (continuation.isNotBlank()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(
                                enabled = !loadingMore,
                                onClick = {
                                    loadingMore = true
                                    scope.launch {
                                        try {
                                            val more = withContext(Dispatchers.IO) { fetchCommentsMore(continuation) }
                                            items = (list + more.items).distinctBy { it.id }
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
                                Text("Load more comments")
                            }
                        }
                    }
                }
            }
        }
    }
}
