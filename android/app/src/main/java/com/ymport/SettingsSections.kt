package com.ymport

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.accountStatus
import uniffi.ytm_core.contentCountries
import uniffi.ytm_core.contentLanguages
import uniffi.ytm_core.contentLocale
import uniffi.ytm_core.fetchChannels
import uniffi.ytm_core.listenbrainzConnect
import uniffi.ytm_core.listenbrainzDisconnect
import uniffi.ytm_core.listenbrainzStatus
import uniffi.ytm_core.proxySetting
import uniffi.ytm_core.setContentLocale
import uniffi.ytm_core.setProxy
import uniffi.ytm_core.switchChannel
import kotlin.math.roundToInt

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
            if (customBands.isNotEmpty()) {
                Text(
                    "${customBands.size} band${if (customBands.size == 1) "" else "s"} on this device; presets stretch to fit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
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


/** Shares the in-app diagnostic log (AppLog) as plain text via the system chooser. */
@Composable
fun DiagnosticsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Diagnostics", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "The app's own log of failures that were handled quietly (playback, lyrics extras, sync). It contains no cookies or tokens.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        status = null
                        scope.launch {
                            try {
                                val logText = withContext(Dispatchers.IO) { AppLog.recent() }
                                if (logText.isBlank()) {
                                    status = "No diagnostics recorded yet"
                                } else {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "ym-port diagnostics")
                                        putExtra(Intent.EXTRA_TEXT, logText)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share diagnostics"))
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                status = "Couldn't share diagnostics: ${e.message}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Share diagnostics")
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
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    enabled = loaded,
                    onClick = {
                        if (mode != "custom") {
                            status = "Switch to Custom and enter an address to test it"
                            return@OutlinedButton
                        }
                        status = "Testing…"
                        scope.launch {
                            try {
                                val endpoint = withContext(Dispatchers.IO) { proxyEndpointOrNull(url) }
                                if (endpoint == null) {
                                    status = "That address doesn't parse (try http://host:port)"
                                    return@launch
                                }
                                val (host, port) = endpoint
                                val started = System.currentTimeMillis()
                                try {
                                    withContext(Dispatchers.IO) {
                                        java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, port), 5000) }
                                    }
                                    status = "Reached $host:$port in ${System.currentTimeMillis() - started} ms"
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    status = "Couldn't reach $host:$port — ${e.message}"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                status = e.message ?: "Test failed"
                            }
                        }
                    }
                ) { Text("Test") }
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

/** Settings › Downloads: format, embedded lyrics, folders, kept-playlist cleanup. */
@Composable
fun DownloadsSettingsSection() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var format by remember { mutableStateOf(prefs.getString("download_format", "aac") ?: "aac") }
    var lyrics by remember { mutableStateOf(prefs.getString("download_lyrics", "synced") ?: "synced") }
    var perList by remember { mutableStateOf(prefs.getBoolean("download_folder_per_list", false)) }
    var perArtist by remember { mutableStateOf(prefs.getBoolean("download_folder_per_artist", false)) }
    var cleanup by remember { mutableStateOf(prefs.getBoolean("kept_cleanup", false)) }
    var downloadLiked by remember { mutableStateOf(prefs.getBoolean("download_liked", false)) }
    var keepDownloadedPlaylists by remember { mutableStateOf(prefs.getBoolean("keep_downloaded_playlists", false)) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("File format", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            listOf(
                "aac" to "AAC (.m4a) — plays everywhere, YouTube's own audio",
                "opus" to "Opus (.opus) — best quality for most songs",
                "mp3" to "MP3 — converted, plays everywhere, a step down in quality"
            ).forEach { (value, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        format = value
                        prefs.edit().putString("download_format", value).apply()
                    }.padding(vertical = 2.dp)
                ) {
                    RadioButton(selected = format == value, onClick = {
                        format = value
                        prefs.edit().putString("download_format", value).apply()
                    })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Lyrics in the file", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            listOf(
                "synced" to "Timed (LRC) where available, plain otherwise",
                "plain" to "Plain words only",
                "off" to "No lyrics in the file"
            ).forEach { (value, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        lyrics = value
                        prefs.edit().putString("download_lyrics", value).apply()
                    }.padding(vertical = 2.dp)
                ) {
                    RadioButton(selected = lyrics == value, onClick = {
                        lyrics = value
                        prefs.edit().putString("download_lyrics", value).apply()
                    })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            SettingsToggleRow(
                "Folder per album/playlist",
                "Downloads from a list go in their own folder",
                perList
            ) { on ->
                perList = on
                prefs.edit().putBoolean("download_folder_per_list", on).apply()
            }
            SettingsToggleRow(
                "Folder per artist",
                "An album's folder goes under its artist's folder",
                perArtist
            ) { on ->
                perArtist = on
                prefs.edit().putBoolean("download_folder_per_artist", on).apply()
            }
            SettingsToggleRow(
                "Delete songs removed from kept playlists",
                "Songs a kept-downloaded playlist no longer lists are deleted from disk",
                cleanup
            ) { on ->
                cleanup = on
                prefs.edit().putBoolean("kept_cleanup", on).apply()
                Downloads.applyCleanupSetting(context)
            }
            SettingsToggleRow(
                "Download liked songs",
                "Songs you like are downloaded right away, and at every start (signed in only)",
                downloadLiked
            ) { on ->
                downloadLiked = on
                prefs.edit().putBoolean("download_liked", on).apply()
                if (on) {
                    // Sync now (the startup run only fires on sign-in).
                    kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                        try {
                            Downloads.syncLikedDownloads(context)
                        } catch (e: Exception) {
                            AppLog.swallowed("downloads-liked-toggle", e)
                        }
                    }
                }
            }
            SettingsToggleRow(
                "Keep downloaded playlists synced",
                "Downloading a playlist also turns on Keep downloaded for it",
                keepDownloadedPlaylists
            ) { on ->
                keepDownloadedPlaylists = on
                prefs.edit().putBoolean("keep_downloaded_playlists", on).apply()
            }
        }
    }
}

