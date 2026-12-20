package com.ymport

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List as ListIcon
import androidx.compose.material.icons.filled.*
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ytm_core.transferAccount
import uniffi.ytm_core.transferCancel
import uniffi.ytm_core.transferDecide
import uniffi.ytm_core.transferFinishReview
import uniffi.ytm_core.transferLookup
import uniffi.ytm_core.transferLookupStatus
import uniffi.ytm_core.transferResumable
import uniffi.ytm_core.transferSetCookie
import uniffi.ytm_core.transferSetPaused
import uniffi.ytm_core.transferStart
import uniffi.ytm_core.transferStatus

/** "m:ss" -> seconds, for building a desktop `model::Track` for the jam room. */
private fun jamDurationSecs(duration: String): Long {
    val parts = duration.split(":")
    return if (parts.size == 2) {
        (parts[0].toLongOrNull() ?: 0) * 60 + (parts[1].toLongOrNull() ?: 0)
    } else 0L
}

/** A track as the desktop's `model::Track` JSON (all fields, for `jam::Cmd`). */
fun trackItemToJson(t: TrackItem): JSONObject {
    val artists = JSONArray()
    if (t.artist.isNotBlank()) {
        artists.put(
            JSONObject().put("name", t.artist)
                .put("id", if (t.artistId.isNotBlank()) t.artistId else JSONObject.NULL)
        )
    }
    val thumbs = JSONArray()
    if (t.thumbUrl.isNotBlank()) {
        thumbs.put(JSONObject().put("url", t.thumbUrl).put("width", 226).put("height", 226))
    }
    val secs = jamDurationSecs(t.duration)
    return JSONObject()
        .put("id", t.id)
        .put("title", t.title)
        .put("artists", artists)
        .put("album", if (t.album.isNotBlank()) JSONObject().put("name", t.album).put("id", if (t.albumId.isNotBlank()) t.albumId else JSONObject.NULL) else JSONObject.NULL)
        .put("duration", if (secs > 0) secs else JSONObject.NULL)
        .put("thumbs", thumbs)
        .put("track_nr", JSONObject.NULL)
        .put("plays", JSONObject.NULL)
        .put("music_video", false)
        .put("video", false)
        .put("explicit", t.explicit)
        .put("stands_for", JSONObject.NULL)
}

/** A desktop `model::Track` JSON back to a row. */
fun trackItemFromJson(o: JSONObject): TrackItem {
    val artists = o.optJSONArray("artists") ?: JSONArray()
    val names = mutableListOf<String>()
    var firstArtistId = ""
    for (i in 0 until artists.length()) {
        val a = artists.optJSONObject(i) ?: continue
        val name = a.optString("name")
        if (name.isNotBlank()) names.add(name)
        if (firstArtistId.isBlank() && a.has("id") && !a.isNull("id")) firstArtistId = a.optString("id")
    }
    val album = o.optJSONObject("album")
    val thumbs = o.optJSONArray("thumbs") ?: JSONArray()
    val thumb = if (thumbs.length() > 0) thumbs.optJSONObject(0)?.optString("url").orEmpty() else ""
    val secs = if (o.has("duration") && !o.isNull("duration")) o.optLong("duration") else 0L
    return TrackItem(
        id = o.optString("id"),
        title = o.optString("title"),
        artist = names.joinToString(", "),
        duration = if (secs > 0) "%d:%02d".format(secs / 60, secs % 60) else "",
        thumbUrl = thumb,
        album = album?.optString("name").orEmpty(),
        artistId = firstArtistId,
        albumId = if (album != null && album.has("id") && !album.isNull("id")) album.optString("id") else "",
        explicit = o.optBoolean("explicit", false)
    )
}

/**
 * Listen Together screen. Session state lives in `YtmPortApp` (polling,
 * host state publishing, guest following); this is only the controls.
 */
