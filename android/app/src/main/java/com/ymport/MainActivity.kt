package com.ymport

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.accountStatus
import uniffi.ytm_core.fetchHome
import uniffi.ytm_core.CoreLyricSource
import uniffi.ytm_core.CoreLyricsSet
import uniffi.ytm_core.CoreCard
import uniffi.ytm_core.CoreComment
import uniffi.ytm_core.CoreCredit
import uniffi.ytm_core.CoreCredits
import uniffi.ytm_core.CoreHeatmap
import uniffi.ytm_core.CoreLyricsExtras
import uniffi.ytm_core.CoreMood
import uniffi.ytm_core.CoreSegment
import uniffi.ytm_core.fetchComments
import uniffi.ytm_core.fetchCommentsMore
import uniffi.ytm_core.fetchCredits
import uniffi.ytm_core.fetchMood
import uniffi.ytm_core.fetchMoods
import uniffi.ytm_core.fetchTrack
import uniffi.ytm_core.heatmap
import uniffi.ytm_core.lyricsExtras
import uniffi.ytm_core.manualLyricsSearch
import uniffi.ytm_core.reportPlayStart
import uniffi.ytm_core.reportWatchtimeNow
import uniffi.ytm_core.saveCustomLyrics
import uniffi.ytm_core.sponsorSegments
import uniffi.ytm_core.CoreShelf
import uniffi.ytm_core.artistInfo
import uniffi.ytm_core.fetchHomeMore
import uniffi.ytm_core.fetchLibrary
import uniffi.ytm_core.fetchRadio
import uniffi.ytm_core.fetchRelated
import uniffi.ytm_core.saveCollectionToLibrary
import uniffi.ytm_core.saveSongToLibrary
import uniffi.ytm_core.searchTracksMore
import uniffi.ytm_core.setDislike
import uniffi.ytm_core.setLike
import uniffi.ytm_core.setSubscribe
import uniffi.ytm_core.songInLibrary
import uniffi.ytm_core.songRating
import uniffi.ytm_core.fetchCollectionTracks
import uniffi.ytm_core.getLyricsSet
import uniffi.ytm_core.initCore
import uniffi.ytm_core.proxyLastError
import uniffi.ytm_core.startHlsProxy
import uniffi.ytm_core.startStreamProxy
import uniffi.ytm_core.searchTracks
import uniffi.ytm_core.signInWithCookie
import uniffi.ytm_core.signOut
import uniffi.ytm_core.createPlaylist
import uniffi.ytm_core.editPlaylist
import uniffi.ytm_core.deletePlaylist
import uniffi.ytm_core.addToPlaylist
import uniffi.ytm_core.playlistsContaining
import uniffi.ytm_core.removeFromPlaylist
import uniffi.ytm_core.moveInPlaylist
import uniffi.ytm_core.fetchSuggestions
import uniffi.ytm_core.forgetSuggestion
import uniffi.ytm_core.searchInScope
import uniffi.ytm_core.fetchCharts
import uniffi.ytm_core.fetchNewAlbums
import uniffi.ytm_core.setPodcastsEnabled
import uniffi.ytm_core.fetchChannels
import uniffi.ytm_core.switchChannel
import uniffi.ytm_core.clearCustomLyrics
import uniffi.ytm_core.resolveLink
import uniffi.ytm_core.exportPlaylist
import uniffi.ytm_core.proxySetting
import uniffi.ytm_core.setProxy
import uniffi.ytm_core.setRestrictedMode
import uniffi.ytm_core.contentLocale
import uniffi.ytm_core.setContentLocale
import uniffi.ytm_core.contentLanguages
import uniffi.ytm_core.contentCountries
import uniffi.ytm_core.listenbrainzConnect
import uniffi.ytm_core.listenbrainzStatus
import uniffi.ytm_core.listenbrainzDisconnect
import uniffi.ytm_core.scrobbleNowPlaying
import uniffi.ytm_core.scrobbleListen
import uniffi.ytm_core.fetchPlaylistSorts
import uniffi.ytm_core.applyPlaylistSort
import uniffi.ytm_core.setPlaylistCover
import uniffi.ytm_core.removePlaylistCover
import uniffi.ytm_core.uploadAudioFile
import uniffi.ytm_core.deleteUpload
import uniffi.ytm_core.performCommentAction
import uniffi.ytm_core.fetchCollaboration
import uniffi.ytm_core.setCollaboration
import uniffi.ytm_core.speedDialState
import uniffi.ytm_core.setSpeedDial
import uniffi.ytm_core.recognizeAudio
import uniffi.ytm_core.fetchArtistDetail
import uniffi.ytm_core.jamCreateRoom
import uniffi.ytm_core.jamJoinRoom
import uniffi.ytm_core.jamPoll
import uniffi.ytm_core.jamSendState
import uniffi.ytm_core.jamSetControl
import uniffi.ytm_core.jamClearRequests
import uniffi.ytm_core.jamLeave
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.PlaybackParameters
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.random.Random

private const val PLAYER_TAG = "ymport-player"