/**
 * Settings › Sing: turn the lead vocal down while a song plays, separated on
 * this device by an MDX-Net model (downloaded on demand, like upstream).
 * Before the download: what it takes and the button; after: on/off, how much
 * of the vocal is kept, and which model.
 */
@Composable
fun SingSettingsSection(
    singOn: Boolean,
    onSingOnChange: (Boolean) -> Unit,
    singLevel: Int,
    onSingLevelChange: (Int) -> Unit,
    singModel: String,
    onSingModelChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<uniffi.ytm_core.CoreSingStatus?>(null) }
    var models by remember { mutableStateOf<List<uniffi.ytm_core.CoreSingModel>>(emptyList()) }
    var wantOn by remember { mutableStateOf(false) }
    var levelDraft by remember(singLevel) { mutableFloatStateOf(singLevel.toFloat()) }

    suspend fun refreshStatus() {
        status = withContext(Dispatchers.IO) { SingEngine.status() }
    }

    LaunchedEffect(Unit) {
        SingEngine.setModel(singModel)
        refreshStatus()
        models = withContext(Dispatchers.IO) { SingEngine.models() }
    }
    // Poll progress while the model downloads.
    LaunchedEffect(status?.downloading) {
        while (status?.downloading == true) {
            delay(500)
            refreshStatus()
        }
    }

    val st = status
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                st == null -> Text("Checking Sing…", style = MaterialTheme.typography.bodyMedium)
                !st.supported -> Text(
                    "Sing isn't available on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                !st.installed -> {
                    Text(
                        "Turn the vocal down as a song plays, separated on this device. Nothing of it runs while it's off. The original keeps playing until the separated version is ready.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    // Model picker (upstream order: all vocals first).
                    val ordered = models.sortedByDescending { it.id == "kim_vocal_2" }
                    ordered.forEach { m ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !st.downloading) {
                                onSingModelChange(m.id)
                                scope.launch(Dispatchers.IO) { SingEngine.setModel(m.id) }
                            }.padding(vertical = 2.dp)
                        ) {
                            RadioButton(
                                selected = singModel == m.id,
                                enabled = !st.downloading,
                                onClick = {
                                    onSingModelChange(m.id)
                                    scope.launch(Dispatchers.IO) { SingEngine.setModel(m.id) }
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("${m.name} (${formatDownloadSize(m.size)})", style = MaterialTheme.typography.bodyMedium)
                                Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (st.downloading) {
                        val total = st.progressTotal
                        val frac = if (total > 0) (st.progressDone.toFloat() / total).coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Downloading ${formatDownloadSize(st.progressDone)} of ${formatDownloadSize(total)}…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { SingEngine.cancelDownload() }) { Text("Cancel") }
                    } else {
                        OutlinedButton(onClick = {
                            wantOn = true
                            scope.launch {
                                withContext(Dispatchers.IO) { SingEngine.downloadModel() }
                                refreshStatus()
                                if (status?.installed == true && wantOn) {
                                    wantOn = false
                                    onSingOnChange(true)
                                }
                            }
                        }) { Text("Download Sing") }
                    }
                    if (st.error.isNotBlank()) {
                        Text("Sing's download failed: ${st.error}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                else -> {
                    SettingsToggleRow(
                        "Sing",
                        "Turn the vocal down while songs play (separated on this device)",
                        singOn,
                        onSingOnChange
                    )
                    if (singOn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Vocal kept", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${levelDraft.roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                        }
                        Slider(
                            value = levelDraft,
                            onValueChange = { levelDraft = it },
                            onValueChangeFinished = {
                                onSingLevelChange((levelDraft / 5).roundToInt() * 5)
                            },
                            valueRange = 0f..100f,
                            steps = 19,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                enabled = singLevel != SingSettings.DEFAULT_LEVEL,
                                onClick = { onSingLevelChange(SingSettings.DEFAULT_LEVEL) }
                            ) { Text("Reset level") }
                        }
                        Text("Which vocals Sing takes out", style = MaterialTheme.typography.bodyMedium)
                        val ordered = models.sortedByDescending { it.id == "kim_vocal_2" }
                        ordered.forEach { m ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onSingModelChange(m.id)
                                    scope.launch(Dispatchers.IO) { SingEngine.setModel(m.id) }
                                }.padding(vertical = 2.dp)
                            ) {
                                RadioButton(
                                    selected = singModel == m.id,
                                    onClick = {
                                        onSingModelChange(m.id)
                                        scope.launch(Dispatchers.IO) { SingEngine.setModel(m.id) }
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(m.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(m.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Text(
                            "Sing's download on this device: ${formatDownloadSize(st.diskBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = {
                            onSingOnChange(false)
                            scope.launch {
                                withContext(Dispatchers.IO) { SingEngine.removeDownload() }
                                refreshStatus()
                            }
                        }) { Text("Remove Sing's download") }
                    }
                }
            }
        }
    }
}

/** Host and port of a proxy address for the Test button, or null if it doesn't parse. */
internal fun proxyEndpointOrNull(raw: String): Pair<String, Int>? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    val uri = try {
        java.net.URI(trimmed) ?: java.net.URI("http://$trimmed")
    } catch (e: Exception) {
        return null
    }
    val host = uri.host ?: try {
        java.net.URI("http://$trimmed").host
    } catch (e: Exception) {
        null
    } ?: return null
    val port = if (uri.port > 0) uri.port else when (uri.scheme?.lowercase()) {
        "https" -> 443
        "socks5", "socks" -> 1080
        else -> 80
    }
    return host to port
}

// -- Settings export/import ---------------------------------------------------
// The file holds preferences only: never account/session material (the
// sign-in cookie lives in the core vault, outside these prefs), and excluded
// on both sides even if a hand-edited file tries to smuggle them in.

private val excludedSettingKeys = setOf("pickup_queue", "pickup_index", "pickup_position_ms")
private val floatSettingKeys = setOf("speed", "transpose")

private fun isSensitiveSettingKey(key: String): Boolean {
    val k = key.lowercase()
    return k in excludedSettingKeys || "token" in k || "password" in k || "secret" in k || "cookie" in k
}

internal fun settingsExportJson(values: Map<String, Any?>): String {
    val settings = org.json.JSONObject()
    for ((key, value) in values) {
        if (isSensitiveSettingKey(key)) continue
        when (value) {
            is Boolean -> settings.put(key, value)
            is Int -> settings.put(key, value)
            is Long -> settings.put(key, value)
            is Float -> settings.put(key, value.toDouble())
            is String -> settings.put(key, value)
            else -> Unit // string sets and anything exotic are not exported
        }
    }
    return org.json.JSONObject()
        .put("app", "ym-port settings")
        .put("version", 1)
        .put("settings", settings)
        .toString(2)
}

/** Applies an imported settings file; returns how many values were applied. */
internal fun applySettingsImport(context: Context, text: String): Int {
    val root = org.json.JSONObject(text)
    if (root.optString("app") != "ym-port settings") {
        throw IllegalArgumentException("Not a ym-port settings file")
    }
    if (root.optInt("version", 0) > 1) {
        throw IllegalArgumentException("That file was made by a newer version of the app")
    }
    val settings = root.optJSONObject("settings")
        ?: throw IllegalArgumentException("That file has no settings in it")
    val edit = context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
    var applied = 0
    for (key in settings.keys()) {
        if (isSensitiveSettingKey(key)) continue
        val value = settings.opt(key)
        when (value) {
            is Boolean -> { edit.putBoolean(key, value); applied++ }
            is Int -> { edit.putInt(key, value); applied++ }
            is Long -> { edit.putLong(key, value); applied++ }
            is Double, is Float -> {
                if (key in floatSettingKeys) edit.putFloat(key, value.toFloat())
                else if (value.toDouble() in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) edit.putInt(key, value.toInt())
                else edit.putLong(key, value.toLong())
                applied++
            }
            is String -> { edit.putString(key, value); applied++ }
            else -> Unit
        }
    }
    if (applied == 0) throw IllegalArgumentException("That file has no settings in it")
    edit.apply()
    return applied
}

/** Settings › About › Export / import the app's preferences as a JSON file. */
@Composable
fun SettingsFileSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        settingsExportJson(
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE).all
                        )
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                            ?: throw IllegalStateException("Couldn't open the file")
                    }
                    status = "Settings exported"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = "Export failed: ${e.message}"
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: throw IllegalStateException("Couldn't open the file")
                    }
                    if (text.length > 1_000_000) {
                        status = "That file is too large to be a settings file"
                        return@launch
                    }
                    val applied = withContext(Dispatchers.IO) { applySettingsImport(context, text) }
                    status = "Imported $applied settings — restart the app to apply everywhere"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = "Import failed: ${e.message}"
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Settings file", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                "Export your preferences to a file to move them to another device, or import one. Sign-in and other secrets are never included.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exportLauncher.launch("ym-port settings.json") }) { Text("Export") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                    Text("Import")
                }
            }
            if (status != null) {
                Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Settings › Hidden content: un-hide Home sections and songs. */
@Composable
fun HiddenContentSection() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    remember(context) { HiddenTracks.init(context); true }
    var hiddenSections by remember {
        mutableStateOf(prefs.getStringSet("hidden_home_sections", emptySet())?.toSet() ?: emptySet())
    }
    val hiddenTrackCount = HiddenTracks.idsState.value.size

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hiddenSections.isEmpty() && hiddenTrackCount == 0) {
                Text(
                    "Nothing is hidden. To hide a section on Home, use the ⋮ next to its title. To hide a song, use its long-press menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            hiddenSections.sorted().forEach { title ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        val next = hiddenSections - title
                        hiddenSections = next
                        prefs.edit().putStringSet("hidden_home_sections", next).apply()
                    }) { Text("Show") }
                }
            }
            if (hiddenTrackCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hiddenTrackCount == 1) "1 hidden song" else "$hiddenTrackCount hidden songs",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { HiddenTracks.clearAll() }) { Text("Show all") }
                }
            }
        }
    }
}

