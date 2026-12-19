package com.ymport

import android.content.Context
import android.widget.Toast
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.VpnKey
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
import uniffi.ytm_core.accountStatus
import uniffi.ytm_core.addToPlaylist
import uniffi.ytm_core.contentCountries
import uniffi.ytm_core.contentLanguages
import uniffi.ytm_core.contentLocale
import uniffi.ytm_core.createPlaylist
import uniffi.ytm_core.editPlaylist
import uniffi.ytm_core.fetchChannels
import uniffi.ytm_core.fetchLibrary
import uniffi.ytm_core.fetchPlaylistSuggestions
import uniffi.ytm_core.listenbrainzConnect
import uniffi.ytm_core.listenbrainzDisconnect
import uniffi.ytm_core.listenbrainzStatus
import uniffi.ytm_core.playlistsContaining
import uniffi.ytm_core.proxySetting
import uniffi.ytm_core.setContentLocale
import uniffi.ytm_core.setProxy
import uniffi.ytm_core.switchChannel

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

/** One labelled switch row inside a settings card. */
@Composable
fun SettingsToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun EqualizerSettingsSection() {
    val context = LocalContext.current
    var preset by remember {
        mutableStateOf(
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("eq_preset", "Off") ?: "Off"
        )
    }
    // Per-band custom gains (millibels), seeded from the saved ones or the
    // device's current levels.
    var customBands by remember { mutableStateOf(AudioFx.bands()) }
    var customGains by remember {
        mutableStateOf(
            AudioFx.savedCustomGains(context).toList().ifEmpty {
                customBands.map { it.levelMb }.ifEmpty { List(5) { 0 } }
            }
        )
    }
    val eqRange = remember { AudioFx.rangeMb() ?: (-1500..1500) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                "The device's own equalizer (number of bands varies by phone).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            EQ_PRESETS.forEach { name ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        preset = name
                        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("eq_preset", name).apply()
                        AudioFx.applyPreset(name)
                    }.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = preset == name, onClick = {
                        preset = name
                        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("eq_preset", name).apply()
                        AudioFx.applyPreset(name)
                    })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(name, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (preset == "Custom") {
                if (customBands.isEmpty()) {
                    Text(
                        "Play a song once, then come back — the device equalizer appears with the player.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                customBands.forEachIndexed { index, band ->
                    val gain = customGains.getOrElse(index) { 0 }
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (band.freqHz >= 1000) "${band.freqHz / 1000} kHz"
                                else if (band.freqHz > 0) "${band.freqHz} Hz"
                                else "Band ${index + 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${gain / 100.0} dB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Slider(
                            value = gain.toFloat(),
                            onValueChange = { value ->
                                val snapped = (kotlin.math.round(value / 100f) * 100).toInt()
                                customGains = customGains.mapIndexed { i, g -> if (i == index) snapped else g }
                                AudioFx.applyCustomGains(customGains.toIntArray())
                                context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                    .edit()
                                    .putString("eq_preset", "Custom")
                                    .putString("eq_gains", customGains.joinToString(","))
                                    .apply()
                            },
                            valueRange = eqRange.first.toFloat()..eqRange.last.toFloat()
                        )
                    }
                }
            }
        }
    }
}

