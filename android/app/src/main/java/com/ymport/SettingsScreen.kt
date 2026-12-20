package com.ymport

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.signInWithCookie
import uniffi.ytm_core.signOut
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity

@Composable
fun SettingsScreen(
    sponsorEnabled: Boolean,
    onSponsorChange: (Boolean) -> Unit,
    quality: String,
    onQualityChange: (String) -> Unit,
    accountLabel: String,
    onAccountChange: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    autoplay: Boolean = false,
    onAutoplayChange: (Boolean) -> Unit = {},
    keepScreenOn: Boolean = false,
    onKeepScreenOnChange: (Boolean) -> Unit = {},
    hideExplicit: Boolean = false,
    onHideExplicitChange: (Boolean) -> Unit = {},
    restricted: Boolean = false,
    onRestrictedChange: (Boolean) -> Unit = {},
    podcastsOn: Boolean = false,
    onPodcastsChange: (Boolean) -> Unit = {},
    themeMode: String = "dark",
    accentHex: String = "#FF0033",
    onThemeChange: (String, String) -> Unit = { _, _ -> },
    gapless: Boolean = false,
    onGaplessChange: (Boolean) -> Unit = {},
    keepPitch: Boolean = true,
    onKeepPitchChange: (Boolean) -> Unit = {},
    resumeOnOpen: Boolean = false,
    onResumeOnOpenChange: (Boolean) -> Unit = {},
    audioCache: Boolean = true,
    onAudioCacheChange: (Boolean) -> Unit = {},
    shuffleUnplayed: Boolean = false,
    onShuffleUnplayedChange: (Boolean) -> Unit = {},
    animBg: Boolean = true,
    onAnimBgChange: (Boolean) -> Unit = {},
    themeId: String = "",
    themeOptions: List<Pair<String, String>> = emptyList(),
    onThemeIdChange: (String) -> Unit = {},
    singOn: Boolean = false,
    onSingOnChange: (Boolean) -> Unit = {},
    singLevel: Int = SingSettings.DEFAULT_LEVEL,
    onSingLevelChange: (Int) -> Unit = {},
    singModel: String = SingSettings.DEFAULT_MODEL,
    onSingModelChange: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val settingsContext = androidx.compose.ui.platform.LocalContext.current
    val settingsPrefs = remember(settingsContext) {
        settingsContext.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    }
    // Locally-owned toggles read directly by their screens (no plumbing):
    // show_comments (player), playlist_suggestions (collection menu),
    // hide_search_videos (search chips), start_page (app launch tab).
    var showComments by remember { mutableStateOf(settingsPrefs.getBoolean("show_comments", true)) }
    var playlistSuggestions by remember { mutableStateOf(settingsPrefs.getBoolean("playlist_suggestions", true)) }
    var hideSearchVideos by remember { mutableStateOf(settingsPrefs.getBoolean("hide_search_videos", false)) }
    var startPage by remember { mutableStateOf(settingsPrefs.getString("start_page", "home") ?: "home") }
    var customHex by remember(accentHex) { mutableStateOf(accentHex) }
    var visualizerOn by remember { mutableStateOf(settingsPrefs.getBoolean("visualizer", false)) }
    var bgSpeed by remember { mutableFloatStateOf(settingsPrefs.getFloat("bg_speed", 1f)) }
    var bgBrightness by remember { mutableFloatStateOf(settingsPrefs.getFloat("bg_brightness", 0.5f)) }
    var bgDimBright by remember { mutableStateOf(settingsPrefs.getBoolean("bg_dim_bright", false)) }
    var cookie by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    fun signInWithCookieValue(value: String) {
        busy = true
        status = null
        scope.launch {
            try {
                val res = withContext(Dispatchers.IO) { signInWithCookie(value) }
                if (res.error.isBlank()) {
                    onAccountChange(res.label)
                    status = "Signed in as ${res.label}"
                    cookie = ""
                } else {
                    status = res.error
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Sign-in failed: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    // "Sign in with Google": a WebView window (upstream's login window); it
    // comes back with the session cookie header, signed in exactly like a paste.
    val googleSignInLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val harvested = res.data?.getStringExtra(GoogleSignInActivity.EXTRA_COOKIE)
            if (!harvested.isNullOrBlank()) {
                signInWithCookieValue(harvested)
            } else {
                status = "Sign-in didn't return a session; try again or paste a cookie below."
            }
        } else {
            status = "Sign-in cancelled"
        }
    }

    val qualityOptions = listOf(
        "aac" to "AAC (recommended) — high quality, plays on every device",
        "best" to "Best available (Opus first)",
        "opus" to "Opus first"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        if (accountLabel.isBlank()) "Not signed in" else accountLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (accountLabel.isBlank()) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                googleSignInLauncher.launch(
                                    GoogleSignInActivity.intent(settingsContext, WebSignInSite.Google)
                                )
                            }
                        ) {
                            Text("Sign in with Google")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "or paste the Cookie header from a signed-in music.youtube.com tab:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AppTextField(
                            value = cookie,
                            onValueChange = { cookie = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "Paste the full Cookie header from music.youtube.com (must contain SAPISID)",
                            singleLine = false,
                            minLines = 2
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            enabled = !busy && cookie.isNotBlank(),
                            onClick = { signInWithCookieValue(cookie) }
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text("Sign in with cookie")
                        }
                        if (status != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(status!!, style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Text(
                            "The session is stored only on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { signOut() }
                                    onAccountChange("")
                                    status = "Signed out"
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    status = "Sign-out failed: ${e.message}"
                                }
                            }
                        }) { Text("Sign out") }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Audio quality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(qualityOptions) { (value, label) ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().clickable { onQualityChange(value) }
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = quality == value, onClick = { onQualityChange(value) })
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Playback", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SponsorBlock", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            "Skip sponsor/self-promo parts in music videos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = sponsorEnabled, onCheckedChange = onSponsorChange)
                }
            }
        }
        item { Spacer(modifier = Modifier.height(4.dp)) }
        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    listOf("dark" to "Dark", "light" to "Light", "system" to "Follow system").forEach { (value, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onThemeChange(value, accentHex) }.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = themeMode == value, onClick = { onThemeChange(value, accentHex) })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Accent colour", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ACCENTS.forEach { (hex, name) ->
                            Box(
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(accentColor(hex))
                                    .border(if (accentHex == hex) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { onThemeChange(themeMode, hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (accentHex == hex) {
                                    Icon(Icons.Default.Check, contentDescription = name, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (ACCENTS.none { it.first.equals(accentHex, ignoreCase = true) }) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(accentColor(accentHex))
                                    .border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Custom accent", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val normalizedHex = normalizeAccentHex(customHex)
                        AppTextField(
                            value = customHex,
                            onValueChange = { customHex = it },
                            placeholder = "Custom hex, e.g. #12AB34",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            enabled = normalizedHex != null,
                            onClick = { normalizedHex?.let { onThemeChange(themeMode, it) } }
                        ) { Text("Apply") }
                    }
                    if (themeOptions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = themeId.isBlank(),
                                    onClick = { onThemeIdChange("") },
                                    label = { Text("None") }
                                )
                            }
                            items(themeOptions) { (id, themeName) ->
                                FilterChip(
                                    selected = themeId == id,
                                    onClick = { onThemeIdChange(id) },
                                    label = { Text(themeName) }
                                )
                            }
                        }
                        Text(
                            "Themes apply the desktop presets' colours (derived for light mode); picking an accent colour clears the theme.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    SettingsToggleRow("Animated cover background", "The artwork drifts behind the player", animBg, onAnimBgChange)
                    SettingsToggleRow("Visualizer", "Spectrum bars above the seek bar, from the device's audio visualizer", visualizerOn) { on ->
                        visualizerOn = on
                        settingsPrefs.edit().putBoolean("visualizer", on).apply()
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Background speed: ${if (bgSpeed <= 0.05f) "static" else "${bgSpeed}×"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Slider(
                        value = bgSpeed,
                        onValueChange = { bgSpeed = (it * 4).toInt() / 4f },
                        onValueChangeFinished = {
                            settingsPrefs.edit().putFloat("bg_speed", bgSpeed).apply()
                        },
                        valueRange = 0f..2f,
                        steps = 7,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Text(
                        "Background brightness: ${(bgBrightness * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Slider(
                        value = bgBrightness,
                        onValueChange = { bgBrightness = (it * 10).toInt() / 10f },
                        onValueChangeFinished = {
                            settingsPrefs.edit().putFloat("bg_brightness", bgBrightness).apply()
                        },
                        valueRange = 0.1f..1f,
                        steps = 8,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    SettingsToggleRow("Dim bright covers", "Dim artwork whose average is bright, behind the player", bgDimBright) { on ->
                        bgDimBright = on
                        settingsPrefs.edit().putBoolean("bg_dim_bright", on).apply()
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Open on", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(Tab.values().toList()) { tab ->
                            FilterChip(
                                selected = startPage.equals(tab.name, ignoreCase = true),
                                onClick = {
                                    startPage = tab.name.lowercase()
                                    settingsPrefs.edit().putString("start_page", startPage).apply()
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Playback extras", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsToggleRow("Autoplay", "Continue with song radio when the queue ends", autoplay, onAutoplayChange)
                    SettingsToggleRow("Gapless playback", "Roll straight into the next song with no gap", gapless, onGaplessChange)
                    SettingsToggleRow("Keep pitch at playback speed", "Speed changes tempo only; turn off for record-style pitch. Transpose always shifts pitch.", keepPitch, onKeepPitchChange)
                    SettingsToggleRow("Resume playback when the app opens", "Play the last song on from where you left it (queue and position are remembered).", resumeOnOpen, onResumeOnOpenChange)
                    SettingsToggleRow("Audio cache", "Keep recently played songs on disk for faster repeats. Takes effect next app restart.", audioCache, onAudioCacheChange)
                    SettingsToggleRow("Shuffle only unplayed songs", "With shuffle on, songs not yet played in this queue come next.", shuffleUnplayed, onShuffleUnplayedChange)
                    SettingsToggleRow("Keep screen on", "While the player is open and music plays", keepScreenOn, onKeepScreenOnChange)
                    SettingsToggleRow("Hide explicit songs", "Leave songs marked E out of lists and search", hideExplicit, onHideExplicitChange)
                    SettingsToggleRow("Restricted Mode", "YouTube's own filter for mature content", restricted, onRestrictedChange)
                    SettingsToggleRow("Podcasts", "Shows and episodes in your library", podcastsOn, onPodcastsChange)
                    SettingsToggleRow("Show comments", "Comments in the player's song menu", showComments) { on ->
                        showComments = on
                        settingsPrefs.edit().putBoolean("show_comments", on).apply()
                    }
                    SettingsToggleRow("Playlist suggestions", "Suggested songs in a playlist's menu", playlistSuggestions) { on ->
                        playlistSuggestions = on
                        settingsPrefs.edit().putBoolean("playlist_suggestions", on).apply()
                    }
                    SettingsToggleRow("Hide videos in Search", "Remove the Video filter chip from Search", hideSearchVideos) { on ->
                        hideSearchVideos = on
                        settingsPrefs.edit().putBoolean("hide_search_videos", on).apply()
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Equalizer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            EqualizerSettingsSection()
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Network & content", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            ProxySettingsSection()
        }
        item {
            ContentLanguageSection()
        }
        if (accountLabel.isNotBlank()) {
            item {
                SwitchChannelSection(onAccountChange)
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Connections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            ListenBrainzSection()
        }
        item {
            TransferSection()
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Downloads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            DownloadsSettingsSection()
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Sing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            SingSettingsSection(
                singOn = singOn,
                onSingOnChange = onSingOnChange,
                singLevel = singLevel,
                onSingLevelChange = onSingLevelChange,
                singModel = singModel,
                onSingModelChange = onSingModelChange
            )
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("Hidden content", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            HiddenContentSection()
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            UpdateCheckSection()
        }
        item {
            DiagnosticsSection()
        }
        item {
            SettingsFileSection()
        }
        item {
            CacheSection()
        }
        item {
            var copiedVersion by remember { mutableStateOf(false) }
            val appVersion = remember {
                try {
                    settingsContext.packageManager.getPackageInfo(settingsContext.packageName, 0).versionName ?: "?"
                } catch (e: Exception) {
                    "?"
                }
            }
            val coreVersion = remember { try { uniffi.ytm_core.getCoreVersion() } catch (e: Exception) { "?" } }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        "ym-port $appVersion (core $coreVersion)" + if (copiedVersion) " — copied" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        val clipboard = settingsContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("ym-port version", "ym-port $appVersion (core $coreVersion)"))
                        copiedVersion = true
                    }) { Text("Copy version") }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
        item {
            Text("More", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            SettingsRow("Downloads", "Managed in the Library tab") { onOpenLibrary() }
        }
        item {
            SettingsRow("Lyrics", "Available from the player screen while a song plays") {}
        }
    }
}


@Composable
fun SettingsRow(title: String, subtitle: String, onClick: (() -> Unit)? = null) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