/** Settings › About › Cache sizes and clearing (thumbnails immediately,
 *  audio cache on next start — deleting under the live SimpleCache would
 *  corrupt it, so it is done by the service before it opens the cache). */
@Composable
fun CacheSection() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var audioBytes by remember { mutableLongStateOf(0L) }
    var logBytes by remember { mutableLongStateOf(0L) }
    var thumbCount by remember { mutableIntStateOf(0) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshKey) {
        audioBytes = withContext(Dispatchers.IO) {
            val dir = java.io.File(context.cacheDir, "audio-cache")
            if (dir.exists()) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
        }
        logBytes = withContext(Dispatchers.IO) { AppLog.sizeBytes() }
        thumbCount = ThumbCache.map.size
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cache", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Audio cache: ${formatDownloadSize(audioBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    prefs.edit().putBoolean("clear_audio_cache_on_start", true).apply()
                    status = "Audio cache will be cleared on next app start"
                }) { Text("Clear") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Thumbnails: $thumbCount images in memory",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    ThumbCache.map.clear()
                    refreshKey++
                    status = "Thumbnail cache cleared"
                }) { Text("Clear") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Diagnostics log: ${formatDownloadSize(logBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    AppLog.clear()
                    refreshKey++
                    status = "Diagnostics log cleared"
                }) { Text("Clear") }
            }
            if (status != null) {
                Text(status!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