class MainActivity : ComponentActivity() {
    private var deepLinkVideoId by mutableStateOf<String?>(null)
    // The whole pasted/opened link (song, album, playlist, artist, channel);
    // the old video-only path is kept as the fast case inside the app.
    private var deepLinkUrl by mutableStateOf<String?>(null)
    private var themeMode by mutableStateOf("dark")
    private var accentHex by mutableStateOf("#FF0033")
    private var themeId by mutableStateOf("")
    private var themePalettes: List<AppThemePalette> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        System.loadLibrary("ytm_core")
        initCore(filesDir.absolutePath, cacheDir.absolutePath)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        themeMode = prefs.getString("theme_mode", "dark") ?: "dark"
        accentHex = prefs.getString("accent", "#FF0033") ?: "#FF0033"
        themeId = prefs.getString("theme_id", "") ?: ""
        themePalettes = loadAppThemes(this)
        deepLinkVideoId = extractVideoId(intent)
        deepLinkUrl = extractLink(intent)
        setContent {
            val activePalette = themePalettes.firstOrNull { it.id == themeId }
            YtmPortTheme(themeMode, accentHex, activePalette) {
                YtmPortApp(
                    deepLinkVideoId = deepLinkVideoId,
                    deepLinkUrl = deepLinkUrl,
                    onDeepLinkHandled = { deepLinkVideoId = null; deepLinkUrl = null },
                    themeMode = themeMode,
                    accentHex = accentHex,
                    onThemeChange = { mode, accent ->
                        themeMode = mode
                        accentHex = accent
                        themeId = ""
                        prefs.edit().putString("theme_mode", mode).putString("accent", accent).putString("theme_id", "").apply()
                    },
                    themeId = themeId,
                    themeOptions = themePalettes.map { it.id to it.name },
                    onThemeIdChange = { id ->
                        themeId = id
                        prefs.edit().putString("theme_id", id).apply()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkVideoId = extractVideoId(intent)
        deepLinkUrl = extractLink(intent)
    }

    private fun extractVideoId(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        return uri.getQueryParameter("v")
            ?: uri.lastPathSegment?.takeIf { uri.host == "youtu.be" }
    }

    /** The full link: a VIEW intent's data, or a shared text containing one. */
    private fun extractLink(intent: Intent?): String? {
        intent ?: return null
        intent.data?.toString()?.let { return it }
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return text.split(Regex("\\s+")).firstOrNull { it.startsWith("http") }
    }
}

/** Accent choices for Settings › Appearance (hex ARGB). */
val ACCENTS = listOf(
    "#FF0033" to "Crimson",
    "#2979FF" to "Blue",
    "#00C853" to "Green",
    "#AA00FF" to "Purple",
    "#FF6D00" to "Orange",
    "#FF4081" to "Pink",
    "#00BFA5" to "Teal"
)

fun accentColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: Exception) {
    Color(0xFFFF0033)
}

/** One upstream theme preset reduced to the colours Compose can use. */
data class AppThemePalette(
    val id: String,
    val name: String,
    val primary: Color,
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color
)

private fun blendColor(a: Color, b: Color, frac: Float): Color = Color(
    red = a.red + (b.red - a.red) * frac,
    green = a.green + (b.green - a.green) * frac,
    blue = a.blue + (b.blue - a.blue) * frac,
    alpha = 1f
)

/**
 * The desktop's 30 theme presets (the preset JSON files, copied
 * into `assets/themes/`): read their accent, solid background and text
 * colours. The full preset system (shaders, fonts, glass) is desktop-only;
 * on Android a theme restyles the dark palette, light mode stays standard.
 */
fun loadAppThemes(context: Context): List<AppThemePalette> {
    val out = mutableListOf<AppThemePalette>()
    try {
        val files = context.assets.list("themes")?.filter { it.endsWith(".json") }?.sorted() ?: emptyList()
        for (file in files) {
            try {
                val json = org.json.JSONObject(
                    context.assets.open("themes/$file").bufferedReader().use { it.readText() }
                )
                val id = json.optString("id").ifBlank { file.removeSuffix(".json") }
                val name = json.optString("name").ifBlank { id }
                val accentRaw = json.optString("accent")
                val primary = if (accentRaw.startsWith("#")) accentColor(accentRaw) else Color(0xFFFF0033)
                val bgRaw = json.optJSONObject("background")?.optString("solid").orEmpty()
                val background = if (bgRaw.startsWith("#")) accentColor(bgRaw) else Color(0xFF030303)
                val app = json.optJSONObject("app") ?: org.json.JSONObject()
                val surfaceRaw = app.optString("menu_color").ifBlank { app.optJSONObject("search_look")?.optString("color").orEmpty() }
                val surface = if (surfaceRaw.startsWith("#")) accentColor(surfaceRaw)
                else blendColor(background, Color.White, 0.09f)
                val onBgRaw = app.optString("text_color")
                val onBackground = if (onBgRaw.startsWith("#")) accentColor(onBgRaw) else Color.White
                val dimRaw = app.optString("text_dim")
                val onDim = if (dimRaw.startsWith("#")) accentColor(dimRaw) else Color(0xFFAAAAAA)
                out += AppThemePalette(id, name, primary, background, surface, onBackground, onBackground, onDim)
            } catch (e: Exception) { }
        }
    } catch (e: Exception) { }
    return out
}

@Composable
fun YtmPortTheme(
    themeMode: String = "dark",
    accentHex: String = "#FF0033",
    palette: AppThemePalette? = null,
    content: @Composable () -> Unit
) {
    val accent = accentColor(accentHex)
    val dark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val scheme = if (dark) {
        if (palette != null) {
            darkColorScheme(
                primary = palette.primary,
                background = palette.background,
                surface = palette.surface,
                surfaceVariant = blendColor(palette.surface, Color.White, 0.08f),
                onPrimary = Color.White,
                onBackground = palette.onBackground,
                onSurface = palette.onSurface,
                onSurfaceVariant = palette.onSurfaceVariant,
                error = Color(0xFFFF6B6B)
            )
        } else {
            darkColorScheme(
                primary = accent,
                background = Color(0xFF030303),
                surface = Color(0xFF121212),
                surfaceVariant = Color(0xFF212121),
                onPrimary = Color.White,
                onBackground = Color.White,
                onSurface = Color.White,
                onSurfaceVariant = Color(0xFFAAAAAA),
                error = Color(0xFFFF6B6B)
            )
        }
    } else {
        lightColorScheme(
            primary = accent,
            background = Color(0xFFFAFAFA),
            surface = Color.White,
            surfaceVariant = Color(0xFFE8E8E8),
            onPrimary = Color.White,
            onBackground = Color(0xFF121212),
            onSurface = Color(0xFF121212),
            onSurfaceVariant = Color(0xFF5A5A5A),
            error = Color(0xFFB3261E)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

enum class Tab(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Jam("Jam"),
    Settings("Settings")
}

data class TrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val duration: String,
    val thumbUrl: String = "",
    val album: String = "",
    val localUri: String? = null,
    val artistId: String = "",
    val albumId: String = "",
    val explicit: Boolean = false,
    /** Playlist entry id (`setVideoId`) when the row came from a playlist. */
    val setId: String = "",
    /** Delete-upload entity id when this is one of the account's uploads. */
    val uploadEntity: String = ""
)

fun uniffi.ytm_core.CoreTrack.toItem() =
    TrackItem(id, title, artist, duration, thumbUrl, album, artistId = artistId, albumId = albumId, explicit = explicit, setId = setId, uploadEntity = uploadEntity)

/** Drop explicit songs when the user turned that on (Settings › Playback). */
fun List<TrackItem>.hideExplicitTracks(hide: Boolean): List<TrackItem> =
    if (hide) filter { !it.explicit } else this

/** The display name behind a picked document URI, for uploads/covers. */
fun queryDisplayName(context: Context, uri: Uri): String? {
    try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
    } catch (e: Exception) { }
    return uri.lastPathSegment
}

/** One Speed-dial (Listen again) pin as shown on Home. */
data class SpeedDialPin(val kind: String, val id: String, val title: String, val thumbUrl: String = "")

/**
 * Speed-dial pins, kept locally (the core only knows a pin toggle for items
 * its Listen again cards carried this run; the pin/unpin call is still made
 * best-effort so the account follows when it can).
 */
object SpeedDialPins {
    private const val KEY = "speed_dial_pins"

    fun load(context: Context): List<SpeedDialPin> {
        val raw = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SpeedDialPin(o.optString("kind"), o.optString("id"), o.optString("title"), o.optString("thumb"))
            }.filter { it.id.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun isPinned(context: Context, kind: String, id: String): Boolean =
        load(context).any { it.kind == kind && it.id == id }

    /** Toggles the pin; returns the new pinned state. */
    fun toggle(context: Context, pin: SpeedDialPin): Boolean {
        val pins = load(context).toMutableList()
        val existing = pins.firstOrNull { it.kind == pin.kind && it.id == pin.id }
        val nowPinned = existing == null
        if (nowPinned) pins.add(pin) else pins.remove(existing)
        val arr = org.json.JSONArray()
        pins.forEach {
            arr.put(org.json.JSONObject().put("kind", it.kind).put("id", it.id).put("title", it.title).put("thumb", it.thumbUrl))
        }
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        return nowPinned
    }
}

private fun fmtMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/** Single-line text that auto-scrolls (marquee) when it does not fit its
 *  container, pauses at both ends, then loops. */
@Composable
fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var containerWidth by remember { mutableIntStateOf(0) }
    var textWidth by remember(text) { mutableIntStateOf(0) }
    val scrolling = containerWidth > 0 && textWidth > containerWidth
    val offsetX = remember(text) { Animatable(0f) }
    LaunchedEffect(text, scrolling, textWidth, containerWidth) {
        if (!scrolling) {
            offsetX.snapTo(0f)
            return@LaunchedEffect
        }
        val distance = (textWidth - containerWidth).toFloat()
        val duration = (distance / 90f * 1000f).toInt().coerceIn(2500, 9000)
        while (true) {
            offsetX.snapTo(0f)
            delay(1400)
            offsetX.animateTo(-distance, tween(durationMillis = duration, easing = LinearEasing))
            delay(1400)
        }
    }
    Box(modifier = modifier.clip(RectangleShape).onSizeChanged { containerWidth = it.width }) {
        // Unbounded wrapper so the measured text width is the intrinsic
        // width even when it exceeds the clipped container (a plain Text
        // would report the constraint-clamped width and never scroll).
        Box(modifier = Modifier.wrapContentWidth(unbounded = true)) {
            Text(
                text = text,
                style = style,
                color = color,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) },
                onTextLayout = { layout -> textWidth = layout.size.width }
            )
        }
    }
}

/** Tiny in-memory thumbnail cache; loads on IO, falls back to a placeholder on any failure. */
private object ThumbCache {
    val map = ConcurrentHashMap<String, ImageBitmap>()
}

@Composable
fun AsyncThumb(url: String, modifier: Modifier = Modifier) {
    var bmp by remember(url) { mutableStateOf(ThumbCache.map[url]) }
    LaunchedEffect(url) {
        if (url.isNotBlank() && bmp == null) {
            bmp = withContext(Dispatchers.IO) {
                ThumbCache.map[url] ?: try {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also {
                        ThumbCache.map[url] = it
                    }
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
    val image = bmp
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The app's text field, in the Search box's language: a pill with a surface fill
 *  and a hairline border, no floating label or underline, an optional leading icon
 *  and a clear button when there is text to clear. Multi-line fields keep the same
 *  fill and border with a rounded-rectangle shape instead of a pill. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val shape = if (singleLine) CircleShape else RoundedCornerShape(12.dp)
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape),
        shape = shape,
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailingIcon ?: if (!readOnly && value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear")
                }
            }
        } else {
            null
        },
        singleLine = singleLine,
        minLines = minLines,
        readOnly = readOnly,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}

/** A section heading, the way Search heads its sections. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

/** The app's card: a surface panel with a hairline border, as Search groups its
 *  results and empty states in. */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YtmPortApp(
    deepLinkVideoId: String? = null,
    deepLinkUrl: String? = null,
    onDeepLinkHandled: () -> Unit = {},
    themeMode: String = "dark",
    accentHex: String = "#FF0033",
    onThemeChange: (String, String) -> Unit = { _, _ -> },
    themeId: String = "",
    themeOptions: List<Pair<String, String>> = emptyList(),
    onThemeIdChange: (String) -> Unit = {}
) {
    var currentTab by remember { mutableStateOf(Tab.Home) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val queueState = remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    val indexState = remember { mutableIntStateOf(-1) }
    val currentTrackState = remember {
        // No track until the user plays one: the mini player stays hidden
        // while there is nothing to show (it is not seeded with a demo song).
        mutableStateOf(TrackItem("", "", "", ""))
    }
    val isPlayingState = remember { mutableStateOf(false) }
    val isBufferingState = remember { mutableStateOf(false) }
    val resolvingState = remember { mutableStateOf(false) }
    val errorState = remember { mutableStateOf<String?>(null) }
    val controllerState = remember { mutableStateOf<MediaController?>(null) }
    val playJobState = remember { mutableStateOf<Job?>(null) }
    val retriedIdState = remember { mutableStateOf<String?>(null) }
    val showPlayerState = remember { mutableStateOf(false) }
    val showLyricsState = remember { mutableStateOf(false) }
    var overlayCollection by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    // 0 = repeat off, 1 = repeat all (manual wrap), 2 = repeat one (player loop)
    val repeatModeState = remember { mutableIntStateOf(0) }
    val shuffleState = remember { mutableStateOf(false) }
    val accountLabelState = remember { mutableStateOf("") }

    val sponsorState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("sponsorblock", true))
    }

    val qualityState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getString("quality", "aac") ?: "aac")
    }

    // Playback extras ported from the desktop: autoplay (song radio when the
    // queue runs out), a sleep timer, playback speed, keep-screen-on, hiding
    // explicit songs and the podcasts library toggle. All persisted here and
    // re-applied to the core at launch.
    val autoplayState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("autoplay", false))
    }
    val keepScreenOnState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("keep_screen_on", false))
    }
    val hideExplicitState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("hide_explicit", false))
    }
    val restrictedState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("restricted", false))
    }
    val podcastsState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("podcasts", false))
    }
    val speedState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableFloatStateOf(prefs.getFloat("speed", 1f))
    }
    // Transpose in semitones (-12..+12), applied as the pitch multiplier.
    val transposeState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableFloatStateOf(prefs.getFloat("transpose", 0f))
    }
    // Smart shuffle: keep mixing songs like the current one into the queue.
    val smartShuffleState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("smart_shuffle", false))
    }
    val smartShuffledForState = remember { mutableStateOf<Set<String>>(emptySet()) }
    // Listen Together: the Rust room snapshot (JSON) this session polls.
    val jamActiveState = remember { mutableStateOf(false) }
    val jamIsHostState = remember { mutableStateOf(false) }
    val jamSnapshotState = remember { mutableStateOf("") }
    val jamCodeState = remember { mutableStateOf("") }
    val jamAppliedSeqState = remember { mutableStateOf<Set<Long>>(emptySet()) }
    // Gapless: build one timeline for the rest of the queue in playAt.
    val gaplessState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("gapless", false))
    }
    val gaplessActiveState = remember { mutableStateOf(false) }
    val timelineBaseState = remember { mutableIntStateOf(0) }
    // Animated cover background on the player.
    val animBgState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("anim_bg", true))
    }
    // Sleep timer: wall-clock deadline ms (0 = off), or pauses at track end.
    val sleepDeadlineState = remember { mutableLongStateOf(0L) }
    val sleepEndOfTrackState = remember { mutableStateOf(false) }
    val autoplayTriedState = remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    setRestrictedMode(restrictedState.value)
                    setPodcastsEnabled(podcastsState.value)
                }
            } catch (e: Exception) { }
        }
        onDispose { }
    }

    fun persistSetting(key: String, value: Boolean) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean(key, value).apply()
    }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future: ListenableFuture<MediaController> =
            MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                controllerState.value = try {
                    future.get()
                } catch (e: Exception) {
                    errorState.value = "Player failed to start: ${e.message}"
                    null
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            controllerState.value = null
            MediaController.releaseFuture(future)
        }
    }

    fun nextIndex(fromAutoAdvance: Boolean): Int? {
        val q = queueState.value
        val idx = indexState.value
        if (q.isEmpty() || idx < 0) return null
        if (shuffleState.value && q.size > 1) {
            var n = idx
            while (n == idx) n = Random.nextInt(q.size)
            return n
        }
        if (idx + 1 < q.size) return idx + 1
        // At the end of the queue: wrap only on a manual Next press, or on
        // auto-advance when repeat-all is on.
        return if (!fromAutoAdvance || repeatModeState.value == 1) 0 else null
    }

    val playAt: (Int, Boolean) -> Unit = remember {
        { index: Int, useHls: Boolean ->
            // Flush the previous track's watchtime before switching away.
            val prevId = currentTrackState.value.id
            val prevPos = controllerState.value?.currentPosition ?: 0L
            if (prevId.isNotBlank() && accountLabelState.value.isNotBlank()) {
                scope.launch {
                    try { withContext(Dispatchers.IO) { reportWatchtimeNow(prevId, prevPos / 1000.0, true) } } catch (e: Exception) { }
                }
            }
            val track = queueState.value.getOrNull(index)
            if (track != null) {
                indexState.value = index
                currentTrackState.value = track
                errorState.value = null
                isPlayingState.value = false
                playJobState.value?.cancel()
                playJobState.value = scope.launch {
                  try {
                    val controller = controllerState.value
                    if (controller == null) {
                        resolvingState.value = false
                        errorState.value = "Player is still starting, tap the track again in a moment."
                        return@launch
                    }
                    val artwork = track.thumbUrl.takeIf { it.isNotBlank() }?.let {
                        try { Uri.parse(it) } catch (e: Exception) { null }
                    }
                    val metadata = MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .apply { if (track.album.isNotBlank()) setAlbumTitle(track.album) }
                        .apply { if (artwork != null) setArtworkUri(artwork) }
                        .build()

                    gaplessActiveState.value = false
                    if (track.localUri != null) {
                        controller.setMediaItem(
                            MediaItem.Builder()
                                .setMediaId(track.id)
                                .setUri(Uri.parse(track.localUri))
                                .setMediaMetadata(metadata)
                                .build()
                        )
                        controller.prepare()
                        controller.play()
                        return@launch
                    }

                    if (gaplessState.value) {
                        // One timeline for the rest of the queue: registering
                        // each loopback proxy URL is instant (resolution is
                        // lazy), so the player can roll straight into the next
                        // song with no gap. Manual next/prev rebuild from the
                        // new index, which keeps that true after jumps too.
                        resolvingState.value = true
                        val items = withContext(Dispatchers.IO) {
                            val built = mutableListOf<MediaItem>()
                            val q = queueState.value
                            for (i in index until q.size) {
                                val t = q[i]
                                val art = t.thumbUrl.takeIf { it.isNotBlank() }?.let {
                                    try { Uri.parse(it) } catch (e: Exception) { null }
                                }
                                val meta = MediaMetadata.Builder()
                                    .setTitle(t.title)
                                    .setArtist(t.artist)
                                    .apply { if (t.album.isNotBlank()) setAlbumTitle(t.album) }
                                    .apply { if (art != null) setArtworkUri(art) }
                                    .build()
                                if (t.localUri != null) {
                                    built += MediaItem.Builder()
                                        .setMediaId(t.id)
                                        .setUri(Uri.parse(t.localUri))
                                        .setMediaMetadata(meta)
                                        .build()
                                } else {
                                    val url = if (useHls) startHlsProxy(t.id)
                                    else startStreamProxy(t.id, qualityState.value)
                                    if (url.isBlank()) {
                                        if (i == index) return@withContext emptyList<MediaItem>()
                                        continue
                                    }
                                    built += MediaItem.Builder()
                                        .setMediaId(t.id)
                                        .setUri(Uri.parse(url))
                                        .apply { if (useHls) setMimeType("application/x-mpegURL") }
                                        .setMediaMetadata(meta)
                                        .build()
                                }
                            }
                            built
                        }
                        resolvingState.value = false
                        if (items.isEmpty()) {
                            errorState.value = "Couldn't play \"${track.title}\": no stream available"
                            return@launch
                        }
                        timelineBaseState.value = index
                        gaplessActiveState.value = true
                        controller.setMediaItems(items, 0, 0L)
                        controller.prepare()
                        controller.play()
                        Log.i(PLAYER_TAG, "playing ${track.id} (${track.title}) gapless from index $index (${items.size} items)")
                        return@launch
                    }

                    // Hand ExoPlayer a loopback URL, not the googlevideo URL:
                    // the Rust proxy resolves and fetches in-process and
                    // retries with a fresh URL on an upstream 403, which a
                    // direct URL cannot survive (it is bound to the egress
                    // IP of the stack that resolved it). Registration is
                    // instant; resolution happens on the player's first
                    // request, shown as buffering.
                    resolvingState.value = true
                    val localUrl = withContext(Dispatchers.IO) {
                        if (useHls) startHlsProxy(track.id)
                        else startStreamProxy(track.id, qualityState.value)
                    }
                    resolvingState.value = false
                    if (localUrl.isBlank()) {
                        errorState.value = "Couldn't play \"${track.title}\": no stream available"
                        return@launch
                    }
                    controller.setMediaItem(
                        MediaItem.Builder()
                            .setMediaId(track.id)
                            .setUri(Uri.parse(localUrl))
                            .apply { if (useHls) setMimeType("application/x-mpegURL") }
                            .setMediaMetadata(metadata)
                            .build()
                    )
                    controller.prepare()
                    controller.play()
                    Log.i(PLAYER_TAG, "playing ${track.id} (${track.title}) via loopback proxy")
                  } catch (e: CancellationException) {
                    throw e
                  } catch (e: Exception) {
                    // Never let a failed play take the whole app down:
                    // surface it in the mini-player instead.
                    Log.e(PLAYER_TAG, "play failed for ${track.id}", e)
                    resolvingState.value = false
                    isPlayingState.value = false
                    errorState.value = "Couldn't play \"${track.title}\": ${e.message}"
                  }
                }
            }
        }
    }

    DisposableEffect(controllerState.value) {
        val controller = controllerState.value
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingState.value = isPlaying
                if (isPlaying) retriedIdState.value = null
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!gaplessActiveState.value) return
                val pos = controller?.currentMediaItemIndex ?: return
                val qi = timelineBaseState.value + pos
                val t = queueState.value.getOrNull(qi) ?: return
                indexState.value = qi
                currentTrackState.value = t
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBufferingState.value = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    // Sleep timer set to "end of track" stops here instead of advancing.
                    if (sleepEndOfTrackState.value) {
                        sleepEndOfTrackState.value = false
                        return
                    }
                    val next = nextIndex(fromAutoAdvance = true)
                    if (next != null) {
                        playAt(next, true)
                    } else if (autoplayState.value) {
                        // Queue ran out: continue with song radio, once per track.
                        val seed = currentTrackState.value
                        if (seed.localUri == null && autoplayTriedState.value != seed.id) {
                            autoplayTriedState.value = seed.id
                            scope.launch {
                                try {
                                    val page = withContext(Dispatchers.IO) { fetchRadio(seed.id) }
                                    val more = page.tracks.map { it.toItem() }.hideExplicitTracks(hideExplicitState.value)
                                    if (more.isNotEmpty()) {
                                        val at = queueState.value.size
                                        queueState.value = queueState.value + more
                                        playAt(at, true)
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) { }
                            }
                        }
                    }
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                repeatModeState.value = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> 2
                    Player.REPEAT_MODE_ALL -> 1
                    else -> 0
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val cause = error.cause
                val causeText = cause?.let { " (${it.javaClass.simpleName}: ${it.message})" } ?: ""
                val responseText = (cause as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)
                    ?.responseMessage?.takeIf { it.isNotBlank() }
                    ?.let { " | $it" } ?: ""
                val proxyText = try {
                    proxyLastError().takeIf { it.isNotBlank() }?.let { " | proxy: $it" } ?: ""
                } catch (e: Exception) {
                    ""
                }
                Log.e(
                    PLAYER_TAG,
                    "playback error code=${error.errorCode} ${error.errorCodeName} " +
                        "msg=${error.message}$causeText$responseText track=${currentTrackState.value.id} $proxyText"
                )
                errorState.value =
                    "Playback error ${error.errorCodeName}: ${error.message}$causeText$responseText$proxyText"
                // One automatic retry via the file path (HLS is the primary
                // path on Android; see playAt call sites).
                val track = currentTrackState.value
                if (retriedIdState.value != track.id && track.localUri == null && indexState.value >= 0) {
                    retriedIdState.value = track.id
                    Log.i(PLAYER_TAG, "retrying ${track.id} via file stream")
                    playAt(indexState.value, false)
                }
            }
        }
        controller?.addListener(listener)
        onDispose { controller?.removeListener(listener) }
    }

    LaunchedEffect(deepLinkUrl, deepLinkVideoId) {
        val url = deepLinkUrl ?: deepLinkVideoId?.let { "https://music.youtube.com/watch?v=$it" }
            ?: return@LaunchedEffect
        onDeepLinkHandled()
        try {
            val resolved = withContext(Dispatchers.IO) { resolveLink(url) }
            when (resolved.kind) {
                "song" -> {
                    val page = withContext(Dispatchers.IO) { fetchTrack(resolved.id) }
                    val item = page.tracks.firstOrNull()?.toItem()
                    if (item != null) {
                        queueState.value = listOf(item)
                        playAt(0, true)
                    } else {
                        errorState.value = page.error.takeIf { it.isNotBlank() } ?: "Track not found"
                    }
                }
                "album", "playlist", "artist" -> {
                    val label = when (resolved.kind) {
                        "album" -> "Album"
                        "artist" -> "Artist"
                        else -> "Playlist"
                    }
                    overlayCollection = Triple(label, resolved.id, resolved.kind)
                }
                else -> {
                    // Fall back to the old video-id-only path.
                    val id = resolved.id.takeIf { it.isNotBlank() } ?: deepLinkVideoId
                    if (id != null) {
                        val page = withContext(Dispatchers.IO) { fetchTrack(id) }
                        val item = page.tracks.firstOrNull()?.toItem()
                        if (item != null) {
                            queueState.value = listOf(item)
                            playAt(0, true)
                        } else {
                            errorState.value = resolved.error.ifBlank { page.error }.takeIf { it.isNotBlank() } ?: "Track not found"
                        }
                    } else {
                        errorState.value = resolved.error.takeIf { it.isNotBlank() } ?: "Link not recognised"
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorState.value = "Couldn't open link: ${e.message}"
        }
    }

    // Sleep timer deadline and playback speed, applied live.
    LaunchedEffect(sleepDeadlineState.value) {
        val deadline = sleepDeadlineState.value
        if (deadline > 0L) {
            delay((deadline - System.currentTimeMillis()).coerceAtLeast(0L))
            if (sleepDeadlineState.value == deadline) {
                sleepDeadlineState.value = 0L
                controllerState.value?.pause()
            }
        }
    }
    LaunchedEffect(speedState.value, transposeState.value, controllerState.value) {
        try {
            // Pitch multiplier for the transpose, record-style: at 1x speed a
            // semitone shift stays purely pitch, like the desktop's transpose.
            val pitch = Math.pow(2.0, transposeState.value / 12.0).toFloat()
            controllerState.value?.setPlaybackParameters(
                PlaybackParameters(speedState.value, pitch)
            )
        } catch (e: Exception) { }
    }
    // Smart shuffle: when it is on (and plain shuffle too, so picks are
    // varied), seed a few songs like the current one after it in the queue —
    // once per seed song. Insertion is right after the current index so the
    // mixes arrive soon; duplicates of what's queued are skipped.
    LaunchedEffect(currentTrackState.value.id, smartShuffleState.value) {
        val seed = currentTrackState.value
        if (!smartShuffleState.value || seed.localUri != null || seed.id.isBlank()) return@LaunchedEffect
        if (smartShuffledForState.value.contains(seed.id)) return@LaunchedEffect
        smartShuffledForState.value = smartShuffledForState.value + seed.id
        try {
            val page = withContext(Dispatchers.IO) { fetchRadio(seed.id) }
            val existing = queueState.value.map { it.id }.toSet()
            val fresh = page.tracks.map { it.toItem() }
                .hideExplicitTracks(hideExplicitState.value)
                .filter { !existing.contains(it.id) }
                .take(8)
            if (fresh.isNotEmpty()) {
                val at = (indexState.value + 1).coerceIn(0, queueState.value.size)
                val q = queueState.value.toMutableList()
                q.addAll(at, fresh)
                queueState.value = q
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { }
    }
    // Keep the screen on while the full player is up and music is playing.
    LaunchedEffect(showPlayerState.value, isPlayingState.value, keepScreenOnState.value) {
        val window = (context as? ComponentActivity)?.window ?: return@LaunchedEffect
        if (keepScreenOnState.value && showPlayerState.value && isPlayingState.value) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    // ListenBrainz "playing now" when a track starts (the listen itself is
    // sent by the player screen at the half-length / four-minute mark).
    LaunchedEffect(currentTrackState.value.id) {
        val t = currentTrackState.value
        if (t.localUri == null && t.id.isNotBlank()) {
            try {
                withContext(Dispatchers.IO) {
                    if (listenbrainzStatus().user.isNotBlank()) {
                        scrobbleNowPlaying(t.id, t.title, t.artist, t.album, parseDurationSecs(t.duration))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { }
        }
    }

    val onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit = { _, queue, index ->
        queueState.value = queue
        playAt(index, true)
    }

    fun togglePlayPause() {
        val controller = controllerState.value
        when {
            controller == null ->
                errorState.value = "Player is still starting, try again in a moment."
            indexState.value < 0 ->
                errorState.value = "Tap a song to play it."
            isPlayingState.value -> controller.pause()
            else -> controller.play()
        }
    }

    fun cycleRepeat() {
        val next = (repeatModeState.value + 1) % 3
        repeatModeState.value = next
        controllerState.value?.repeatMode =
            if (next == 2) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    /** Swipe-closing the mini player stops the song and clears the queue. */
    fun stopPlaybackAndClearQueue() {
        val prevId = currentTrackState.value.id
        val prevPos = controllerState.value?.currentPosition ?: 0L
        if (prevId.isNotBlank() && accountLabelState.value.isNotBlank()) {
            scope.launch {
                try { withContext(Dispatchers.IO) { reportWatchtimeNow(prevId, prevPos / 1000.0, true) } } catch (e: Exception) { }
            }
        }
        playJobState.value?.cancel()
        sleepDeadlineState.value = 0L
        sleepEndOfTrackState.value = false
        gaplessActiveState.value = false
        try { controllerState.value?.stop() } catch (e: Exception) { }
        try { controllerState.value?.clearMediaItems() } catch (e: Exception) { }
        if (jamActiveState.value) {
            jamActiveState.value = false
            jamCodeState.value = ""
            scope.launch { try { withContext(Dispatchers.IO) { jamLeave() } } catch (e: Exception) { } }
        }
        queueState.value = emptyList()
        indexState.value = -1
        currentTrackState.value = TrackItem("", "", "", "")
        isPlayingState.value = false
        isBufferingState.value = false
        resolvingState.value = false
        errorState.value = null
        showPlayerState.value = false
    }

    // Listen Together polling: drain the room snapshot, apply guest requests
    // as host, follow the host's queue/playback as guest.
    LaunchedEffect(jamActiveState.value) {
        if (!jamActiveState.value) return@LaunchedEffect
        while (true) {
            val snap = try {
                withContext(Dispatchers.IO) { jamPoll() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ""
            }
            if (snap.isNotBlank()) {
                jamSnapshotState.value = snap
                try {
                    val root = org.json.JSONObject(snap)
                    val isHost = root.optBoolean("isHost", false) && root.optString("you").isNotBlank()
                    jamIsHostState.value = isHost
                    if (isHost) {
                        val reqs = root.optJSONArray("requests") ?: org.json.JSONArray()
                        var applied = jamAppliedSeqState.value
                        var appliedAny = false
                        for (i in 0 until reqs.length()) {
                            val req = reqs.optJSONObject(i) ?: continue
                            val seq = req.optLong("seq")
                            if (applied.contains(seq)) continue
                            applied = applied + seq
                            appliedAny = true
                            val cmd = req.optJSONObject("cmd") ?: continue
                            when (cmd.optString("k")) {
                                "add" -> {
                                    val t = trackItemFromJson(cmd.optJSONObject("track") ?: org.json.JSONObject())
                                    if (t.id.isNotBlank()) queueState.value = queueState.value + t
                                }
                                "next" -> {
                                    val t = trackItemFromJson(cmd.optJSONObject("track") ?: org.json.JSONObject())
                                    if (t.id.isNotBlank()) {
                                        val at = (indexState.value + 1).coerceIn(0, queueState.value.size)
                                        val q = queueState.value.toMutableList()
                                        q.add(at, t)
                                        queueState.value = q
                                        if (cmd.optBoolean("now", false)) playAt(at, true)
                                    }
                                }
                                "toggle" -> togglePlayPause()
                                "skip" -> nextIndex(fromAutoAdvance = false)?.let { playAt(it, true) }
                                "prev" -> if (indexState.value > 0) playAt(indexState.value - 1, true)
                                "seek" -> controllerState.value?.seekTo(cmd.optLong("pos"))
                                "jump" -> {
                                    val idx = cmd.optInt("index")
                                    if (idx in queueState.value.indices) playAt(idx, true)
                                }
                            }
                        }
                        if (appliedAny) {
                            jamAppliedSeqState.value = applied
                            scope.launch { try { withContext(Dispatchers.IO) { jamClearRequests() } } catch (e: Exception) { } }
                        }
                    } else if (root.optBoolean("connected", false)) {
                        val st = root.optJSONObject("state")
                        val qarr = st?.optJSONArray("queue")
                        if (st != null && qarr != null && qarr.length() > 0) {
                            val items = (0 until qarr.length()).mapNotNull { qarr.optJSONObject(it) }
                                .map { trackItemFromJson(it) }
                                .filter { it.id.isNotBlank() }
                            if (items.isNotEmpty()) {
                                val idx = st.optInt("index").coerceIn(0, items.lastIndex)
                                val sameQueue = queueState.value.map { it.id } == items.map { it.id }
                                if (!sameQueue || currentTrackState.value.id != items[idx].id) {
                                    queueState.value = items
                                    playAt(idx, true)
                                } else {
                                    val ctrl = controllerState.value
                                    if (ctrl != null && indexState.value == idx) {
                                        val eff = st.optLong("posMs")
                                        if (kotlin.math.abs(eff - ctrl.currentPosition) > 3000L) ctrl.seekTo(eff)
                                        val shouldPlay = st.optBoolean("playing", false)
                                        if (shouldPlay && !ctrl.isPlaying) ctrl.play()
                                        else if (!shouldPlay && ctrl.isPlaying) ctrl.pause()
                                    }
                                }
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) { }
            }
            delay(700)
        }
    }

    // Host publishing: the room queue and playback, once a second.
    LaunchedEffect(jamActiveState.value, jamIsHostState.value) {
        if (!jamActiveState.value || !jamIsHostState.value) return@LaunchedEffect
        while (true) {
            try {
                val ctrl = controllerState.value
                val q = queueState.value
                val idx = indexState.value.coerceIn(0, maxOf(q.lastIndex, 0))
                val state = org.json.JSONObject()
                    .put("queue", org.json.JSONArray().apply { q.forEach { put(trackItemToJson(it)) } })
                    .put("index", idx)
                    .put("vid", q.getOrNull(idx)?.id ?: "")
                    .put("pos", ctrl?.currentPosition?.coerceAtLeast(0L) ?: 0L)
                    .put("playing", isPlayingState.value)
                    .put("by", org.json.JSONObject())
                    .put("owner", org.json.JSONObject())
                    .put("entries", org.json.JSONArray())
                    .put("playNow", false)
                    .put("guestWaiting", 5)
                withContext(Dispatchers.IO) { jamSendState(state.toString()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { }
            delay(1000)
        }
    }

    val currentTrack = currentTrackState.value
    val isPlaying = isPlayingState.value
    val isBuffering = isBufferingState.value || resolvingState.value
    val playbackError = errorState.value
    val showPlayer = showPlayerState.value
    val hasQueue = queueState.value.isNotEmpty() && indexState.value >= 0

    Scaffold(
        topBar = {
            AnimatedVisibility(
                visible = !showPlayer,
                enter = fadeIn(tween(250)),
                exit = fadeOut(tween(200))
            ) {
                TopAppBar(
                    title = { Text(text = currentTab.label, fontWeight = FontWeight.Bold) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = !showPlayer,
                enter = slideInVertically(tween(300)) { it } + fadeIn(tween(250)),
                exit = slideOutVertically(tween(300)) { it } + fadeOut(tween(200))
            ) {
                Column {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        Tab.entries.forEach { tab ->
                            val icon = when (tab) {
                                Tab.Home -> Icons.Default.Home
                                Tab.Search -> Icons.Default.Search
                                Tab.Library -> Icons.AutoMirrored.Filled.List
                                Tab.Jam -> Icons.Default.Group
                                Tab.Settings -> Icons.Default.Settings
                            }
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = showPlayer,
                transitionSpec = {
                    if (targetState) {
                        (slideInVertically(tween(380)) { it } + fadeIn(tween(300))) togetherWith
                            fadeOut(tween(200))
                    } else {
                        (fadeIn(tween(250)) + slideInVertically(tween(300)) { -it / 3 }) togetherWith
                            (slideOutVertically(tween(380)) { it } + fadeOut(tween(250)))
                    }
                },
                label = "showPlayer"
            ) { show ->
              if (show) {
                PlayerScreen(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    playbackError = playbackError,
                    controller = controllerState.value,
                    repeatMode = repeatModeState.value,
                    shuffle = shuffleState.value,
                    onClose = { showPlayerState.value = false },
                    onTogglePlay = { togglePlayPause() },
                    onNext = { nextIndex(fromAutoAdvance = false)?.let { playAt(it, true) } },
                    onPrev = { if (indexState.value > 0) playAt(indexState.value - 1, true) },
                    onCycleRepeat = { cycleRepeat() },
                    onToggleShuffle = { shuffleState.value = !shuffleState.value },
                    signedIn = accountLabelState.value.isNotBlank(),
                    onPlayQueue = onSelectTrack,
                    queue = queueState.value,
                    queueIndex = indexState.value,
                    onPlayIndex = { playAt(it, true) },
                    onClearUpcoming = {
                        val cur = currentTrackState.value
                        queueState.value = listOf(cur)
                        indexState.value = 0
                    },
                    showLyrics = showLyricsState.value,
                    onShowLyrics = { showLyricsState.value = it },
                    onOpenCollection = { title, id, kind -> overlayCollection = Triple(title, id, kind) },
                    sponsorEnabled = sponsorState.value,
                    playbackSpeed = speedState.value,
                    onSetSpeed = { speed ->
                        speedState.value = speed
                        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                            .edit().putFloat("speed", speed).apply()
                    },
                    transposeSemis = transposeState.value,
                    onSetTranspose = { semis ->
                        transposeState.value = semis
                        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                            .edit().putFloat("transpose", semis).apply()
                    },
                    smartShuffle = smartShuffleState.value,
                    animBg = animBgState.value,
                    onToggleSmartShuffle = {
                        val on = !smartShuffleState.value
                        smartShuffleState.value = on
                        if (on) shuffleState.value = true
                        persistSetting("smart_shuffle", on)
                    },
                    sleepMinutes = when {
                        sleepEndOfTrackState.value -> -1
                        sleepDeadlineState.value > 0L -> ((sleepDeadlineState.value - System.currentTimeMillis() + 59999L) / 60000L).toInt().coerceAtLeast(1)
                        else -> 0
                    },
                    onSetSleep = { minutes ->
                        if (minutes == -1) {
                            sleepEndOfTrackState.value = true
                            sleepDeadlineState.value = 0L
                        } else if (minutes > 0) {
                            sleepEndOfTrackState.value = false
                            sleepDeadlineState.value = System.currentTimeMillis() + minutes * 60_000L
                        } else {
                            sleepEndOfTrackState.value = false
                            sleepDeadlineState.value = 0L
                        }
                    },
                    onRemoveFromQueue = { index ->
                        val q = queueState.value.toMutableList()
                        if (index in q.indices && index != indexState.value) {
                            q.removeAt(index)
                            queueState.value = q
                            if (index < indexState.value) indexState.value = indexState.value - 1
                        }
                    },
                    onMoveInQueue = { from, to ->
                        val q = queueState.value.toMutableList()
                        if (from in q.indices && to in q.indices && from != to) {
                            val item = q.removeAt(from)
                            q.add(to, item)
                            queueState.value = q
                            val cur = indexState.value
                            indexState.value = when {
                                cur == from -> to
                                from < cur && to >= cur -> cur - 1
                                from > cur && to <= cur -> cur + 1
                                else -> cur
                            }
                        }
                    }
                )
            } else {
                when (currentTab) {
                    Tab.Home -> HomeScreen(signedIn = accountLabelState.value.isNotBlank(), hideExplicit = hideExplicitState.value, onSelectTrack = onSelectTrack)
                    Tab.Search -> SearchScreen(signedIn = accountLabelState.value.isNotBlank(), hideExplicit = hideExplicitState.value, onSelectTrack = onSelectTrack)
                    Tab.Library -> LibraryScreen(
                        signedIn = accountLabelState.value.isNotBlank(),
                        hideExplicit = hideExplicitState.value,
                        podcastsOn = podcastsState.value,
                        onSelectTrack = onSelectTrack,
                        onOpenSettings = { currentTab = Tab.Settings }
                    )
                    Tab.Jam -> JamScreen(
                        snapshotJson = jamSnapshotState.value,
                        roomCode = jamCodeState.value,
                        initialName = accountLabelState.value,
                        currentTrack = currentTrackState.value.takeIf { queueState.value.isNotEmpty() },
                        onCreate = { name ->
                            scope.launch {
                                val res = withContext(Dispatchers.IO) { jamCreateRoom(name) }
                                try {
                                    val obj = org.json.JSONObject(res)
                                    if (obj.optString("error").isBlank()) {
                                        jamAppliedSeqState.value = emptySet()
                                        jamCodeState.value = obj.optString("code")
                                        jamActiveState.value = true
                                    }
                                } catch (e: Exception) { }
                            }
                        },
                        onJoin = { code, name ->
                            scope.launch {
                                val res = withContext(Dispatchers.IO) { jamJoinRoom(code, name) }
                                try {
                                    val obj = org.json.JSONObject(res)
                                    if (obj.optString("error").isBlank()) {
                                        jamAppliedSeqState.value = emptySet()
                                        jamCodeState.value = obj.optString("code")
                                        jamActiveState.value = true
                                    } else {
                                        jamSnapshotState.value = org.json.JSONObject()
                                            .put("connected", false)
                                            .put("closed", obj.optString("error"))
                                            .toString()
                                    }
                                } catch (e: Exception) { }
                            }
                        },
                        onLeave = {
                            jamActiveState.value = false
                            jamCodeState.value = ""
                            scope.launch { try { withContext(Dispatchers.IO) { jamLeave() } } catch (e: Exception) { } }
                        },
                        onRequest = { cmdJson ->
                            scope.launch {
                                try { withContext(Dispatchers.IO) { uniffi.ytm_core.jamRequest(cmdJson) } } catch (e: Exception) { }
                            }
                        },
                        onSetControl = { on, queue ->
                            scope.launch {
                                try { withContext(Dispatchers.IO) { jamSetControl(on, queue) } } catch (e: Exception) { }
                            }
                        }
                    )
                    Tab.Settings -> SettingsScreen(
                        sponsorEnabled = sponsorState.value,
                        onSponsorChange = { on ->
                            sponsorState.value = on
                            persistSetting("sponsorblock", on)
                        },
                        quality = qualityState.value,
                        onQualityChange = { q ->
                            qualityState.value = q
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putString("quality", q).apply()
                        },
                        accountLabel = accountLabelState.value,
                        onAccountChange = { accountLabelState.value = it },
                        onOpenLibrary = { currentTab = Tab.Library },
                        autoplay = autoplayState.value,
                        onAutoplayChange = { on -> autoplayState.value = on; persistSetting("autoplay", on) },
                        keepScreenOn = keepScreenOnState.value,
                        onKeepScreenOnChange = { on -> keepScreenOnState.value = on; persistSetting("keep_screen_on", on) },
                        hideExplicit = hideExplicitState.value,
                        onHideExplicitChange = { on -> hideExplicitState.value = on; persistSetting("hide_explicit", on) },
                        restricted = restrictedState.value,
                        onRestrictedChange = { on ->
                            restrictedState.value = on
                            persistSetting("restricted", on)
                            scope.launch { try { withContext(Dispatchers.IO) { setRestrictedMode(on) } } catch (e: Exception) { } }
                        },
                        podcastsOn = podcastsState.value,
                        onPodcastsChange = { on ->
                            podcastsState.value = on
                            persistSetting("podcasts", on)
                            scope.launch { try { withContext(Dispatchers.IO) { setPodcastsEnabled(on) } } catch (e: Exception) { } }
                        },
                        themeMode = themeMode,
                        accentHex = accentHex,
                        onThemeChange = onThemeChange,
                        gapless = gaplessState.value,
                        onGaplessChange = { on -> gaplessState.value = on; persistSetting("gapless", on) },
                        animBg = animBgState.value,
                        onAnimBgChange = { on -> animBgState.value = on; persistSetting("anim_bg", on) },
                        themeId = themeId,
                        themeOptions = themeOptions,
                        onThemeIdChange = onThemeIdChange
                    )
                }
              }
            }
            overlayCollection?.let { (oTitle, oId, oKind) ->
                CollectionScreen(
                    title = oTitle,
                    id = oId,
                    kind = oKind,
                    signedIn = accountLabelState.value.isNotBlank(),
                    hideExplicit = hideExplicitState.value,
                    onSelectTrack = onSelectTrack,
                    onBack = { overlayCollection = null },
                    onOpenCollection = { t, i, k -> overlayCollection = Triple(t, i, k) }
                )
            }
            // Mini Player: a floating glass card over the page content
            // (bottom of the content area, above the NavigationBar), shown
            // only while a song is queued/playing. Swipe it away to stop.
            AnimatedVisibility(
                visible = hasQueue && !showPlayer,
                enter = slideInVertically(tween(300)) { it } + fadeIn(tween(250)),
                exit = slideOutVertically(tween(300)) { it } + fadeOut(tween(200)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart || value == SwipeToDismissBoxValue.StartToEnd) {
                            stopPlaybackAndClearQueue()
                            true
                        } else {
                            false
                        }
                    }
                )
                SwipeToDismissBox(
                    state = dismissState,
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f))
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close player",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    // Translucent surface only: the page content behind the card
                    // shows through, rather than a blurred copy of the cover.
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.32f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = hasQueue) { showPlayerState.value = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncThumb(
                        currentTrack.thumbUrl,
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MarqueeText(
                            text = currentTrack.title,
                            style = MaterialTheme.typography.titleSmall.copy(lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MarqueeText(
                            text = when {
                                playbackError != null -> playbackError
                                resolvingState.value -> "Finding a stream..."
                                isBufferingState.value -> "Buffering..."
                                else -> currentTrack.artist
                            },
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp),
                            color = if (playbackError != null) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(enabled = hasQueue && currentTrack.localUri == null) {
                                showPlayerState.value = true
                                showLyricsState.value = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Article,
                            contentDescription = "Lyrics",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBuffering && hasQueue) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                            }
                        }
                    }
                }
            }
        }
    }

    // If the activity was recreated while the service kept playing, adopt
    // the service's current item so the mini-player doesn't show the demo
    // track while music is audibly playing.
    LaunchedEffect(controllerState.value) {
        val controller = controllerState.value ?: return@LaunchedEffect
        val item = controller.currentMediaItem
        if (item != null && indexState.value < 0) {
            val meta = item.mediaMetadata
            val restored = TrackItem(
                id = item.mediaId,
                title = meta.title?.toString() ?: "Unknown title",
                artist = meta.artist?.toString() ?: "",
                duration = if (controller.duration > 0) fmtMs(controller.duration) else "",
                thumbUrl = meta.artworkUri?.toString() ?: "",
                album = meta.albumTitle?.toString() ?: ""
            )
            queueState.value = listOf(restored)
            indexState.value = 0
            currentTrackState.value = restored
            isPlayingState.value = controller.isPlaying
        }
    }

    BackHandler(enabled = showPlayerState.value) {
        showPlayerState.value = false
    }

    LaunchedEffect(currentTrackState.value.id) {
        showLyricsState.value = false
    }

    LaunchedEffect(Unit) {
        accountLabelState.value = try {
            withContext(Dispatchers.IO) { accountStatus().label }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(PLAYER_TAG, "account load failed", e)
            ""
        }
    }
}

private enum class PlayerPage { Main, Lyrics, Related, Queue, Comments, Credits }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    track: TrackItem,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    controller: MediaController?,
    repeatMode: Int,
    shuffle: Boolean,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    signedIn: Boolean,
    onPlayQueue: (TrackItem, List<TrackItem>, Int) -> Unit,
    queue: List<TrackItem>,
    queueIndex: Int,
    onPlayIndex: (Int) -> Unit,
    onClearUpcoming: () -> Unit,
    showLyrics: Boolean,
    onShowLyrics: (Boolean) -> Unit,
    onOpenCollection: (String, String, String) -> Unit,
    sponsorEnabled: Boolean,
    playbackSpeed: Float = 1f,
    onSetSpeed: (Float) -> Unit = {},
    transposeSemis: Float = 0f,
    onSetTranspose: (Float) -> Unit = {},
    smartShuffle: Boolean = false,
    onToggleSmartShuffle: () -> Unit = {},
    sleepMinutes: Int = 0,
    onSetSleep: (Int) -> Unit = {},
    onRemoveFromQueue: (Int) -> Unit = {},
    onMoveInQueue: (Int, Int) -> Unit = { _, _ -> },
    animBg: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var positionMs by remember(track.id) { mutableLongStateOf(0L) }
    var durationMs by remember(track.id) { mutableLongStateOf(0L) }
    var scrubMs by remember(track.id) { mutableStateOf<Float?>(null) }

    var sponsorSegs by remember(track.id) { mutableStateOf<List<CoreSegment>>(emptyList()) }
    var heatmapData by remember(track.id) { mutableStateOf<CoreHeatmap?>(null) }
    var skippedSegs by remember(track.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var lastReportWall by remember(track.id) { mutableLongStateOf(0L) }
    // A-B repeat points (ms) and the ListenBrainz listen for this play.
    var abPointA by remember(track.id) { mutableStateOf<Long?>(null) }
    var abPointB by remember(track.id) { mutableStateOf<Long?>(null) }
    var scrobbled by remember(track.id) { mutableStateOf(false) }
    var playedStartedUnix by remember(track.id) { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(controller, track.id) {
        while (true) {
            controller?.let { c ->
                if (c.duration > 0) durationMs = c.duration
                positionMs = c.currentPosition.coerceAtLeast(0L)
                if (c.isPlaying) {
                    // A-B repeat: jump back to A when B is passed.
                    val a = abPointA
                    val b = abPointB
                    if (a != null && b != null && b > a && positionMs >= b) {
                        c.seekTo(a)
                    }
                    // ListenBrainz: one listen at half the song or four
                    // minutes, whichever comes first (songs spooler than
                    // 30 s never count).
                    if (!scrobbled && durationMs >= 30_000L && positionMs > 0) {
                        val mark = minOf(durationMs / 2, 240_000L)
                        if (positionMs >= mark) {
                            scrobbled = true
                            val started = playedStartedUnix - positionMs / 1000L
                            val t = track
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        if (listenbrainzStatus().user.isNotBlank()) {
                                            scrobbleListen(t.id, t.title, t.artist, t.album, durationMs / 1000L, started)
                                        }
                                    }
                                } catch (e: Exception) { }
                            }
                        }
                    }
                    if (sponsorEnabled && sponsorSegs.isNotEmpty()) {
                        val posSec = positionMs / 1000.0
                        val durSec = durationMs / 1000.0
                        sponsorSegs.forEachIndexed { si, seg ->
                            val fits = seg.videoDuration <= 0.0 || (durSec > 0 && kotlin.math.abs(seg.videoDuration - durSec) < 3.0)
                            if (fits && posSec >= seg.start && posSec < seg.end && !skippedSegs.contains(si)) {
                                skippedSegs = skippedSegs + si
                                c.seekTo(seg.end.toLong() * 1000L + 100L)
                            }
                        }
                    }
                    if (signedIn) {
                        val nowWall = System.currentTimeMillis()
                        if (nowWall - lastReportWall >= 10000L) {
                            lastReportWall = nowWall
                            val idCopy = track.id
                            val posCopy = positionMs
                            scope.launch {
                                try { withContext(Dispatchers.IO) { reportWatchtimeNow(idCopy, posCopy / 1000.0, false) } } catch (e: Exception) { }
                            }
                        }
                    }
                }
            }
            delay(50)
        }
    }

    var showRelated by remember(track.id) { mutableStateOf(false) }
    var rating by remember(track.id) { mutableStateOf("none") }
    var savedToLibrary by remember(track.id) { mutableStateOf<Boolean?>(null) }
    var actionError by remember(track.id) { mutableStateOf<String?>(null) }
    var radioBusy by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(track.id, signedIn) {
        if (signedIn && track.localUri == null) {
            try {
                rating = withContext(Dispatchers.IO) { songRating(track.id) }
                if (rating.startsWith("error:")) rating = "none"
                savedToLibrary = when (withContext(Dispatchers.IO) { songInLibrary(track.id) }) {
                    1L -> true
                    0L -> false
                    else -> null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                rating = "none"
            }
        } else {
            rating = "none"
            savedToLibrary = null
        }
    }

    var downloadProgress by remember(track.id) { mutableStateOf<Float?>(null) }
    var downloadError by remember(track.id) { mutableStateOf<String?>(null) }
    var downloaded by remember(track.id) { mutableStateOf(Downloads.isDownloaded(context, track.id)) }

    LaunchedEffect(track.id, sponsorEnabled, signedIn) {
        if (track.localUri == null) {
            if (sponsorEnabled) {
                try {
                    sponsorSegs = withContext(Dispatchers.IO) { sponsorSegments(track.id).segments }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    sponsorSegs = emptyList()
                }
            } else {
                sponsorSegs = emptyList()
            }
            try {
                heatmapData = withContext(Dispatchers.IO) { heatmap(track.id) }.takeIf { it.points.isNotEmpty() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                heatmapData = null
            }
            if (signedIn) {
                try { withContext(Dispatchers.IO) { reportPlayStart(track.id) } } catch (e: Exception) { }
            }
        }
    }
    var showQueue by remember(track.id) { mutableStateOf(false) }
    var showMenu by remember(track.id) { mutableStateOf(false) }
    var showSleepDialog by remember(track.id) { mutableStateOf(false) }
    var showSpeedDialog by remember(track.id) { mutableStateOf(false) }
    var showTransposeDialog by remember(track.id) { mutableStateOf(false) }
    var showAddToPlaylist by remember(track.id) { mutableStateOf(false) }
    var showComments by remember(track.id) { mutableStateOf(false) }
    var showCredits by remember(track.id) { mutableStateOf(false) }
    var previewSources by remember(track.id) { mutableStateOf<List<CoreLyricSource>?>(null) }
    var previewTried by remember(track.id) { mutableStateOf(false) }
    var previewDone by remember(track.id) { mutableStateOf(false) }
    // Animated cover background (shared thumbnail cache with AsyncThumb).
    var bgBitmap by remember(track.thumbUrl) { mutableStateOf(ThumbCache.map[track.thumbUrl]) }
    LaunchedEffect(track.thumbUrl) {
        val url = track.thumbUrl
        if (animBg && url.isNotBlank() && bgBitmap == null) {
            bgBitmap = withContext(Dispatchers.IO) {
                ThumbCache.map[url] ?: try {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also {
                        ThumbCache.map[url] = it
                    }
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
    val bgPulse by rememberInfiniteTransition(label = "coverBg").animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse),
        label = "coverBgPulse"
    )

    val onDownloadClick: () -> Unit = {
        if (!downloaded && downloadProgress == null && track.localUri == null) {
            downloadError = null
            scope.launch {
                val err = Downloads.download(context, track) { downloadProgress = it }
                downloadProgress = null
                if (err == null) downloaded = true else downloadError = err
            }
        }
    }

    LaunchedEffect(track.id) {
        if (track.localUri == null && !previewTried) {
            previewTried = true
            try {
                previewSources = fetchLyricsFor(track, durationMs).sources
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                previewSources = emptyList()
            }
            previewDone = true
        }
    }

    val shownPosition = (scrubMs ?: positionMs.toFloat())
    val sliderMax = durationMs.toFloat().coerceAtLeast(1f)

    BackHandler(enabled = showLyrics) { onShowLyrics(false) }
    BackHandler(enabled = showRelated) { showRelated = false }
    BackHandler(enabled = showQueue) { showQueue = false }
    BackHandler(enabled = showComments) { showComments = false }
    BackHandler(enabled = showCredits) { showCredits = false }

    val playerScroll = rememberScrollState()

    val playerPage = when {
        showComments -> PlayerPage.Comments
        showCredits -> PlayerPage.Credits
        showQueue -> PlayerPage.Queue
        showRelated -> PlayerPage.Related
        showLyrics -> PlayerPage.Lyrics
        else -> PlayerPage.Main
    }
    AnimatedContent(
        targetState = playerPage,
        transitionSpec = {
            (fadeIn(tween(300)) + slideInHorizontally(tween(380)) { it / 3 }) togetherWith
                (fadeOut(tween(220)) + slideOutHorizontally(tween(380)) { -it / 3 })
        },
        label = "playerPages"
    ) { page ->
        when (page) {
            PlayerPage.Comments -> CommentsPage(
                track = track,
                signedIn = signedIn,
                onClose = { showComments = false }
            )
            PlayerPage.Credits -> CreditsPage(
                track = track,
                onClose = { showCredits = false }
            )
            PlayerPage.Queue -> QueuePage(
                queue = queue,
                currentIndex = queueIndex,
                isPlaying = isPlaying,
                onClose = { showQueue = false },
                onPlayIndex = { idx ->
                    showQueue = false
                    onPlayIndex(idx)
                },
                onClearUpcoming = onClearUpcoming,
                onRemove = onRemoveFromQueue,
                onMove = onMoveInQueue
            )
            PlayerPage.Related -> RelatedPage(
                track = track,
                signedIn = signedIn,
                onClose = { showRelated = false },
                onPlayQueue = onPlayQueue
            )
            PlayerPage.Lyrics -> LyricsPage(
                track = track,
                positionMs = positionMs,
                durationMs = durationMs,
                initialSources = previewSources,
                isPlaying = isPlaying,
                onClose = { onShowLyrics(false) },
                onSeek = { controller?.seekTo(it) },
                onTogglePlay = onTogglePlay,
                onPrev = onPrev,
                onNext = onNext,
                downloaded = downloaded,
                downloadProgress = downloadProgress,
                onDownloadClick = onDownloadClick,
                onOpenRelated = { showRelated = true }
            )
            PlayerPage.Main -> {
    val bgColor = MaterialTheme.colorScheme.background
    val bmp = if (animBg) bgBitmap else null
    val pulse = bgPulse
    Column(modifier = Modifier.fillMaxSize().verticalScroll(playerScroll).padding(20.dp).drawBehind {
        if (bmp != null) {
            val coverScale = maxOf(size.width / bmp.width, size.height / bmp.height) * pulse
            withTransform({
                translate(size.width / 2f, size.height / 2f)
                scale(coverScale, coverScale)
                translate(-bmp.width / 2f, -bmp.height / 2f)
            }) {
                drawImage(bmp, alpha = 0.5f)
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        bgColor.copy(alpha = 0.62f),
                        bgColor.copy(alpha = 0.88f),
                        bgColor
                    ),
                    startY = 0f,
                    endY = size.height
                )
            )
        }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.size(44.dp).clickable { onClose() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ExpandMore, contentDescription = "Minimise player")
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Now Playing",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "ym-port",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (track.artistId.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("View artist") },
                            onClick = {
                                showMenu = false
                                onOpenCollection(track.artist, track.artistId, "artist")
                            }
                        )
                    }
                    if (track.albumId.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("View album") },
                            onClick = {
                                showMenu = false
                                onOpenCollection(track.album, track.albumId, "album")
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Comments") },
                        onClick = {
                            showMenu = false
                            showComments = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Song info") },
                        onClick = {
                            showMenu = false
                            showCredits = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to playlist") },
                        onClick = {
                            showMenu = false
                            if (!signedIn) actionError = "Sign in (Settings) to manage playlists" else showAddToPlaylist = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (sleepMinutes > 0) "Sleep timer (${sleepMinutes} min left)" else if (sleepMinutes == -1) "Sleep timer (end of track)" else "Sleep timer") },
                        onClick = {
                            showMenu = false
                            showSleepDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Playback speed (${playbackSpeed}x)") },
                        onClick = {
                            showMenu = false
                            showSpeedDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                when {
                                    transposeSemis > 0f -> "Transpose (+${transposeSemis.toInt()} semitones)"
                                    transposeSemis < 0f -> "Transpose (${transposeSemis.toInt()} semitones)"
                                    else -> "Transpose"
                                }
                            )
                        },
                        onClick = {
                            showMenu = false
                            showTransposeDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (smartShuffle) "Smart shuffle: on" else "Smart shuffle") },
                        onClick = {
                            showMenu = false
                            onToggleSmartShuffle()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                when {
                                    abPointA == null -> "A-B repeat: set point A"
                                    abPointB == null -> "A-B repeat: set point B"
                                    else -> "A-B repeat: clear (${fmtMs(abPointA!!)}–${fmtMs(abPointB!!)})"
                                }
                            )
                        },
                        onClick = {
                            showMenu = false
                            when {
                                abPointA == null -> abPointA = positionMs
                                abPointB == null -> abPointB = positionMs
                                else -> {
                                    abPointA = null
                                    abPointB = null
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset custom lyrics") },
                        onClick = {
                            showMenu = false
                            scope.launch {
                                val err = withContext(Dispatchers.IO) { clearCustomLyrics(track.id) }
                                if (err.isBlank()) {
                                    previewSources = emptyList()
                                    previewTried = false
                                    actionError = null
                                } else actionError = err
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        onClick = {
                            showMenu = false
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}\nhttps://music.youtube.com/watch?v=${track.id}")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share"))
                        }
                    )
                }
            }
        }
        if (showSleepDialog) {
            RadioChoiceDialog(
                title = "Sleep timer",
                options = listOf(0 to "Off", 10 to "10 minutes", 15 to "15 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "60 minutes", -1 to "End of track"),
                selected = sleepMinutes,
                onPick = {
                    onSetSleep(it)
                    showSleepDialog = false
                },
                onDismiss = { showSleepDialog = false }
            )
        }
        if (showSpeedDialog) {
            RadioChoiceDialog(
                title = "Playback speed",
                options = listOf(0.5f to "0.5x", 0.75f to "0.75x", 1f to "1x (normal)", 1.25f to "1.25x", 1.5f to "1.5x", 2f to "2x"),
                selected = playbackSpeed,
                onPick = {
                    onSetSpeed(it)
                    showSpeedDialog = false
                },
                onDismiss = { showSpeedDialog = false }
            )
        }
        if (showTransposeDialog) {
            RadioChoiceDialog(
                title = "Transpose (semitones)",
                options = (-12..12).map { semis ->
                    semis.toFloat() to when (semis) {
                        0 -> "0 (original pitch)"
                        else -> if (semis > 0) "+$semis semitones" else "$semis semitones"
                    }
                },
                selected = transposeSemis,
                onPick = {
                    onSetTranspose(it)
                    showTransposeDialog = false
                },
                onDismiss = { showTransposeDialog = false }
            )
        }
        if (showAddToPlaylist) {
            AddToPlaylistDialog(
                trackId = track.id,
                onDismiss = { showAddToPlaylist = false },
                onResult = { err ->
                    showAddToPlaylist = false
                    if (err != null) actionError = err
                }
            )
        }
        if (abPointA != null && abPointB != null) {
            Text(
                "A-B repeat ${fmtMs(abPointA!!)} – ${fmtMs(abPointB!!)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shrink = (playerScroll.value / 240f).coerceIn(0f, 1f)
            val coverSize = maxWidth * (1f - shrink) + 132.dp * shrink
            AsyncThumb(
                track.thumbUrl,
                Modifier.size(coverSize).clip(RoundedCornerShape(12.dp))
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarqueeText(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall.copy(lineHeight = 28.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.localUri == null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { onShowLyrics(true) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Article, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Lyrics", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
                MarqueeText(
                    text = track.artist + if (track.album.isNotBlank()) " · ${track.album}" else "",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape)
                    .clickable {
                        if (!signedIn) {
                            actionError = "Sign in (Settings) to like songs"
                        } else {
                            val target = rating != "like"
                            scope.launch {
                                val err = withContext(Dispatchers.IO) { setLike(track.id, target) }
                                if (err.isBlank()) { rating = if (target) "like" else "none"; actionError = null }
                                else actionError = err
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (rating == "like") Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (rating == "like") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (playbackError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(playbackError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        heatmapData?.let { hm ->
            val heatPrimary = MaterialTheme.colorScheme.primary
            Spacer(modifier = Modifier.height(6.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(22.dp)) {
                val n = hm.points.size
                val step = size.width / n
                hm.points.forEachIndexed { i, p ->
                    val v = p.coerceIn(0f, 1f)
                    val h = size.height * (0.2f + 0.8f * v)
                    drawRect(
                        color = heatPrimary.copy(alpha = 0.25f + 0.75f * v),
                        topLeft = Offset(i * step, size.height - h),
                        size = Size(step.coerceAtLeast(1f), h)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Slider(
            value = shownPosition.coerceIn(0f, sliderMax),
            onValueChange = { scrubMs = it },
            onValueChangeFinished = {
                scrubMs?.let { controller?.seekTo(it.toLong()) }
                scrubMs = null
            },
            valueRange = 0f..sliderMax,
            enabled = controller != null && durationMs > 0,
            thumb = {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier.height(4.dp)
                )
            }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtMs(shownPosition.toLong()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(fmtMs(durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleShuffle) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onPrev) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(72.dp)) {
                if (isBuffering) {
                    CircularProgressIndicator()
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                        contentDescription = "Play/Pause",
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (repeatMode == 2) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = if (repeatMode != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDownloadClick,
                enabled = track.localUri == null && !downloaded && downloadProgress == null
            ) {
                if (downloadProgress != null) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp))
                } else {
                    Icon(
                        if (downloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "Download",
                        tint = if (downloaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = {
                if (!signedIn) {
                    actionError = "Sign in (Settings) to dislike songs"
                } else {
                    scope.launch {
                        val err = withContext(Dispatchers.IO) {
                            if (rating == "dislike") setLike(track.id, false) else setDislike(track.id)
                        }
                        if (err.isBlank()) { rating = if (rating == "dislike") "none" else "dislike"; actionError = null }
                        else actionError = err
                    }
                }
            }) {
                Icon(
                    Icons.Default.ThumbDown,
                    contentDescription = "Dislike",
                    tint = if (rating == "dislike") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = {
                if (!signedIn) {
                    actionError = "Sign in (Settings) to save songs"
                } else {
                    val target = savedToLibrary != true
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { saveSongToLibrary(track.id, target) }
                        if (err.isBlank()) { savedToLibrary = target; actionError = null }
                        else actionError = err
                    }
                }
            }) {
                Icon(
                    if (savedToLibrary == true) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Save to library",
                    tint = if (savedToLibrary == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                enabled = !radioBusy && track.localUri == null,
                onClick = {
                    radioBusy = true
                    actionError = null
                    scope.launch {
                        try {
                            val page = withContext(Dispatchers.IO) { fetchRadio(track.id) }
                            val tracks = page.tracks.map { it.toItem() }
                            if (tracks.isEmpty()) {
                                actionError = page.error.takeIf { it.isNotBlank() } ?: "Radio returned no songs"
                            } else {
                                onPlayQueue(tracks[0], tracks, 0)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            actionError = e.message ?: "radio failed"
                        }
                        radioBusy = false
                    }
                }
            ) {
                if (radioBusy) CircularProgressIndicator(modifier = Modifier.size(22.dp))
                else Icon(Icons.Default.Radio, contentDescription = "Start radio", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { showRelated = true }) {
                Icon(Icons.Default.Album, contentDescription = "Related", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (actionError != null) {
            Text(actionError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (downloadError != null) {
            Text(downloadError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (track.localUri == null) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable { onShowLyrics(true) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Synced Lyrics",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.OpenInFull, contentDescription = "Open full lyrics", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full Screen", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val preview = previewSources?.firstOrNull()
                    if (preview == null) {
                        Text(
                            if (previewDone) "Lyrics not available for this song" else "Loading lyrics…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        val pIdx = if (preview.sync != "none") preview.lines.indexOfLast { it.startMs <= positionMs } else 0
                        AnimatedContent(
                            targetState = pIdx,
                            transitionSpec = {
                                (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 3 }) togetherWith
                                    (fadeOut(tween(250)) + slideOutVertically(tween(250)) { -it / 3 })
                            },
                            label = "lyricPreview"
                        ) { idx ->
                            Column {
                                listOf(idx - 1).forEach { pi ->
                                    val pl = preview.lines.getOrNull(pi)
                                    if (pl != null && !pl.instrumental) {
                                        Text(pl.text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                }
                                val curLine = preview.lines.getOrNull(idx)
                                if (curLine != null) {
                                    if (curLine.instrumental) {
                                        val nextStart = preview.lines.getOrNull(idx + 1)?.startMs ?: curLine.endMs
                                        val span = (nextStart - curLine.startMs).toFloat()
                                        val fill = if (span > 0) ((positionMs - curLine.startMs).toFloat() / span).coerceIn(0f, 1f) else 1f
                                        InstrumentalNotes(progress = fill)
                                    } else {
                                        Text(curLine.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                val nl = preview.lines.getOrNull(idx + 1)
                                if (nl != null && !nl.instrumental) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(nl.text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (queue.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = { showQueue = true }) {
                    Icon(Icons.Default.QueueMusic, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Queue (${queue.size})")
                }
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}\nhttps://music.youtube.com/watch?v=${track.id}")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share"))
                }) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
            }
        }
    }
}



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

/** Song credits ("View song credits"): role + names rows. */
@Composable
fun CreditsPage(track: TrackItem, onClose: () -> Unit) {
    var items by remember(track.id) { mutableStateOf<List<CoreCredit>?>(null) }
    var error by remember(track.id) { mutableStateOf<String?>(null) }

    BackHandler { onClose() }

    LaunchedEffect(track.id) {
        try {
            val res = withContext(Dispatchers.IO) { fetchCredits(track.id) }
            items = res.items
            error = res.error.takeIf { it.isNotBlank() }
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
                Text("Song info", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(track.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val list = items
        when {
            list == null && error == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null && list.isNullOrEmpty() -> Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            list.isNullOrEmpty() -> Text("No credits for this song.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(list) { row ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(row.role, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(row.names, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}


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

private fun parseDurationSecs(duration: String): Long {
    val parts = duration.trim().split(":")
    if (parts.size !in 1..2) return 0L
    val secs = parts.getOrNull(parts.size - 1)?.toLongOrNull() ?: return 0L
    val mins = if (parts.size == 2) parts[0].toLongOrNull() ?: 0L else 0L
    return mins * 60 + secs
}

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
                        TextButton(onClick = onClearUpcoming) { Text("Bersihkan") }
                    }
                }
                items(upcoming) { idx ->
                    val t = queue[idx]
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onPlayIndex(idx) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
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

suspend fun fetchLyricsFor(track: TrackItem, durationMs: Long): CoreLyricsSet {
    val secs = parseDurationSecs(track.duration).takeIf { it > 0 }
        ?: (durationMs / 1000).takeIf { it > 0 } ?: 0L
    return withContext(Dispatchers.IO) {
        getLyricsSet(track.id, track.title, track.artist, track.album, secs)
    }
}

/** Three music notes that fill left-to-right with the fraction of an
 *  instrumental gap that has elapsed — the desktop player's gap indicator. */
@Composable
fun InstrumentalNotes(progress: Float) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
    ) {
        repeat(3) { i ->
            val f = (progress * 3f - i).coerceIn(0f, 1f)
            Box(modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxSize()
                )
                if (f > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(f)
                            .clip(RectangleShape)
                    ) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
            if (i < 2) Spacer(modifier = Modifier.width(12.dp))
        }
    }
}

/** Full-screen synced lyrics, reference layout: compact header with a sync
 *  chip, the stream with the active line enlarged and filled character by
 *  character as it is sung, instrumental gaps shown as filling notes, and a
 *  docked footer with progress and transport controls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsPage(
    track: TrackItem,
    positionMs: Long,
    durationMs: Long,
    initialSources: List<CoreLyricSource>? = null,
    isPlaying: Boolean,
    onClose: () -> Unit,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    downloaded: Boolean,
    downloadProgress: Float?,
    onDownloadClick: () -> Unit,
    onOpenRelated: () -> Unit
) {
    val scope = rememberCoroutineScope()
    // Reuse the player page's lyric preview fetch instead of fetching again
    // (and showing the spinner again) when the full-screen page opens.
    val context = LocalContext.current
    var sources by remember(track.id) { mutableStateOf(initialSources) }
    var error by remember(track.id) { mutableStateOf<String?>(null) }
    var selected by remember(track.id) { mutableIntStateOf(0) }
    var translateOn by remember(track.id) { mutableStateOf(false) }
    // Romaji and furigana are Japanese-lyrics only, and remembered across songs.
    var romajiOn by remember {
        mutableStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("lyrics_romaji", false))
    }
    var furiganaOn by remember {
        mutableStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("lyrics_furigana", false))
    }
    var extras by remember(track.id, selected) { mutableStateOf<CoreLyricsExtras?>(null) }
    var extrasLoading by remember(track.id, selected) { mutableStateOf(false) }
    var showManual by remember(track.id) { mutableStateOf(false) }
    var manualMsg by remember(track.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(translateOn, romajiOn, furiganaOn, selected, sources) {
        val srcNow = sources?.getOrNull(selected) ?: return@LaunchedEffect
        val japanese = isJapaneseLyrics(srcNow)
        if (!translateOn && !(japanese && (romajiOn || furiganaOn))) {
            extras = null
            return@LaunchedEffect
        }
        extrasLoading = true
        try {
            extras = withContext(Dispatchers.IO) {
                lyricsExtras(track.id, srcNow.providerKey, srcNow.lines.map { it.text }, "id", translateOn)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            extras = null
        }
        extrasLoading = false
    }

    LaunchedEffect(track.id) {
        // Already have the player page's result (possibly an empty, done one):
        // don't fetch again.
        val existing = sources
        if (existing != null) {
            if (existing.isEmpty()) error = "No lyrics for this song"
            return@LaunchedEffect
        }
        try {
            val res = fetchLyricsFor(track, durationMs)
            if (res.sources.isEmpty()) error = res.error.ifBlank { "No lyrics for this song" }
            else sources = res.sources
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Couldn't load lyrics: ${e.message}"
        }
    }

    val srcs = sources
    val src = srcs?.getOrNull(selected.coerceIn(0, (srcs.size - 1).coerceAtLeast(0)))
    val synced = src?.sync != "none" && src != null
    val currentIndex = if (synced && src != null) src.lines.indexOfLast { it.startMs <= positionMs } else -1

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(40.dp).clickable { onClose() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back to player")
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            AsyncThumb(track.thumbUrl, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                MarqueeText(track.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onBackground)
                MarqueeText(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (synced) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Synced", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            IconButton(onClick = { showManual = true }) {
                Icon(Icons.Default.ManageSearch, contentDescription = "Search other lyrics")
            }
        }

        when {
            srcs == null && error == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            error != null || srcs?.isEmpty() == true -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(error ?: "No lyrics for this song", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> {
                val source = src!!
                if (srcs.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(srcs) { i, sp ->
                            FilterChip(
                                selected = i == selected,
                                onClick = { selected = i },
                                label = { Text(sp.provider) }
                            )
                        }
                    }
                }

                val isJapanese = remember(source.language, source.lines) { isJapaneseLyrics(source) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    FilterChip(
                        selected = translateOn,
                        onClick = { translateOn = !translateOn },
                        label = { Text("Translation (ID)") }
                    )
                    if (isJapanese) {
                        FilterChip(
                            selected = romajiOn,
                            onClick = {
                                romajiOn = !romajiOn
                                context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("lyrics_romaji", romajiOn).apply()
                            },
                            label = { Text("Romaji") }
                        )
                        FilterChip(
                            selected = furiganaOn,
                            onClick = {
                                furiganaOn = !furiganaOn
                                context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("lyrics_furigana", furiganaOn).apply()
                            },
                            label = { Text("Furigana") }
                        )
                    }
                    if (extrasLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    if (manualMsg != null) {
                        Text(manualMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }

                val listState = rememberLazyListState()
                // Scroll only at paragraph changes: glide so the previous
                // two lines stay on screen above the active one. Within a
                // line nothing scrolls; only the character fill animates.
                LaunchedEffect(currentIndex, selected) {
                    if (!synced || currentIndex <= 0 || listState.isScrollInProgress) return@LaunchedEffect
                    try {
                        listState.animateScrollToItem(maxOf(0, currentIndex - 2))
                    } catch (e: Exception) { }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (synced && currentIndex == -1 && source.lines.isNotEmpty() && positionMs < source.lines[0].startMs && source.lines[0].startMs > 1500) {
                        item {
                            InstrumentalNotes(
                                progress = (positionMs.toFloat() / source.lines[0].startMs.toFloat()).coerceIn(0f, 1f)
                            )
                        }
                    }
                    itemsIndexed(source.lines) { idx, line ->
                        val isCurrent = idx == currentIndex
                        val nextStart = source.lines.getOrNull(idx + 1)?.startMs ?: line.endMs
                        if (line.instrumental) {
                            val fill = when {
                                idx < currentIndex -> 1f
                                isCurrent -> {
                                    val span = (nextStart - line.startMs).toFloat()
                                    if (span > 0) ((positionMs - line.startMs).toFloat() / span).coerceIn(0f, 1f) else 1f
                                }
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = synced) { onSeek(line.startMs) }
                                    .padding(vertical = 4.dp)
                            ) {
                                InstrumentalNotes(progress = fill)
                            }
                        } else {
                            val dim = MaterialTheme.colorScheme.onSurfaceVariant
                            val primary = MaterialTheme.colorScheme.primary
                            val animatedColor by animateColorAsState(
                                targetValue = dim,
                                animationSpec = tween(durationMillis = 300),
                                label = "lyricLineColor"
                            )
                            val annotated = if (isCurrent) {
                                buildAnnotatedString {
                                    val timings = mutableListOf<Triple<String, Long, Long>>()
                                    if (line.parts.isNotEmpty()) {
                                        line.parts.forEach { part ->
                                            val n = maxOf(1, part.text.length)
                                            part.text.forEachIndexed { ci, ch ->
                                                val cs = part.startMs + (ci.toFloat() / n * (part.endMs - part.startMs)).toLong()
                                                val ce = part.startMs + ((ci + 1).toFloat() / n * (part.endMs - part.startMs)).toLong()
                                                timings.add(Triple(ch.toString(), cs, ce))
                                            }
                                        }
                                    } else {
                                        val n = maxOf(1, line.text.length)
                                        line.text.forEachIndexed { ci, ch ->
                                            val cs = line.startMs + (ci.toFloat() / n * (nextStart - line.startMs)).toLong()
                                            val ce = line.startMs + ((ci + 1).toFloat() / n * (nextStart - line.startMs)).toLong()
                                            timings.add(Triple(ch.toString(), cs, ce))
                                        }
                                    }
                                    if (timings.isEmpty()) append(line.text)
                                    timings.forEach { (ch, cs, ce) ->
                                        val f = if (ce > cs) ((positionMs - cs).toFloat() / (ce - cs).toFloat()).coerceIn(0f, 1f)
                                        else if (positionMs >= ce) 1f else 0f
                                        withStyle(
                                            SpanStyle(
                                                color = lerp(dim, primary, f),
                                                fontWeight = if (f > 0.02f) FontWeight.Bold else FontWeight.Normal
                                            )
                                        ) { append(ch) }
                                    }
                                }
                            } else null
                            val furiganaJson = if (furiganaOn && isJapanese) extras?.furigana?.getOrNull(idx)?.takeIf { it.isNotBlank() } else null
                            val furiganaSegs = remember(furiganaJson, line.text) {
                                furiganaJson?.let { parseFurigana(it, line.text) }
                            }
                            Column {
                            if (furiganaSegs != null) {
                                FuriganaLine(
                                    segments = furiganaSegs,
                                    isCurrent = isCurrent,
                                    // Only the active line reads the ticking position, so
                                    // the rest don't recompose (and re-measure) every tick.
                                    positionMs = if (isCurrent) positionMs else line.startMs,
                                    lineStartMs = line.startMs,
                                    lineEndMs = nextStart,
                                    baseStyle = if (isCurrent) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium,
                                    baseColor = animatedColor,
                                    currentColor = primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = synced) { onSeek(line.startMs) }
                                        .padding(vertical = 7.dp, horizontal = 8.dp)
                                )
                            } else {
                                Text(
                                    text = annotated ?: buildAnnotatedString { append(line.text) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = synced) { onSeek(line.startMs) }
                                        .padding(vertical = 7.dp, horizontal = 8.dp),
                                    style = if (isCurrent) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (annotated != null) primary else animatedColor
                                )
                            }
                            if (((romajiOn && isJapanese) || translateOn) && extras != null) {
                                val romanLine = extras?.roman?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                val transLine = extras?.trans?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                if (romajiOn && isJapanese && romanLine != null) {
                                    Text(
                                        romanLine,
                                        style = if (isCurrent) {
                                            MaterialTheme.typography.bodyLarge.copy(
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                                fontWeight = FontWeight.Medium
                                            )
                                        } else {
                                            MaterialTheme.typography.bodySmall.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isCurrent) 0.95f else 0.8f),
                                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                                    )
                                }
                                if (translateOn && transLine != null) {
                                    Text(
                                        transLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                                    )
                                }
                            }
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val frac = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .pointerInput(durationMs) {
                                    detectTapGestures { offset ->
                                        if (durationMs > 0) onSeek((offset.x / size.width * durationMs).toLong())
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(fmtMs(positionMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Tap a line to jump to that time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(fmtMs(durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDownloadClick, enabled = !downloaded && downloadProgress == null) {
                                Icon(
                                    if (downloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    when {
                                        downloaded -> "Downloaded"
                                        downloadProgress != null -> "Downloading ${(downloadProgress * 100).toInt()}%"
                                        else -> "Download"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = onPrev, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(26.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.primary)
                                        .clickable { onTogglePlay() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(26.dp))
                                }
                            }
                            TextButton(onClick = onOpenRelated) {
                                Icon(Icons.Default.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Related", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                            }
                        }
                        Text(
                            "${source.provider} · " + when (source.sync) {
                                "word" -> "word-synced"
                                "line" -> "line-synced"
                                else -> "plain text"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }

    if (showManual) {
        var mTitle by remember(track.id) { mutableStateOf(track.title) }
        var mArtist by remember(track.id) { mutableStateOf(track.artist) }
        var mAlbum by remember(track.id) { mutableStateOf(track.album) }
        var mDuration by remember(track.id) { mutableStateOf(track.duration) }
        var mBusy by remember { mutableStateOf(false) }
        var mError by remember { mutableStateOf<String?>(null) }
        var mResults by remember { mutableStateOf<List<CoreLyricSource>?>(null) }
        var mSelectedKey by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showManual = false },
            title = { Text("Search other lyrics") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(mTitle, { mTitle = it }, placeholder = "Title", modifier = Modifier.fillMaxWidth())
                    AppTextField(mArtist, { mArtist = it }, placeholder = "Artist", modifier = Modifier.fillMaxWidth())
                    AppTextField(mAlbum, { mAlbum = it }, placeholder = "Album (optional)", modifier = Modifier.fillMaxWidth())
                    AppTextField(mDuration, { mDuration = it }, placeholder = "Duration (m:ss)", modifier = Modifier.fillMaxWidth())
                    Button(
                        enabled = !mBusy,
                        onClick = {
                            mBusy = true
                            mError = null
                            scope.launch {
                                try {
                                    val res = withContext(Dispatchers.IO) {
                                        manualLyricsSearch(track.id, mTitle, mArtist, mAlbum, parseDurationSecs(mDuration))
                                    }
                                    if (res.sources.isEmpty()) {
                                        mError = res.error.ifBlank { "No results" }
                                        mResults = null
                                    } else {
                                        mResults = res.sources
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    mError = e.message ?: "unknown error"
                                }
                                mBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (mBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Search")
                    }
                    if (mError != null) Text(mError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    mResults?.let { res ->
                        Text("${res.size} sources found — tap to use:", style = MaterialTheme.typography.labelMedium)
                        LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                            itemsIndexed(res) { idx, sp ->
                                Surface(
                                    color = if (mSelectedKey == sp.providerKey) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            mSelectedKey = sp.providerKey
                                            sources = res
                                            selected = idx
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${sp.provider} · ${sp.sync}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            sp.lines.firstOrNull { it.text.isNotBlank() }?.text ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { showManual = false }) { Text("Close") }
                    Button(
                        enabled = mSelectedKey != null && !mBusy,
                        onClick = {
                            mBusy = true
                            val key = mSelectedKey!!
                            scope.launch {
                                val err = withContext(Dispatchers.IO) {
                                    saveCustomLyrics(track.id, mTitle, mArtist, mAlbum, parseDurationSecs(mDuration), key)
                                }
                                mBusy = false
                                if (err.isBlank()) {
                                    manualMsg = "Custom lyrics saved"
                                    showManual = false
                                    try {
                                        sources = fetchLyricsFor(track, durationMs).sources
                                        selected = 0
                                    } catch (e: Exception) { }
                                } else {
                                    mError = err
                                }
                            }
                        }
                    ) { Text("Save") }
                }
            }
        )
    }
}

/** Whether these lyrics are Japanese: they use kana, or say so and use kanji. */
private fun isJapaneseLyrics(src: CoreLyricSource): Boolean {
    var hasKana = false
    var hasKanji = false
    for (line in src.lines) {
        for (c in line.text) {
            when (c.code) {
                in 0x3040..0x30FF, in 0xFF66..0xFF9F -> hasKana = true
                in 0x4E00..0x9FFF, in 0x3400..0x4DBF -> hasKanji = true
            }
        }
    }
    return hasKana || (src.language.lowercase().startsWith("ja") && hasKanji)
}

/** The `(surface, reading)` segments of one line's furigana JSON, or null when it
 *  does not rebuild the line it was made for. */
private fun parseFurigana(json: String, lineText: String): List<Pair<String, String>>? {
    return try {
        val arr = org.json.JSONArray(json)
        val out = mutableListOf<Pair<String, String>>()
        val joined = StringBuilder()
        for (i in 0 until arr.length()) {
            val seg = arr.getJSONArray(i)
            val surface = seg.getString(0)
            out.add(surface to seg.optString(1, ""))
            joined.append(surface)
        }
        if (out.isEmpty() || joined.toString() != lineText) null else out
    } catch (e: Exception) {
        null
    }
}

/** A lyric line with each kanji run carrying its reading (furigana) over it, the
 *  characters filling with the sung colour as the line is sung. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuriganaLine(
    segments: List<Pair<String, String>>,
    isCurrent: Boolean,
    positionMs: Long,
    lineStartMs: Long,
    lineEndMs: Long,
    baseStyle: TextStyle,
    baseColor: Color,
    currentColor: Color,
    modifier: Modifier = Modifier
) {
    val totalChars = segments.sumOf { it.first.length }.coerceAtLeast(1)
    val span = (lineEndMs - lineStartMs).toFloat()
    // When the line is being sung, the fill runs character by character over the
    // whole line (as it does without furigana), not segment by segment.
    val filling = isCurrent && span > 0f
    fun charStart(index: Int): Long = lineStartMs + (index.toFloat() / totalChars * span).toLong()
    fun charFill(index: Int): Float {
        val cs = charStart(index)
        val ce = charStart(index + 1).coerceAtLeast(cs + 1)
        return if (positionMs >= ce) 1f else if (positionMs <= cs) 0f else (positionMs - cs).toFloat() / (ce - cs).toFloat()
    }
    FlowRow(modifier = modifier) {
        var charIndex = 0
        for ((surface, reading) in segments) {
            val segStartChar = charIndex
            charIndex += surface.length
            val segColor = if (filling) lerp(baseColor, currentColor, charFill(charIndex - 1)) else baseColor
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = reading.ifEmpty { " " },
                    style = baseStyle.copy(
                        fontSize = baseStyle.fontSize * 0.45f,
                        lineHeight = baseStyle.fontSize * 0.55f,
                        fontWeight = FontWeight.Normal
                    ),
                    color = segColor.copy(alpha = 0.75f),
                    maxLines = 1,
                    softWrap = false
                )
                if (filling) {
                    Text(
                        text = buildAnnotatedString {
                            surface.forEachIndexed { ci, ch ->
                                val f = charFill(segStartChar + ci)
                                withStyle(
                                    SpanStyle(
                                        color = lerp(baseColor, currentColor, f),
                                        fontWeight = if (f > 0.02f) FontWeight.Bold else FontWeight.Normal
                                    )
                                ) { append(ch) }
                            }
                        },
                        style = baseStyle,
                        softWrap = false
                    )
                } else {
                    Text(
                        text = surface,
                        style = baseStyle.copy(fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal),
                        color = segColor,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/** An album/playlist view, or an artist's top songs, opened from a card. */
@Composable
fun CollectionScreen(
    title: String,
    id: String,
    kind: String,
    signedIn: Boolean,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit,
    onBack: () -> Unit,
    hideExplicit: Boolean = false,
    onOpenCollection: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tracks by remember(id) { mutableStateOf<List<TrackItem>>(emptyList()) }
    var artistShelves by remember(id) { mutableStateOf<List<CoreShelf>>(emptyList()) }
    var showSuggestions by remember(id) { mutableStateOf(false) }
    var refreshKey by remember(id) { mutableIntStateOf(0) }
    var find by remember(id) { mutableStateOf("") }
    var showPlaylistMenu by remember(id) { mutableStateOf(false) }
    var showEditDialog by remember(id) { mutableStateOf(false) }
    var showDeleteDialog by remember(id) { mutableStateOf(false) }
    var exportText by remember(id) { mutableStateOf<Pair<String, String>?>(null) }
    var busyAction by remember(id) { mutableStateOf(false) }
    var showSortDialog by remember(id) { mutableStateOf(false) }
    var sortItems by remember(id) { mutableStateOf<List<uniffi.ytm_core.CoreSortOption>>(emptyList()) }
    var showCollabDialog by remember(id) { mutableStateOf(false) }
    var collab by remember(id) { mutableStateOf<uniffi.ytm_core.CoreCollaboration?>(null) }

    var downloadingAll by remember(id) { mutableStateOf(false) }
    var downloadAllText by remember(id) { mutableStateOf<String?>(null) }
    var loading by remember(id) { mutableStateOf(true) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var subscribed by remember(id) { mutableStateOf<Boolean?>(null) }
    var channelId by remember(id) { mutableStateOf("") }
    var savedCollection by remember(id) { mutableStateOf(false) }
    var actionError by remember(id) { mutableStateOf<String?>(null) }
    var collectionPinned by remember(id, kind) { mutableStateOf(SpeedDialPins.isPinned(context, kind, id)) }

    BackHandler { onBack() }

    LaunchedEffect(id, kind, refreshKey, hideExplicit) {
        loading = true
        error = null
        try {
            val page = withContext(Dispatchers.IO) { fetchCollectionTracks(id, kind) }
            tracks = page.tracks.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            error = page.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
        if (kind == "artist") {
            try {
                artistShelves = withContext(Dispatchers.IO) { fetchArtistDetail(id) }.shelves
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                artistShelves = emptyList()
            }
        }
        loading = false
    }

    fun reload() {
        refreshKey++
    }

    // Cover-photo picker: downscale to JPEG here, the core uploads the bytes.
    val coverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busyAction = true
            scope.launch {
                val err = try {
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Couldn't open that image")
                        val bmp = stream.use { BitmapFactory.decodeStream(it) }
                            ?: throw IllegalStateException("That file is not an image")
                        val scaled = if (maxOf(bmp.width, bmp.height) > 1024) {
                            val scale = 1024f / maxOf(bmp.width, bmp.height)
                            android.graphics.Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * scale).toInt().coerceAtLeast(1),
                                (bmp.height * scale).toInt().coerceAtLeast(1),
                                true
                            )
                        } else bmp
                        val out = java.io.ByteArrayOutputStream()
                        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
                        setPlaylistCover(id, out.toByteArray())
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: "Couldn't set the cover"
                }
                busyAction = false
                if (err.isBlank()) reload() else actionError = err
            }
        }
    }

    LaunchedEffect(id, kind, signedIn) {
        if (kind == "artist" && signedIn) {
            try {
                val info = withContext(Dispatchers.IO) { artistInfo(id) }
                if (info.error.isBlank()) {
                    subscribed = info.subscribed
                    channelId = info.channelId
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                subscribed = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if ((kind == "album" || kind == "playlist") && tracks.isNotEmpty()) {
                IconButton(
                    enabled = !downloadingAll,
                    onClick = {
                        downloadingAll = true
                        actionError = null
                        val snapshot = tracks
                        scope.launch {
                            var done = 0
                            var firstError: String? = null
                            for (t in snapshot) {
                                if (t.localUri == null && !Downloads.isDownloaded(context, t.id)) {
                                    val err = Downloads.download(context, t) { }
                                    if (err != null && firstError == null) firstError = err
                                }
                                done++
                                downloadAllText = "Downloading $done/${snapshot.size}"
                            }
                            downloadingAll = false
                            downloadAllText = null
                            if (firstError != null) actionError = firstError
                        }
                    }
                ) {
                    if (downloadingAll) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Icon(Icons.Default.Download, contentDescription = "Download all")
                }
            }
            if (signedIn && kind == "artist" && subscribed != null) {
                TextButton(onClick = {
                    val target = !(subscribed ?: false)
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { setSubscribe(channelId, target) }
                        if (err.isBlank()) subscribed = target else actionError = err
                    }
                }) {
                    Text(if (subscribed == true) "Subscribed" else "Subscribe")
                }
            }
            if (signedIn && (kind == "album" || kind == "playlist")) {
                IconButton(onClick = {
                    val target = !savedCollection
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { saveCollectionToLibrary(id, kind, target) }
                        if (err.isBlank()) savedCollection = target else actionError = err
                    }
                }) {
                    Icon(
                        if (savedCollection) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Save to library"
                    )
                }
            }
            if (signedIn && (kind == "album" || kind == "playlist" || kind == "artist")) {
                IconButton(onClick = {
                    collectionPinned = SpeedDialPins.toggle(
                        context,
                        SpeedDialPin(kind, id, title, tracks.firstOrNull()?.thumbUrl.orEmpty())
                    )
                    val pinnedNow = collectionPinned
                    scope.launch {
                        try { withContext(Dispatchers.IO) { setSpeedDial(kind, id, pinnedNow) } } catch (e: Exception) { }
                    }
                }) {
                    Icon(
                        if (collectionPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (collectionPinned) "Unpin from Speed dial" else "Pin to Speed dial",
                        tint = if (collectionPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (signedIn && kind == "playlist") {
                Box {
                    IconButton(onClick = { showPlaylistMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Playlist options")
                    }
                    DropdownMenu(expanded = showPlaylistMenu, onDismissRequest = { showPlaylistMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit playlist") },
                            onClick = {
                                showPlaylistMenu = false
                                showEditDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Export playlist…") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    try {
                                        val out = withContext(Dispatchers.IO) { exportPlaylist(id, title, "csv") }
                                        if (out.error.isBlank()) exportText = out.filename to out.text else actionError = out.error
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "export failed"
                                    }
                                    busyAction = false
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Set cover photo") },
                            onClick = {
                                showPlaylistMenu = false
                                coverLauncher.launch("image/*")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove cover photo") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) { removePlaylistCover(id) }
                                    busyAction = false
                                    if (err.isBlank()) reload() else actionError = err
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort playlist…") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    try {
                                        val sorts = withContext(Dispatchers.IO) { fetchPlaylistSorts(id) }
                                        if (sorts.error.isBlank()) {
                                            sortItems = sorts.items
                                            showSortDialog = true
                                        } else actionError = sorts.error
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "Couldn't load sort options"
                                    }
                                    busyAction = false
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Collaborate…") },
                            onClick = {
                                showPlaylistMenu = false
                                busyAction = true
                                scope.launch {
                                    try {
                                        val info = withContext(Dispatchers.IO) { fetchCollaboration(id) }
                                        if (info.error.isBlank()) {
                                            collab = info
                                            showCollabDialog = true
                                        } else actionError = info.error
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        actionError = e.message ?: "Couldn't load collaboration"
                                    }
                                    busyAction = false
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add suggested songs…") },
                            onClick = {
                                showPlaylistMenu = false
                                showSuggestions = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete playlist") },
                            onClick = {
                                showPlaylistMenu = false
                                showDeleteDialog = true
                            }
                        )
                    }
                }
            }
        }
        if (busyAction) {
            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Working…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (showEditDialog) {
            EditPlaylistDialog(
                initialTitle = title,
                onDismiss = { showEditDialog = false },
                onSave = { newTitle, description, privacy ->
                    showEditDialog = false
                    busyAction = true
                    scope.launch {
                        val err = withContext(Dispatchers.IO) { editPlaylist(id, newTitle, description, privacy) }
                        busyAction = false
                        if (err.isBlank()) reload() else actionError = err
                    }
                }
            )
        }
        if (showSuggestions) {
            PlaylistSuggestionsDialog(
                playlistId = id,
                onDismiss = { showSuggestions = false }
            )
        }
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Delete playlist?") },
                text = { Text("“$title” will be deleted from your library. This cannot be undone.") },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        busyAction = true
                        scope.launch {
                            val err = withContext(Dispatchers.IO) { deletePlaylist(id) }
                            busyAction = false
                            if (err.isBlank()) onBack() else actionError = err
                        }
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
                }
            )
        }
        if (showSortDialog) {
            AlertDialog(
                onDismissRequest = { showSortDialog = false },
                title = { Text("Sort playlist") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        if (sortItems.isEmpty()) {
                            Text("YouTube Music offers no sort orders for this playlist.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        sortItems.forEach { option ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showSortDialog = false
                                    busyAction = true
                                    scope.launch {
                                        val err = withContext(Dispatchers.IO) { applyPlaylistSort(id, option.actionsJson) }
                                        busyAction = false
                                        if (err.isBlank()) reload() else actionError = err
                                    }
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = option.on, onClick = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(option.name + if (option.manual) " (custom order)" else "")
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { showSortDialog = false }) { Text("Cancel") } }
            )
        }
        if (showCollabDialog) {
            val info = collab
            AlertDialog(
                onDismissRequest = { showCollabDialog = false },
                title = { Text("Collaborate") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (info == null) {
                            Text("Loading…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            if (info.private) {
                                Text("This playlist is private — make it public in Edit playlist before collaborating.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            SettingsToggleRow(
                                "Collaborate",
                                "People with the link can add and remove songs",
                                info.on
                            ) { on ->
                                busyAction = true
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) { setCollaboration(id, if (on) "on" else "off") }
                                    busyAction = false
                                    if (err.isBlank()) {
                                        collab = withContext(Dispatchers.IO) { fetchCollaboration(id) }
                                    } else actionError = err
                                }
                            }
                            SettingsToggleRow(
                                "Allow new collaborators",
                                "Anyone with the link can join",
                                info.allowNew
                            ) { on ->
                                busyAction = true
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) { setCollaboration(id, if (on) "allow" else "disallow") }
                                    busyAction = false
                                    if (err.isBlank()) {
                                        collab = withContext(Dispatchers.IO) { fetchCollaboration(id) }
                                    } else actionError = err
                                }
                            }
                            if (info.inviteLink.isNotBlank()) {
                                Text(info.inviteLink, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (info.collaborators.isNotEmpty()) {
                                Text("Collaborators: " + info.collaborators.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                },
                confirmButton = {
                    val link = collab?.inviteLink.orEmpty()
                    if (link.isNotBlank()) {
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Playlist invite", link))
                            android.widget.Toast.makeText(context, "Invite link copied", android.widget.Toast.LENGTH_SHORT).show()
                        }) { Text("Copy invite link") }
                    }
                },
                dismissButton = { TextButton(onClick = { showCollabDialog = false }) { Text("Close") } }
            )
        }
        exportText?.let { (filename, text) ->
            AlertDialog(
                onDismissRequest = { exportText = null },
                title = { Text(filename) },
                text = {
                    Text(
                        text.take(4000) + if (text.length > 4000) "\n…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(filename, text))
                        android.widget.Toast.makeText(context, "Export copied to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                        exportText = null
                    }) { Text("Copy") }
                },
                dismissButton = {
                    TextButton(onClick = { exportText = null }) { Text("Close") }
                }
            )
        }
        if (tracks.isNotEmpty()) {
            AppTextField(
                value = find,
                onValueChange = { find = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = "Find in this list",
                leadingIcon = Icons.Default.Search
            )
        }
        if (actionError != null) {
            Text(actionError!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (downloadAllText != null) {
            Text(downloadAllText!!, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Text(
                "Couldn't load tracks: $error",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )
            tracks.isEmpty() -> Text(
                "No tracks in this collection.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            else -> {
                val visible = tracks.withIndex().filter { (_, t) ->
                    find.isBlank() || t.title.contains(find, ignoreCase = true) || t.artist.contains(find, ignoreCase = true)
                }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(visible) { _, (index, track) ->
                        Column {
                            TrackRow(track = track, onClick = { onSelectTrack(track, tracks, index) })
                            // Owned-playlist rows carry their setVideoId: offer
                            // reorder/remove like the desktop's row actions.
                            if (kind == "playlist" && signedIn && track.setId.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        enabled = !busyAction && index > 0,
                                        onClick = {
                                            val before = tracks.getOrNull(index - 1)?.setId.orEmpty()
                                            busyAction = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) { moveInPlaylist(id, track.setId, before) }
                                                busyAction = false
                                                if (err.isBlank()) reload() else actionError = err
                                            }
                                        }
                                    ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move up", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    IconButton(
                                        enabled = !busyAction && index < tracks.lastIndex,
                                        onClick = {
                                            val before = tracks.getOrNull(index + 2)?.setId.orEmpty()
                                            busyAction = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) { moveInPlaylist(id, track.setId, before) }
                                                busyAction = false
                                                if (err.isBlank()) reload() else actionError = err
                                            }
                                        }
                                    ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move down", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    IconButton(
                                        enabled = !busyAction,
                                        onClick = {
                                            busyAction = true
                                            scope.launch {
                                                val err = withContext(Dispatchers.IO) { removeFromPlaylist(id, listOf(track.setId), listOf(track.id)) }
                                                busyAction = false
                                                if (err.isBlank()) reload() else actionError = err
                                            }
                                        }
                                    ) { Icon(Icons.Default.Close, contentDescription = "Remove from playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                            }
                        }
                    }
                    if (kind == "artist") {
                        items(artistShelves) { shelf ->
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text(shelf.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(shelf.cards) { card ->
                                        LibraryCard(card, round = card.kind == "artist") {
                                            onOpenCollection(card.title, card.id, card.kind)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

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
                itemsIndexed(shelves) { _, shelf ->
                    Column {
                        Text(
                            text = shelf.title.ifBlank { "Home" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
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
                if (chartTracks.isNotEmpty()) {
                    item {
                        Column {
                            Text("Charts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(signedIn: Boolean, hideExplicit: Boolean = false, onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf("all") }
    var continuation by remember { mutableStateOf("") }
    var loadingMore by remember { mutableStateOf(false) }
    var downloadedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var moods by remember { mutableStateOf<List<CoreMood>>(emptyList()) }
    var moodShelves by remember { mutableStateOf<List<CoreShelf>?>(null) }
    var moodTitle by remember { mutableStateOf("") }
    var moodLoading by remember { mutableStateOf(false) }
    var collection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember { mutableStateOf("") }
    // Search-box suggestions (terms + likely hits) and Library/Uploads cards.
    var suggestions by remember { mutableStateOf<List<uniffi.ytm_core.CoreSuggestion>>(emptyList()) }
    var suggestionCards by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var scopedCards by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    // Once the search is submitted (keyboard search action, or a suggestion
    // tapped), suggestions hide and the search runs at once.
    var submitted by remember { mutableStateOf(false) }
    var searchNonce by remember { mutableIntStateOf(0) }
    var lastSearchNonce by remember { mutableIntStateOf(0) }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Recognize Song: record a few seconds, fingerprint in the core.
    var recogListening by remember { mutableStateOf(false) }
    var recogWorking by remember { mutableStateOf(false) }
    var recogResult by remember { mutableStateOf<uniffi.ytm_core.CoreRecognizeResult?>(null) }
    val recogCancelled = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    fun startRecognize() {
        recogCancelled.set(false)
        recogListening = true
        recogResult = null
        scope.launch {
            try {
                val samples = withContext(Dispatchers.IO) {
                    val rate = 44100
                    val minBuf = AudioRecord.getMinBufferSize(
                        rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                    )
                    val rec = AudioRecord(
                        MediaRecorder.AudioSource.MIC, rate,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        maxOf(minBuf, 4096)
                    )
                    if (rec.state != AudioRecord.STATE_INITIALIZED) {
                        rec.release()
                        throw IllegalStateException("Microphone unavailable")
                    }
                    val out = mutableListOf<Float>()
                    val buf = ShortArray(4096)
                    try {
                        rec.startRecording()
                        val target = rate * 6
                        while (out.size < target && !recogCancelled.get()) {
                            val n = rec.read(buf, 0, buf.size)
                            if (n > 0) {
                                for (i in 0 until n) out.add(buf[i] / 32768f)
                            }
                        }
                    } finally {
                        try { rec.stop() } catch (e: Exception) { }
                        rec.release()
                    }
                    out
                }
                recogListening = false
                if (!recogCancelled.get() && samples.isNotEmpty()) {
                    recogWorking = true
                    recogResult = withContext(Dispatchers.IO) { recognizeAudio(samples, 44100L) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                recogResult = uniffi.ytm_core.CoreRecognizeResult(false, "", "", "", e.message ?: "Recognition failed")
            }
            recogListening = false
            recogWorking = false
        }
    }

    val recogPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            startRecognize()
        } else {
            recogResult = uniffi.ytm_core.CoreRecognizeResult(
                false, "", "", "", "Microphone permission denied"
            )
        }
    }

    // Debounced suggestions as the user types (signed-in past searches come
    // first, with a forget token each).
    LaunchedEffect(query, mode) {
        if (query.isBlank() || mode == "offline" || mode == "library" || mode == "uploads") {
            suggestions = emptyList()
            suggestionCards = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        try {
            val found = withContext(Dispatchers.IO) { fetchSuggestions(query) }
            suggestions = found.items
            suggestionCards = found.cards
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            suggestions = emptyList()
            suggestionCards = emptyList()
        }
    }

    LaunchedEffect(Unit) {
        try {
            moods = withContext(Dispatchers.IO) { fetchMoods() }
        } catch (e: Exception) {
            moods = emptyList()
        }
    }
    var recents by remember {
        mutableStateOf(
            context.getSharedPreferences("search", Context.MODE_PRIVATE)
                .getString("recents", "")
                ?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
        )
    }

    fun saveRecent(q: String) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + recents.filter { !it.equals(trimmed, ignoreCase = true) }).take(8)
        recents = updated
        context.getSharedPreferences("search", Context.MODE_PRIVATE)
            .edit().putString("recents", updated.joinToString("|")).apply()
    }

    LaunchedEffect(query, mode, hideExplicit, searchNonce) {
        val isSubmitRun = searchNonce != lastSearchNonce
        lastSearchNonce = searchNonce
        error = null
        continuation = ""
        scopedCards = emptyList()
        if (mode == "offline") {
            searching = true
            val all = withContext(Dispatchers.IO) { Downloads.list(context) }
            downloadedIds = all.map { it.id }.toSet()
            val q = query.trim().lowercase()
            results = all
                .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
                .map {
                    TrackItem(
                        id = it.id,
                        title = it.title,
                        artist = it.artist,
                        duration = "",
                        thumbUrl = it.thumbUrl,
                        localUri = Uri.fromFile(it.file).toString()
                    )
                }
            searching = false
            return@LaunchedEffect
        }
        if (query.isBlank()) {
            results = emptyList()
            scopedCards = emptyList()
            searching = false
            downloadedIds = withContext(Dispatchers.IO) { Downloads.list(context).map { it.id }.toSet() }
            return@LaunchedEffect
        }
        if (mode == "library" || mode == "uploads") {
            searching = true
            scopedCards = emptyList()
            delay(if (isSubmitRun) 60 else 400)
            try {
                val scoped = withContext(Dispatchers.IO) { searchInScope(query, mode) }
                results = (scoped.tracks.map { it.toItem() } + scoped.episodes.map { it.toItem() })
                    .hideExplicitTracks(hideExplicit)
                    .distinctBy { it.id }
                scopedCards = scoped.cards
                error = scoped.error.takeIf { it.isNotBlank() }
                if (results.isNotEmpty()) saveRecent(query)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "unknown error"
            }
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(if (isSubmitRun) 60 else 400)
        try {
            val page = withContext(Dispatchers.IO) { searchTracks(query, mode == "videos") }
            var tracks = page.tracks.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            val dl = withContext(Dispatchers.IO) { Downloads.list(context).map { it.id }.toSet() }
            downloadedIds = dl
            if (mode == "streaming") tracks = tracks.filter { !dl.contains(it.id) }
            results = tracks
            continuation = page.continuation
            error = page.error.takeIf { it.isNotBlank() }
            if (tracks.isNotEmpty()) saveRecent(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
        searching = false
    }

    if (collection != null) {
        val (cid, ckind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = cid,
            kind = ckind,
            signedIn = signedIn,
            onSelectTrack = onSelectTrack,
            onBack = { collection = null },
            onOpenCollection = { t, i, k -> collectionTitle = t; collection = i to k }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextField(
            value = query,
            onValueChange = {
                query = it
                submitted = false
            },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                imeAction = androidx.compose.ui.text.input.ImeAction.Search
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onSearch = {
                    submitted = true
                    searchNonce++
                    keyboardController?.hide()
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape),
            shape = CircleShape,
            placeholder = { Text("Title, artist, or lyric snippet...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecognize()
                        } else {
                            recogPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Icon(Icons.Default.Headphones, contentDescription = "Recognize song")
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )

        if (recogListening || recogWorking) {
            AlertDialog(
                onDismissRequest = { recogCancelled.set(true) },
                title = { Text(if (recogListening) "Listening…" else "Identifying…") },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            if (recogListening) "Point the microphone at the music playing nearby."
                            else "Matching it to a song…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { recogCancelled.set(true) }) { Text("Cancel") }
                }
            )
        }
        recogResult?.let { result ->
            AlertDialog(
                onDismissRequest = { recogResult = null },
                title = { Text(if (result.found) "Song recognized" else "Not recognized") },
                text = {
                    Text(
                        if (result.found) {
                            "${result.title} — ${result.artist}" +
                                if (result.videoId.isBlank()) "\n(No YouTube Music match — search for it instead.)" else ""
                        } else {
                            result.error.ifBlank { "No match found" }
                        }
                    )
                },
                confirmButton = {
                    if (result.found && result.videoId.isNotBlank()) {
                        TextButton(onClick = {
                            recogResult = null
                            scope.launch {
                                try {
                                    val item = withContext(Dispatchers.IO) { fetchTrack(result.videoId) }
                                        .tracks.firstOrNull()?.toItem()
                                    if (item != null) onSelectTrack(item, listOf(item), 0)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) { }
                            }
                        }) { Text("Play") }
                    }
                },
                dismissButton = {
                    Row {
                        if (result.found) {
                            TextButton(onClick = {
                                query = "${result.artist} ${result.title}".trim()
                                submitted = true
                                searchNonce++
                                recogResult = null
                            }) { Text("Search") }
                        }
                        TextButton(onClick = { recogResult = null }) { Text("Close") }
                    }
                }
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf("all" to "All", "videos" to "Video", "offline" to "Offline", "streaming" to "Streaming", "library" to "Library", "uploads" to "Uploads")
            ) { (key, label) ->
                FilterChip(
                    selected = mode == key,
                    onClick = { mode = key },
                    label = { Text(label, maxLines = 1, softWrap = false) }
                )
            }
        }

        // Autocomplete: terms (tap to search; the X forgets a past search)
        // and the songs/artists/albums they most likely mean.
        if (!submitted && (suggestions.isNotEmpty() || suggestionCards.isNotEmpty()) && mode != "offline") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.take(6).forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.weight(1f).clickable {
                                query = s.text
                                submitted = true
                                searchNonce++
                                keyboardController?.hide()
                            }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(s.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (s.forget.isNotBlank()) {
                            IconButton(onClick = {
                                suggestions = suggestions.filter { it !== s }
                                scope.launch { try { withContext(Dispatchers.IO) { forgetSuggestion(s.forget) } } catch (e: Exception) { } }
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Forget search", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (suggestionCards.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(suggestionCards.filter { it.kind != "song" }) { card ->
                            LibraryCard(card) {
                                collectionTitle = card.title
                                collection = card.id to card.kind
                            }
                        }
                    }
                }
            }
        }

        if (query.isBlank() && mode != "offline") {
            if (recents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Recent Searches",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            recents = emptyList()
                            context.getSharedPreferences("search", Context.MODE_PRIVATE)
                                .edit().remove("recents").apply()
                        }) {
                            Text("Clear all", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recents.forEach { recent ->
                            SuggestionChip(
                                onClick = {
                                    query = recent
                                    submitted = true
                                    searchNonce++
                                    keyboardController?.hide()
                                },
                                icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(recent) }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Browse Moods",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (moodLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Loading moods…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (moodShelves != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(moodTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { moodShelves = null }) { Text("Close") }
                    }
                    moodShelves!!.forEach { shelf ->
                        if (shelf.title.isNotBlank()) {
                            Text(shelf.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (shelf.kind == "cards") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(shelf.cards) { card ->
                                    LibraryCard(card) {
                                        collectionTitle = card.title
                                        collection = card.id to card.kind
                                    }
                                }
                            }
                        } else {
                            val shelfTracks = shelf.tracks.map { it.toItem() }
                            shelfTracks.forEachIndexed { idx, track ->
                                TrackRow(track = track, onClick = { onSelectTrack(track, shelfTracks, idx) })
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                } else if (moods.isEmpty()) {
                    Text("Moods are not available right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val moodIcons = listOf(
                        Icons.Default.Bedtime, Icons.Default.LocalCafe, Icons.Default.MusicNote,
                        Icons.Default.GraphicEq, Icons.Default.Album, Icons.Default.Favorite
                    )
                    moods.groupBy { it.group }.forEach { (group, items) ->
                        Text(group, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        items.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { mood ->
                                    val globalIdx = moods.indexOf(mood)
                                    MoodCard(
                                        title = mood.title,
                                        subtitle = group,
                                        icon = moodIcons[globalIdx % moodIcons.size],
                                        tint = if (globalIdx % 2 == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        moodTitle = mood.title
                                        moodLoading = true
                                        scope.launch {
                                            try {
                                                val home = withContext(Dispatchers.IO) { fetchMood(mood.params) }
                                                moodShelves = home.shelves
                                                if (home.error.isNotBlank()) error = home.error
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                error = e.message ?: "unknown error"
                                            }
                                            moodLoading = false
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else when {
            searching -> {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            error != null -> {
                Text("Search failed: $error", color = MaterialTheme.colorScheme.error)
            }
            results.isEmpty() -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.MusicOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text("No matching songs or lyrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Try different keywords or change the audio source filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                if (scopedCards.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(scopedCards) { card ->
                            LibraryCard(card, round = card.kind == "artist") {
                                collectionTitle = card.title
                                collection = card.id to card.kind
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Matches in Songs & Lyrics",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${results.size} results",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        results.forEachIndexed { index, track ->
                            if (index > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                            val offline = track.localUri != null || downloadedIds.contains(track.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTrack(track, results, index) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncThumb(
                                    track.thumbUrl,
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (offline) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                                Text(
                                                    "Offline",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        track.artist + if (offline) " · Offline" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (track.duration.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        track.duration,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (continuation.isNotBlank() && mode != "offline") {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    enabled = !loadingMore,
                                    onClick = {
                                        loadingMore = true
                                        scope.launch {
                                            try {
                                                val more = withContext(Dispatchers.IO) { searchTracksMore(continuation) }
                                                results = (results + more.tracks.map { it.toItem() }).distinctBy { it.id }
                                                continuation = more.continuation
                                                if (more.error.isNotBlank()) error = more.error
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

@Composable
fun LibraryScreen(
    signedIn: Boolean,
    hideExplicit: Boolean = false,
    podcastsOn: Boolean = false,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloads by remember { mutableStateOf<List<DownloadedTrack>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var libPlaylists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libAlbums by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libArtists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libHistory by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var libUploads by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var libPodcasts by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libLoading by remember { mutableStateOf(false) }
    var libError by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var uploadStatus by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }

    // Upload music: copy the picked files to cache (the core uploads by path),
    // then hand each to the account's uploads one at a time.
    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uploading = true
            uploadStatus = "Uploading 0/${uris.size}…"
            scope.launch {
                var done = 0
                var firstError: String? = null
                try {
                    for (uri in uris) {
                        val err = withContext(Dispatchers.IO) {
                            try {
                                val name = queryDisplayName(context, uri) ?: "upload-${System.currentTimeMillis()}"
                                val dir = java.io.File(context.cacheDir, "uploads").apply { mkdirs() }
                                val dest = java.io.File(dir, name)
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    dest.outputStream().use { input.copyTo(it) }
                                } ?: throw IllegalStateException("Couldn't open $name")
                                uploadAudioFile(dest.absolutePath)
                            } catch (e: Exception) {
                                e.message ?: "upload failed"
                            }
                        }
                        if (err.isNotBlank() && firstError == null) firstError = err
                        done++
                        uploadStatus = "Uploading $done/${uris.size}…"
                    }
                } catch (e: CancellationException) {
                    throw e
                }
                uploading = false
                uploadStatus = firstError ?: "Uploaded $done song(s) — they appear here once processed"
                refreshKey++
            }
        }
    }

    var collection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember { mutableStateOf("") }

    LaunchedEffect(refreshKey) {
        downloads = try {
            withContext(Dispatchers.IO) { Downloads.list(context) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    LaunchedEffect(signedIn, refreshKey, podcastsOn, hideExplicit) {
        if (!signedIn) return@LaunchedEffect
        libLoading = true
        libError = null
        try {
            val lib = withContext(Dispatchers.IO) { fetchLibrary() }
            libPlaylists = lib.playlists
            libAlbums = lib.albums
            libArtists = lib.artists
            libHistory = lib.history.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            libUploads = lib.uploads.map { it.toItem() }.hideExplicitTracks(hideExplicit)
            libPodcasts = lib.podcasts
            libError = lib.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            libError = e.message ?: "unknown error"
        }
        libLoading = false
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title ->
                showCreateDialog = false
                scope.launch {
                    try {
                        val made = withContext(Dispatchers.IO) { createPlaylist(title, "") }
                        if (made.error.isBlank()) {
                            refreshKey++
                            collectionTitle = title
                            collection = made.id to "playlist"
                        } else {
                            libError = made.error
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        libError = e.message ?: "couldn't create playlist"
                    }
                }
            }
        )
    }

    if (collection != null) {
        val (id, kind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = id,
            kind = kind,
            signedIn = signedIn,
            hideExplicit = hideExplicit,
            onSelectTrack = onSelectTrack,
            onBack = { collection = null },
            onOpenCollection = { t, i, k -> collectionTitle = t; collection = i to k }
        )
        return
    }

    fun openCard(card: CoreCard) {
        collectionTitle = card.title
        collection = card.id to card.kind
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Downloads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (downloads.isEmpty()) {
            item {
                Text(
                    "No downloads yet. Open a song and tap Download in the player.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            itemsIndexed(downloads) { index, d ->
                val item = TrackItem(
                    id = d.id,
                    title = d.title,
                    artist = d.artist,
                    duration = "",
                    thumbUrl = d.thumbUrl,
                    localUri = Uri.fromFile(d.file).toString()
                )
                val queue = downloads.map {
                    TrackItem(it.id, it.title, it.artist, "", it.thumbUrl, localUri = Uri.fromFile(it.file).toString())
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { onSelectTrack(queue[index], queue, index) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncThumb(item.thumbUrl, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = {
                            Downloads.delete(context, d)
                            refreshKey++
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete download")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your library", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (signedIn) {
                    TextButton(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New playlist")
                    }
                }
            }
        }

        if (!signedIn) {
            val sections = listOf("Liked Songs", "Playlists", "Albums", "Artists")
            items(sections) { section ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenSettings() }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(section, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            "Sign-in required — open Settings to sign in",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        collectionTitle = "Liked Songs"
                        collection = "FEmusic_liked_videos" to "playlist"
                    }
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Liked Songs", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("Songs you liked, plus songs from saved albums and playlists", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (libLoading) {
                item { Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
            if (libError != null) {
                item { Text("Library: $libError", color = MaterialTheme.colorScheme.error) }
            }
            if (libPlaylists.isNotEmpty()) {
                item { Text("Playlists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libPlaylists) { card -> LibraryCard(card) { openCard(card) } }
                    }
                }
            }
            if (libAlbums.isNotEmpty()) {
                item { Text("Albums", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libAlbums) { card -> LibraryCard(card) { openCard(card) } }
                    }
                }
            }
            if (libArtists.isNotEmpty()) {
                item { Text("Artists", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libArtists) { card -> LibraryCard(card, round = true) { openCard(card) } }
                    }
                }
            }
            if (podcastsOn && libPodcasts.isNotEmpty()) {
                item { Text("Podcasts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(libPodcasts) { card -> LibraryCard(card) { openCard(card) } }
                    }
                }
            }
            if (libHistory.isNotEmpty()) {
                item { Text("History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                itemsIndexed(libHistory) { index, track ->
                    TrackRow(track = track, onClick = { onSelectTrack(track, libHistory, index) })
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Uploads", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(
                        enabled = !uploading,
                        onClick = { uploadLauncher.launch(arrayOf("audio/*")) }
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upload music")
                    }
                }
            }
            if (uploadStatus != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uploading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(uploadStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (libUploads.isEmpty() && !libLoading) {
                item {
                    Text(
                        "No uploads yet. Upload MP3, M4A, FLAC or OGG files to listen to them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            itemsIndexed(libUploads) { index, track ->
                TrackRow(
                    track = track,
                    onClick = { onSelectTrack(track, libUploads, index) },
                    onDeleteUpload = { victim ->
                        scope.launch {
                            val err = withContext(Dispatchers.IO) { deleteUpload(victim.uploadEntity) }
                            if (err.isBlank()) {
                                refreshKey++
                            } else {
                                libError = err
                            }
                        }
                    }
                )
            }
            if (!libLoading && libPlaylists.isEmpty() && libAlbums.isEmpty() && libArtists.isEmpty() && libHistory.isEmpty() && libUploads.isEmpty()) {
                item {
                    Text(
                        "Nothing saved yet. Like songs or save albums and playlists to see them here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryCard(card: CoreCard, round: Boolean = false, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp).clickable { onClick() }) {
        AsyncThumb(
            card.thumbUrl,
            Modifier.size(140.dp).clip(if (round) RoundedCornerShape(50) else RoundedCornerShape(10.dp))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(card.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (card.subtitle.isNotBlank()) {
            Text(card.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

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
    animBg: Boolean = true,
    onAnimBgChange: (Boolean) -> Unit = {},
    themeId: String = "",
    themeOptions: List<Pair<String, String>> = emptyList(),
    onThemeIdChange: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var cookie by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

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
                            onClick = {
                                busy = true
                                status = null
                                scope.launch {
                                    try {
                                        val res = withContext(Dispatchers.IO) { signInWithCookie(cookie) }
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
                            "Lewati bagian sponsor/self-promo di video musik",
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
                            "Themes restyle the dark palette from the desktop presets; picking an accent colour clears the theme.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    SettingsToggleRow("Animated cover background", "The artwork drifts behind the player", animBg, onAnimBgChange)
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
                    SettingsToggleRow("Keep screen on", "While the player is open and music plays", keepScreenOn, onKeepScreenOnChange)
                    SettingsToggleRow("Hide explicit songs", "Leave songs marked E out of lists and search", hideExplicit, onHideExplicitChange)
                    SettingsToggleRow("Restricted Mode", "YouTube's own filter for mature content", restricted, onRestrictedChange)
                    SettingsToggleRow("Podcasts", "Shows and episodes in your library", podcastsOn, onPodcastsChange)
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
            Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            UpdateCheckSection()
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: TrackItem,
    onClick: () -> Unit,
    onOpenCollection: ((String, String, String) -> Unit)? = null,
    onDeleteUpload: ((TrackItem) -> Unit)? = null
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
    Box {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = { showMenu = true })
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                text = { Text(if (pinned) "Unpin from Speed dial" else "Pin to Speed dial") },
                onClick = {
                    showMenu = false
                    pinned = SpeedDialPins.toggle(context, SpeedDialPin("song", track.id, track.title, track.thumbUrl))
                    scope.launch {
                        try { withContext(Dispatchers.IO) { setSpeedDial("song", track.id, pinned) } } catch (e: Exception) { }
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