/** Checks the project's GitHub releases for a newer build than this one. */
@Composable
fun UpdateCheckSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var releaseUrl by remember { mutableStateOf<String?>(null) }
    var releaseName by remember { mutableStateOf<String?>(null) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Updates", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "Compares this build against the latest GitHub release of ym-port.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = !checking,
                    onClick = {
                        checking = true
                        status = null
                        releaseUrl = null
                        scope.launch {
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    val current = try {
                                        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
                                    } catch (e: Exception) {
                                        ""
                                    }
                                    val conn = (java.net.URL("https://api.github.com/repos/18mson/ym-port/releases/latest")
                                        .openConnection() as java.net.HttpURLConnection).apply {
                                        requestMethod = "GET"
                                        setRequestProperty("User-Agent", "ym-port")
                                        connectTimeout = 15_000
                                        readTimeout = 20_000
                                    }
                                    val code = conn.responseCode
                                    if (code == 404) {
                                        "none" to current
                                    } else if (code in 200..299) {
                                        val json = org.json.JSONObject(conn.inputStream.bufferedReader().readText())
                                        val tag = json.optString("tag_name").trimStart('v')
                                        tag to current
                                    } else {
                                        throw IllegalStateException("GitHub answered HTTP $code")
                                    }
                                }
                                val latest = result.first
                                val current = result.second
                                if (latest.isBlank() || latest == "none") {
                                    status = "No releases published yet"
                                } else if (latest == current) {
                                    status = "You're on the latest version ($current)"
                                } else {
                                    status = "Version $latest is available (you have $current)"
                                    releaseUrl = "https://github.com/18mson/ym-port/releases/latest"
                                    releaseName = "v$latest"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                status = e.message ?: "Couldn't check for updates"
                            }
                            checking = false
                        }
                    }
                ) {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Check for updates")
                }
                if (releaseUrl != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(releaseUrl))
                        context.startActivity(intent)
                    }) { Text("Open ${releaseName ?: "release" }") }
                }
            }
            if (status != null) {
                Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ProxySettingsSection() {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("system") }
    var url by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val saved = withContext(Dispatchers.IO) { proxySetting() }
            when {
                saved == "off" -> mode = "off"
                saved.startsWith("custom:") -> {
                    mode = "custom"
                    url = saved.removePrefix("custom:")
                }
                else -> mode = "system"
            }
        } catch (e: Exception) { }
        loaded = true
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Proxy", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "HTTP, HTTPS or SOCKS5, for when YouTube is blocked on your network. Applies at once.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf("system" to "System default", "off" to "No proxy", "custom" to "Custom address").forEach { (value, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { mode = value }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = mode == value, onClick = { mode = value })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (mode == "custom") {
                AppTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "http://127.0.0.1:8080 or socks5://user:pass@host:1080",
                    leadingIcon = Icons.Default.Link
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = loaded && (mode != "custom" || url.isNotBlank()),
                    onClick = {
                        status = null
                        scope.launch {
                            try {
                                val err = withContext(Dispatchers.IO) { setProxy(mode, url.trim()) }
                                status = if (err.isBlank()) "Saved — applies at once" else err
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                status = e.message ?: "Couldn't save the proxy"
                            }
                        }
                    }
                ) { Text("Save proxy") }
                if (status != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentLanguageSection() {
    val scope = rememberCoroutineScope()
    var languages by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var countries by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var hl by remember { mutableStateOf("en") }
    var gl by remember { mutableStateOf("US") }
    var expandedLang by remember { mutableStateOf(false) }
    var expandedCountry by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val now = withContext(Dispatchers.IO) { contentLocale() }
            val parts = now.split("\n")
            if (parts.isNotEmpty()) hl = parts[0]
            if (parts.size > 1) gl = parts[1]
            languages = withContext(Dispatchers.IO) { contentLanguages() }.mapNotNull {
                val i = it.indexOf('|')
                if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
            }
            countries = withContext(Dispatchers.IO) { contentCountries() }.mapNotNull {
                val i = it.indexOf('|')
                if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
            }
        } catch (e: Exception) { }
    }

    fun apply(newHl: String, newGl: String) {
        hl = newHl
        gl = newGl
        status = null
        scope.launch {
            try {
                val err = withContext(Dispatchers.IO) { setContentLocale(newHl, newGl) }
                status = err.takeIf { it.isNotBlank() } ?: "Saved — new lists will come in this language/country"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = e.message ?: "Couldn't save"
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Song language & country", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "The language song titles, shelves and charts come in (not the app's own menus).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ExposedDropdownMenuBox(expanded = expandedLang, onExpandedChange = { expandedLang = it }) {
                AppTextField(
                    value = languages.firstOrNull { it.first == hl }?.second ?: hl,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedLang) }
                )
                ExposedDropdownMenu(expanded = expandedLang, onDismissRequest = { expandedLang = false }) {
                    languages.forEach { (code, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                expandedLang = false
                                apply(code, gl)
                            }
                        )
                    }
                }
            }
            ExposedDropdownMenuBox(expanded = expandedCountry, onExpandedChange = { expandedCountry = it }) {
                AppTextField(
                    value = countries.firstOrNull { it.first == gl }?.second ?: gl,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCountry) }
                )
                ExposedDropdownMenu(expanded = expandedCountry, onDismissRequest = { expandedCountry = false }) {
                    countries.forEach { (code, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                expandedCountry = false
                                apply(hl, code)
                            }
                        )
                    }
                }
            }
            if (status != null) {
                Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SwitchChannelSection(onAccountChange: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }
    var channels by remember { mutableStateOf<List<uniffi.ytm_core.CoreChannel>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Switch channel") },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    when {
                        loading -> Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
                        channels.isEmpty() -> Text("No other channels listed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> LazyColumn {
                            items(channels) { ch ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        showDialog = false
                                        scope.launch {
                                            try {
                                                val err = withContext(Dispatchers.IO) { switchChannel(ch.pageId) }
                                                if (err.isBlank()) {
                                                    val label = withContext(Dispatchers.IO) { accountStatus().label }
                                                    onAccountChange(label)
                                                } else {
                                                    error = err
                                                    showDialog = true
                                                }
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                error = e.message ?: "Couldn't switch channel"
                                                showDialog = true
                                            }
                                        }
                                    }.padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (ch.handle.isNotBlank()) {
                                            Text(ch.handle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (!ch.hasChannel) {
                                        Icon(Icons.Default.Close, contentDescription = "No channel", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable {
                showDialog = true
                loading = true
                scope.launch {
                    try {
                        val found = withContext(Dispatchers.IO) { fetchChannels() }
                        channels = found.channels
                        error = found.error.takeIf { it.isNotBlank() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "unknown error"
                    }
                    loading = false
                }
            }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Switch channel", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text("Act as another of this account's channels", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ListenBrainzSection() {
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var serverInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val s = withContext(Dispatchers.IO) { listenbrainzStatus() }
            user = s.user
            server = s.server
        } catch (e: Exception) { }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ListenBrainz", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (user.isNotBlank()) {
                Text(
                    "Connected as $user" + if (server.isNotBlank()) " on $server" else "",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Songs send a listen after half their length or four minutes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { listenbrainzDisconnect() }
                            user = ""
                            server = ""
                            status = "Disconnected"
                        } catch (e: Exception) {
                            status = e.message ?: "Couldn't disconnect"
                        }
                    }
                }) { Text("Disconnect") }
            } else {
                Text(
                    "Paste your user token from listenbrainz.org/settings. Another ListenBrainz-compatible server can be given under Server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppTextField(
                    value = token,
                    onValueChange = { token = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "User token",
                    leadingIcon = Icons.Default.VpnKey
                )
                AppTextField(
                    value = serverInput,
                    onValueChange = { serverInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "Server (optional)",
                    leadingIcon = Icons.Default.Link
                )
                Button(
                    enabled = !busy && token.isNotBlank(),
                    onClick = {
                        busy = true
                        status = null
                        scope.launch {
                            try {
                                val res = withContext(Dispatchers.IO) { listenbrainzConnect(token.trim(), serverInput.trim()) }
                                if (res.startsWith("error:")) {
                                    status = res.removePrefix("error:").trim()
                                } else {
                                    user = res
                                    val s = withContext(Dispatchers.IO) { listenbrainzStatus() }
                                    server = s.server
                                    token = ""
                                    status = "Connected as $res"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                status = e.message ?: "Couldn't connect"
                            }
                            busy = false
                        }
                    }
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Connect")
                }
            }
            if (status != null) {
                Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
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