@Composable
fun JamScreen(
    snapshotJson: String,
    roomCode: String = "",
    initialName: String,
    currentTrack: TrackItem?,
    onCreate: (String) -> Unit,
    onJoin: (String, String) -> Unit,
    onLeave: () -> Unit,
    onRequest: (String) -> Unit,
    onSetControl: (Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initialName) }
    var joinCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val snapshot = remember(snapshotJson) {
        try { JSONObject(snapshotJson.ifBlank { "{}" }) } catch (e: Exception) { JSONObject() }
    }
    val connected = snapshot.optBoolean("connected", false)
    val closed = snapshot.optString("closed")
    val notice = snapshot.optString("notice")
    val you = snapshot.optString("you")
    val host = snapshot.optString("host")
    val isHost = snapshot.optBoolean("isHost", false)
    val control = snapshot.optBoolean("control", false)
    val queueAllowed = snapshot.optBoolean("queueAllowed", true)
    val members = remember(snapshotJson) {
        val arr = snapshot.optJSONArray("members") ?: JSONArray()
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name")?.takeIf { n -> n.isNotBlank() } }
    }
    val state = snapshot.optJSONObject("state")

    var ctrlOn by remember(you) { mutableStateOf(control) }
    var queueOn by remember(you) { mutableStateOf(queueAllowed) }
    LaunchedEffect(snapshotJson) {
        if (connected && you.isNotBlank()) {
            // Adopt the room's own settings when first seen, not on every poll.
            if (ctrlOn == false && control) ctrlOn = true
            if (!queueOn && queueAllowed) queueOn = true
        }
        if (closed.isNotBlank()) error = closed
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Start a room or join one with a code. Everyone hears the same song at the same moment; the host's app is in charge.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (!connected) {
            SectionHeader("Start a room")
            AppTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Your name in the room",
                leadingIcon = Icons.Default.Person
            )
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    error = null
                    onCreate(name.trim().ifBlank { "Guest" })
                }
            ) { Text("Start a room") }
            SectionHeader("Join a room")
            AppTextField(
                value = joinCode,
                onValueChange = { joinCode = it.uppercase() },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Room code (e.g. ABC234)",
                leadingIcon = Icons.Default.VpnKey
            )
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = joinCode.trim().length >= 6,
                onClick = {
                    error = null
                    onJoin(joinCode.trim(), name.trim().ifBlank { "Guest" })
                }
            ) { Text("Join room") }
        } else {
            val code = roomCode
            AppCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (code.isNotBlank()) {
                        Text(code, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "You: ${you.ifBlank { "…" }}" + if (host.isNotBlank()) " · Host: $host" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (notice.isNotBlank()) {
                        Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val link = "https://grapedjuice.github.io/ytm-rs/jam/?c=$code"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Listen together with me: $link")
                        }
                        context.startActivity(Intent.createChooser(intent, "Share room"))
                    }
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share room", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = onLeave
                ) { Text(if (isHost) "End room" else "Leave", maxLines = 1, softWrap = false) }
            }
            if (members.isNotEmpty()) {
                SectionHeader("In the room")
                AppCard {
                    members.forEachIndexed { index, member ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                member,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (member == host) {
                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(
                                        "Host",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (isHost) {
                SectionHeader("Guest permissions")
                AppCard {
                    SettingsToggleRow("Control playback", "Guests can play, pause, skip and seek", ctrlOn) { on ->
                        ctrlOn = on
                        onSetControl(on, queueOn)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsToggleRow("Add songs", "Guests can add songs to the queue", queueOn) { on ->
                        queueOn = on
                        onSetControl(ctrlOn, on)
                    }
                }
                Text(
                    "Guests' requests are applied automatically as they arrive.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                SectionHeader("Room controls")
                if (!queueAllowed) {
                    Text("The host isn't letting guests add songs right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val playing = currentTrack
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = playing != null && queueAllowed,
                        onClick = {
                            scope.launch {
                                val err = withContext(Dispatchers.IO) {
                                    uniffi.ytm_core.jamRequest(
                                        JSONObject().put("k", "add").put("track", playing?.let { trackItemToJson(it) } ?: JSONObject()).toString()
                                    )
                                }
                                if (err.isNotBlank()) Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                            }
                        }
                    ) { Text("Add this song", maxLines = 1, softWrap = false) }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = playing != null && queueAllowed,
                        onClick = {
                            scope.launch {
                                val err = withContext(Dispatchers.IO) {
                                    uniffi.ytm_core.jamRequest(
                                        JSONObject().put("k", "next").put("track", playing?.let { trackItemToJson(it) } ?: JSONObject()).put("now", state?.optBoolean("playNow", false) ?: false).toString()
                                    )
                                }
                                if (err.isNotBlank()) Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                            }
                        }
                    ) { Text("Play this song next", maxLines = 1, softWrap = false) }
                }
                if (control) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = { onRequest(JSONObject().put("k", "toggle").toString()) }) { Text("Play/Pause", maxLines = 1, softWrap = false) }
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = { onRequest(JSONObject().put("k", "skip").toString()) }) { Text("Skip", maxLines = 1, softWrap = false) }
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = { onRequest(JSONObject().put("k", "prev").toString()) }) { Text("Previous", maxLines = 1, softWrap = false) }
                    }
                } else {
                    Text("The host controls playback.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state != null) {
                val queue = state.optJSONArray("queue") ?: JSONArray()
                val index = state.optInt("index")
                val nowTrack = if (queue.length() > 0 && index in 0 until queue.length()) queue.optJSONObject(index) else null
                SectionHeader("Now playing")
                AppCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (nowTrack != null) {
                            Text(
                                "${nowTrack.optString("title")} — ${nowTrack.optJSONArray("artists")?.optJSONObject(0)?.optString("name").orEmpty()}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text("${queue.length()} songs in the room queue", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Settings › Connections › Transfer from Spotify (engine polls by JSON). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransferSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var spdc by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<JSONObject?>(null) }
    var link by remember { mutableStateOf("") }
    var lookup by remember { mutableStateOf<JSONObject?>(null) }
    var looking by remember { mutableStateOf(false) }
    var sourceKind by remember { mutableStateOf("playlist") }
    var destKind by remember { mutableStateOf("playlist") }
    var destName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<JSONObject?>(null) }
    var resumable by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refreshAccount() {
        scope.launch {
            try {
                account = JSONObject(withContext(Dispatchers.IO) { transferAccount() })
            } catch (e: Exception) { }
        }
    }

    // "Sign in to Spotify": the same WebView window as Google sign-in; it
    // comes back with the sp_dc cookie value.
    val spotifySignInLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val value = if (res.resultCode == android.app.Activity.RESULT_OK) {
            res.data?.getStringExtra(GoogleSignInActivity.EXTRA_COOKIE)
        } else null
        if (!value.isNullOrBlank()) {
            scope.launch {
                withContext(Dispatchers.IO) { transferSetCookie(value.trim()) }
                message = "Saved — checking the account…"
                refreshAccount()
            }
        } else {
            message = "Spotify sign-in cancelled"
        }
    }

    LaunchedEffect(Unit) {
        refreshAccount()
        try {
            resumable = JSONObject(withContext(Dispatchers.IO) { transferResumable() })
            status = JSONObject(withContext(Dispatchers.IO) { transferStatus() })
        } catch (e: Exception) { }
    }

    // Poll progress while a transfer runs (or while its lookup is pending).
    val running = status?.optBoolean("running", false) ?: false
    LaunchedEffect(running, looking) {
        while (running || looking) {
            delay(1500)
            try {
                status = JSONObject(withContext(Dispatchers.IO) { transferStatus() })
                if (looking) {
                    lookup = JSONObject(withContext(Dispatchers.IO) { transferLookupStatus() })
                    if (lookup?.optBoolean("pending", true) == false) looking = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { }
        }
    }

    val accountState = account?.optString("state").orEmpty()
    val phase = status?.optString("phase").orEmpty()
    val doubts = status?.optJSONArray("doubts") ?: JSONArray()

    AppCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Transfer from Spotify", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "Copy a Spotify playlist or Liked Songs to YouTube Music. Pasted public playlist links work without a Spotify sign-in; Liked Songs needs one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (accountState) {
                "signedin" -> Text("Spotify: ${account?.optString("name").orEmpty()}", style = MaterialTheme.typography.bodyMedium)
                "signedout" -> Text("Spotify: not signed in (public links still work)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                "failed" -> Text("Spotify: ${account?.optString("error").orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                "loading" -> Text("Spotify: loading…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Text("Spotify: unknown", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppTextField(
                value = spdc,
                onValueChange = { spdc = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "sp_dc cookie (optional)",
                leadingIcon = Icons.Default.VpnKey
            )
            // FlowRow, not Row: three labelled buttons don't fit a narrow
            // screen, and a Row squeezes the last one into a tall vertical
            // strip instead of wrapping it whole to the next line.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = {
                    spotifySignInLauncher.launch(
                        GoogleSignInActivity.intent(context, WebSignInSite.Spotify)
                    )
                }) { Text("Sign in to Spotify", maxLines = 1, softWrap = false) }
                OutlinedButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { transferSetCookie(spdc.trim()) }
                        spdc = ""
                        message = "Saved — checking the account…"
                        repeat(4) {
                            delay(1200)
                            refreshAccount()
                            if (account?.optString("state") == "signedin") return@repeat
                        }
                    }
                }) { Text("Save cookie", maxLines = 1, softWrap = false) }
                OutlinedButton(onClick = { refreshAccount() }) { Text("Refresh", maxLines = 1, softWrap = false) }
            }
            // Spotify library (signed in): tap one to use it as the source.
            val library = account?.optJSONArray("library")
            if (library != null && library.length() > 0) {
                SectionHeader("Your Spotify playlists")
                for (i in 0 until library.length()) {
                    val entry = library.optJSONObject(i) ?: continue
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            val source = entry.optString("source")
                            if (source == "liked") {
                                sourceKind = "liked"
                                link = ""
                            } else {
                                sourceKind = "playlist"
                                link = source.removePrefix("playlist:")
                            }
                            destName = entry.optString("name")
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.optString("name"), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                entry.optString("count").takeIf { it.isNotBlank() && it != "null" }?.let { "$it songs" }.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("Use", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            // Source
            SectionHeader("From")
            listOf("playlist" to "A Spotify playlist link", "liked" to "My Spotify Liked Songs").forEach { (value, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { sourceKind = value }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = sourceKind == value, onClick = { sourceKind = value })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (sourceKind == "playlist") {
                AppTextField(
                    value = link,
                    onValueChange = { link = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "open.spotify.com/playlist/… or spotify:playlist:…",
                    leadingIcon = Icons.Default.Link
                )
                OutlinedButton(
                    enabled = !looking && link.isNotBlank(),
                    onClick = {
                        looking = true
                        lookup = null
                        scope.launch {
                            withContext(Dispatchers.IO) { transferLookup(link.trim()) }
                        }
                    }
                ) { Text(if (looking) "Looking up…" else "Look up playlist") }
                lookup?.let { found ->
                    when {
                        found.has("error") -> Text(found.optString("error"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        found.has("name") -> {
                            Text("Found: ${found.optString("name")} (${found.optInt("count")} songs)", style = MaterialTheme.typography.bodyMedium)
                            if (destName.isBlank()) destName = found.optString("name")
                        }
                    }
                }
            }
            // Destination
            SectionHeader("To")
            listOf("playlist" to "A new private YouTube playlist", "liked" to "YouTube Liked Songs").forEach { (value, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { destKind = value }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = destKind == value, onClick = { destKind = value })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (destKind == "playlist") {
                AppTextField(
                    value = destName,
                    onValueChange = { destName = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "New playlist name",
                    leadingIcon = Icons.Default.MusicNote
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !busy && !running && (sourceKind == "liked" || link.isNotBlank()) && (destKind == "liked" || destName.isNotBlank()),
                    onClick = {
                        busy = true
                        message = null
                        scope.launch {
                            val err = withContext(Dispatchers.IO) {
                                transferStart(sourceKind, link.trim(), destKind, destName.trim(), false)
                            }
                            busy = false
                            message = err.takeIf { it.isNotBlank() } ?: "Transfer started"
                            try { status = JSONObject(withContext(Dispatchers.IO) { transferStatus() }) } catch (e: Exception) { }
                        }
                    }
                ) { Text("Start transfer") }
                if (resumable?.optBoolean("present", false) == true && !running) {
                    OutlinedButton(onClick = {
                        busy = true
                        scope.launch {
                            val r = resumable!!
                            val srcKey = r.optString("sourceKey")
                            val destRaw = r.optString("dest")
                            val (kind, value) = if (srcKey == "liked") "liked" to "" else "playlist" to srcKey
                            val (dKind, dValue) = if (destRaw == "liked") "liked" to "" else "playlist" to destRaw.removePrefix("playlist:")
                            val err = withContext(Dispatchers.IO) { transferStart(kind, value, dKind, dValue, true) }
                            busy = false
                            message = err.takeIf { it.isNotBlank() } ?: "Transfer resumed"
                            try { status = JSONObject(withContext(Dispatchers.IO) { transferStatus() }) } catch (e: Exception) { }
                        }
                    }) { Text("Resume (${resumable?.optString("name").orEmpty()})") }
                }
            }
            if (resumable?.optBoolean("present", false) == true && !running) {
                Text(
                    "A stopped transfer can be picked up: ${resumable?.optInt("searched")} of ${resumable?.optInt("total")} songs matched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (message != null) {
                Text(message!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Progress + review
            if (status != null && (running || phase == "done" || phase == "failed" || phase == "review")) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    "Phase: $phase" + if (status!!.has("name") && status!!.optString("name").isNotBlank()) " — ${status!!.optString("name")}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                val read = status!!.optJSONArray("read")
                if (read != null && read.length() == 2) {
                    Text("Read ${read.optInt(0)}/${read.optInt(1)} Spotify songs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "Matched ${status!!.optInt("searched")}/${status!!.optInt("tracks")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val saving = status!!.optJSONArray("saving")
                if (saving != null && saving.length() == 2 && saving.optInt(1) > 0) {
                    Text("Saving ${saving.optInt(0)}/${saving.optInt(1)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (status!!.optString("error").isNotBlank()) {
                    Text(status!!.optString("error"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                val summary = status!!.optJSONObject("summary")
                if (summary != null && !summary.equals(JSONObject.NULL)) {
                    Text(
                        "Done: ${summary.optInt("added")} added" +
                            if (summary.optInt("duplicates") > 0) ", ${summary.optInt("duplicates")} duplicates" else "" +
                            if (summary.optInt("already") > 0) ", ${summary.optInt("already")} already liked" else "",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (running) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            scope.launch { withContext(Dispatchers.IO) { transferSetPaused(status?.optBoolean("paused", false) != true) } }
                        }) { Text(if (status?.optBoolean("paused", false) == true) "Resume" else "Pause") }
                        OutlinedButton(onClick = {
                            scope.launch { withContext(Dispatchers.IO) { transferCancel() } ; status = JSONObject(withContext(Dispatchers.IO) { transferStatus() }) }
                        }) { Text("Cancel") }
                    }
                }
                if (phase == "review" && doubts.length() > 0) {
                    SectionHeader("Review uncertain matches")
                    for (di in 0 until doubts.length()) {
                        val doubt = doubts.optJSONObject(di) ?: continue
                        val decided = doubt.optString("decision").let { it.isNotBlank() && it != "None" }
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "${doubt.optString("spotifyTitle")} — ${doubt.optString("spotifyArtists")}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (doubt.optBoolean("loading")) {
                                Text("Searching alternatives…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            val candidates = doubt.optJSONArray("candidates") ?: JSONArray()
                            for (ci in 0 until candidates.length()) {
                                val c = candidates.optJSONObject(ci) ?: continue
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${c.optString("title")} — ${c.optString("artist")}" + if (c.optBoolean("isVideo")) " (video)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TextButton(
                                        enabled = !running || phase == "review",
                                        onClick = {
                                            val pos = doubt.optLong("position")
                                            scope.launch { withContext(Dispatchers.IO) { transferDecide(pos, "pick", ci.toLong()) } }
                                        }
                                    ) { Text("Use this") }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    enabled = !decided,
                                    onClick = {
                                        val pos = doubt.optLong("position")
                                        scope.launch { withContext(Dispatchers.IO) { transferDecide(pos, "keep", 0) } }
                                    }
                                ) { Text("Keep first match") }
                                TextButton(
                                    enabled = !decided,
                                    onClick = {
                                        val pos = doubt.optLong("position")
                                        scope.launch { withContext(Dispatchers.IO) { transferDecide(pos, "skip", 0) } }
                                    }
                                ) { Text("Skip song") }
                                if (decided) Text("Decided: ${doubt.optString("decision")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { transferFinishReview() }
                                status = JSONObject(withContext(Dispatchers.IO) { transferStatus() })
                            }
                        }
                    ) { Text("Finish review and save") }
                }
            }
        }
    }
}
