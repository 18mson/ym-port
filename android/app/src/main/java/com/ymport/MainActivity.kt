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
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.random.Random

private const val PLAYER_TAG = "ymport-player"

class MainActivity : ComponentActivity() {
    private var deepLinkVideoId by mutableStateOf<String?>(null)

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
        deepLinkVideoId = extractVideoId(intent)
        setContent {
            YtmPortTheme {
                YtmPortApp(
                    deepLinkVideoId = deepLinkVideoId,
                    onDeepLinkHandled = { deepLinkVideoId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkVideoId = extractVideoId(intent)
    }

    private fun extractVideoId(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        return uri.getQueryParameter("v")
            ?: uri.lastPathSegment?.takeIf { uri.host == "youtu.be" }
    }
}

@Composable
fun YtmPortTheme(content: @Composable () -> Unit) {
    val darkColors = darkColorScheme(
        primary = Color(0xFFFF0033),
        background = Color(0xFF030303),
        surface = Color(0xFF121212),
        surfaceVariant = Color(0xFF212121),
        onPrimary = Color.White,
        onBackground = Color.White,
        onSurface = Color.White,
        onSurfaceVariant = Color(0xFFAAAAAA),
        error = Color(0xFFFF6B6B)
    )
    MaterialTheme(colorScheme = darkColors, content = content)
}

enum class Tab(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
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
    val albumId: String = ""
)

fun uniffi.ytm_core.CoreTrack.toItem() =
    TrackItem(id, title, artist, duration, thumbUrl, album, artistId = artistId, albumId = albumId)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YtmPortApp(
    deepLinkVideoId: String? = null,
    onDeepLinkHandled: () -> Unit = {}
) {
    var currentTab by remember { mutableStateOf(Tab.Home) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val queueState = remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    val indexState = remember { mutableIntStateOf(-1) }
    val currentTrackState = remember {
        mutableStateOf(TrackItem("demo", "Welcome to ym-port", "YouTube Music Native", "3:45"))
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
            if (prevId != "demo" && accountLabelState.value.isNotBlank()) {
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

            override fun onPlaybackStateChanged(state: Int) {
                isBufferingState.value = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    nextIndex(fromAutoAdvance = true)?.let { playAt(it, true) }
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

    LaunchedEffect(deepLinkVideoId) {
        val id = deepLinkVideoId ?: return@LaunchedEffect
        onDeepLinkHandled()
        try {
            val page = withContext(Dispatchers.IO) { fetchTrack(id) }
            val item = page.tracks.firstOrNull()?.toItem()
            if (item != null) {
                queueState.value = listOf(item)
                playAt(0, true)
            } else {
                errorState.value = page.error.takeIf { it.isNotBlank() } ?: "Track not found"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorState.value = "Couldn't open link: ${e.message}"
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
                    // Mini Player (reference: floating rounded card with
                    // bordered thumb, lyrics circle and primary play circle)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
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

                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        Tab.entries.forEach { tab ->
                            val icon = when (tab) {
                                Tab.Home -> Icons.Default.Home
                                Tab.Search -> Icons.Default.Search
                                Tab.Library -> Icons.AutoMirrored.Filled.List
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
                    sponsorEnabled = sponsorState.value
                )
            } else {
                when (currentTab) {
                    Tab.Home -> HomeScreen(signedIn = accountLabelState.value.isNotBlank(), onSelectTrack = onSelectTrack)
                    Tab.Search -> SearchScreen(signedIn = accountLabelState.value.isNotBlank(), onSelectTrack = onSelectTrack)
                    Tab.Library -> LibraryScreen(
                        signedIn = accountLabelState.value.isNotBlank(),
                        onSelectTrack = onSelectTrack,
                        onOpenSettings = { currentTab = Tab.Settings }
                    )
                    Tab.Settings -> SettingsScreen(
                        sponsorEnabled = sponsorState.value,
                        onSponsorChange = { on ->
                            sponsorState.value = on
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putBoolean("sponsorblock", on).apply()
                        },
                        quality = qualityState.value,
                        onQualityChange = { q ->
                            qualityState.value = q
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putString("quality", q).apply()
                        },
                        accountLabel = accountLabelState.value,
                        onAccountChange = { accountLabelState.value = it },
                        onOpenLibrary = { currentTab = Tab.Library }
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
                    onSelectTrack = onSelectTrack,
                    onBack = { overlayCollection = null }
                )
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
    sponsorEnabled: Boolean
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

    LaunchedEffect(controller, track.id) {
        while (true) {
            controller?.let { c ->
                if (c.duration > 0) durationMs = c.duration
                positionMs = c.currentPosition.coerceAtLeast(0L)
                if (c.isPlaying) {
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
    var showComments by remember(track.id) { mutableStateOf(false) }
    var showCredits by remember(track.id) { mutableStateOf(false) }
    var previewSources by remember(track.id) { mutableStateOf<List<CoreLyricSource>?>(null) }
    var previewTried by remember(track.id) { mutableStateOf(false) }
    var previewDone by remember(track.id) { mutableStateOf(false) }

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
                onClearUpcoming = onClearUpcoming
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
    Column(modifier = Modifier.fillMaxSize().verticalScroll(playerScroll).padding(20.dp)) {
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



/** Song comments (read-only first page + paging), as parsed in the Rust core. */
@Composable
fun CommentsPage(track: TrackItem, onClose: () -> Unit) {
    var items by remember(track.id) { mutableStateOf<List<CoreComment>?>(null) }
    var continuation by remember(track.id) { mutableStateOf("") }
    var error by remember(track.id) { mutableStateOf<String?>(null) }
    var loadingMore by remember(track.id) { mutableStateOf(false) }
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
                            if (c.likes.isNotBlank() && c.likes != "0") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(c.likes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            onBack = { collection = null }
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
    onClearUpcoming: () -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("All") }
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

        val current = queue.getOrNull(currentIndex)
        val upcoming = queue.indices.filter { it > currentIndex }
            .filter { idx ->
                when (filter) {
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
    var sources by remember(track.id) { mutableStateOf(initialSources) }
    var error by remember(track.id) { mutableStateOf<String?>(null) }
    var selected by remember(track.id) { mutableIntStateOf(0) }
    var translateOn by remember(track.id) { mutableStateOf(false) }
    var extras by remember(track.id, selected) { mutableStateOf<CoreLyricsExtras?>(null) }
    var extrasLoading by remember(track.id, selected) { mutableStateOf(false) }
    var showManual by remember(track.id) { mutableStateOf(false) }
    var manualMsg by remember(track.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(translateOn, selected, sources) {
        val srcNow = sources?.getOrNull(selected) ?: return@LaunchedEffect
        if (!translateOn) {
            extras = null
            return@LaunchedEffect
        }
        extrasLoading = true
        try {
            extras = withContext(Dispatchers.IO) {
                lyricsExtras(track.id, srcNow.providerKey, srcNow.lines.map { it.text }, "id", true)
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
                            Column {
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
                            if (translateOn && extras != null) {
                                val romanLine = extras?.roman?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                val transLine = extras?.trans?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                if (romanLine != null) {
                                    Text(
                                        romanLine,
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                                    )
                                }
                                if (transLine != null) {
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
                    OutlinedTextField(mTitle, { mTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(mArtist, { mArtist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(mAlbum, { mAlbum = it }, label = { Text("Album (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(mDuration, { mDuration = it }, label = { Text("Duration (m:ss)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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

/** An album/playlist view, or an artist's top songs, opened from a card. */
@Composable
fun CollectionScreen(
    title: String,
    id: String,
    kind: String,
    signedIn: Boolean,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tracks by remember(id) { mutableStateOf<List<TrackItem>>(emptyList()) }
    var downloadingAll by remember(id) { mutableStateOf(false) }
    var downloadAllText by remember(id) { mutableStateOf<String?>(null) }
    var loading by remember(id) { mutableStateOf(true) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var subscribed by remember(id) { mutableStateOf<Boolean?>(null) }
    var channelId by remember(id) { mutableStateOf("") }
    var savedCollection by remember(id) { mutableStateOf(false) }
    var actionError by remember(id) { mutableStateOf<String?>(null) }

    BackHandler { onBack() }

    LaunchedEffect(id, kind) {
        loading = true
        error = null
        try {
            val page = withContext(Dispatchers.IO) { fetchCollectionTracks(id, kind) }
            tracks = page.tracks.map { it.toItem() }
            error = page.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "unknown error"
        }
        loading = false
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
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(tracks) { index, track ->
                    TrackRow(track = track, onClick = { onSelectTrack(track, tracks, index) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    signedIn: Boolean,
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit
) {
    var shelves by remember { mutableStateOf<List<CoreShelf>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var continuation by remember { mutableStateOf("") }
    var loadingMore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var collection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var collectionTitle by remember { mutableStateOf("") }

    LaunchedEffect(reloadKey) {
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
            onBack = { collection = null }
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
            } else if (shelves.isEmpty()) {
                item {
                    Text(
                        text = "Nothing on Home right now. Check your internet connection.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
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
                            val tracks = shelf.tracks.map { it.toItem() }
                            tracks.forEachIndexed { index, track ->
                                TrackRow(track = track, onClick = { onSelectTrack(track, tracks, index) })
                                Spacer(modifier = Modifier.height(10.dp))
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
fun SearchScreen(signedIn: Boolean, onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit) {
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

    LaunchedEffect(query, mode) {
        error = null
        continuation = ""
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
            searching = false
            downloadedIds = withContext(Dispatchers.IO) { Downloads.list(context).map { it.id }.toSet() }
            return@LaunchedEffect
        }
        searching = true
        delay(400)
        try {
            val page = withContext(Dispatchers.IO) { searchTracks(query, mode == "videos") }
            var tracks = page.tracks.map { it.toItem() }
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
            onBack = { collection = null }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape),
            shape = CircleShape,
            placeholder = { Text("Title, artist, or lyric snippet...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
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

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All", "videos" to "Video", "offline" to "Offline", "streaming" to "Streaming").forEach { (key, label) ->
                FilterChip(
                    selected = mode == key,
                    onClick = { mode = key },
                    label = { Text(label) }
                )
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
                                onClick = { query = recent },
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
    onSelectTrack: (TrackItem, List<TrackItem>, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var downloads by remember { mutableStateOf<List<DownloadedTrack>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }

    var libPlaylists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libAlbums by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libArtists by remember { mutableStateOf<List<CoreCard>>(emptyList()) }
    var libHistory by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var libUploads by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var libLoading by remember { mutableStateOf(false) }
    var libError by remember { mutableStateOf<String?>(null) }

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

    LaunchedEffect(signedIn, refreshKey) {
        if (!signedIn) return@LaunchedEffect
        libLoading = true
        libError = null
        try {
            val lib = withContext(Dispatchers.IO) { fetchLibrary() }
            libPlaylists = lib.playlists
            libAlbums = lib.albums
            libArtists = lib.artists
            libHistory = lib.history.map { it.toItem() }
            libUploads = lib.uploads.map { it.toItem() }
            libError = lib.error.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            libError = e.message ?: "unknown error"
        }
        libLoading = false
    }

    if (collection != null) {
        val (id, kind) = collection!!
        CollectionScreen(
            title = collectionTitle,
            id = id,
            kind = kind,
            signedIn = signedIn,
            onSelectTrack = onSelectTrack,
            onBack = { collection = null }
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
            Text("Your library", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
            if (libHistory.isNotEmpty()) {
                item { Text("History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                itemsIndexed(libHistory) { index, track ->
                    TrackRow(track = track, onClick = { onSelectTrack(track, libHistory, index) })
                }
            }
            if (libUploads.isNotEmpty()) {
                item { Text("Uploads", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                itemsIndexed(libUploads) { index, track ->
                    TrackRow(track = track, onClick = { onSelectTrack(track, libUploads, index) })
                }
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
    onOpenLibrary: () -> Unit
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
                        OutlinedTextField(
                            value = cookie,
                            onValueChange = { cookie = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Paste the full Cookie header from music.youtube.com (must contain SAPISID)") },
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
        item {
            Text("More", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            SettingsRow("Downloads", "Managed in the Library tab") { onOpenLibrary() }
        }
        item {
            SettingsRow("Lyrics", "Available from the player screen while a song plays") {}
        }
        item {
            SettingsRow("Recognize Song", "Not available on Android yet")
        }
        item {
            SettingsRow("Sing (Vocal Separation)", "Not available on Android yet")
        }
        item {
            SettingsRow("Cast / AirPlay", "Not available on Android yet")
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

@Composable
fun TrackRow(track: TrackItem, onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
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
            if (track.duration.isNotBlank()) {
                Text(
                    text = track.duration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
