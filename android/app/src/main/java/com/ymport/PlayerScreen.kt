package com.ymport

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.CoreLyricSource
import uniffi.ytm_core.CoreHeatmap
import uniffi.ytm_core.CoreSegment
import uniffi.ytm_core.heatmap
import uniffi.ytm_core.reportPlayStart
import uniffi.ytm_core.reportWatchtimeNow
import uniffi.ytm_core.sponsorSegments
import uniffi.ytm_core.fetchRadio
import uniffi.ytm_core.saveSongToLibrary
import uniffi.ytm_core.setDislike
import uniffi.ytm_core.setLike
import uniffi.ytm_core.songInLibrary
import uniffi.ytm_core.songRating
import uniffi.ytm_core.clearCustomLyrics
import uniffi.ytm_core.listenbrainzStatus
import uniffi.ytm_core.scrobbleListen
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import java.net.HttpURLConnection
import java.net.URL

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
    singStatus: String? = null,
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
                                try { withContext(Dispatchers.IO) { reportWatchtimeNow(idCopy, posCopy / 1000.0, false) } } catch (e: Exception) { AppLog.swallowed("watchtime", e) }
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
    val showRatingButtons = remember(context) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .getBoolean("ratings_player_button", true)
    }
    var savedToLibrary by remember(track.id) { mutableStateOf<Boolean?>(null) }
    var actionError by remember(track.id) { mutableStateOf<String?>(null) }
    var radioBusy by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(track.id, signedIn) {
        if (signedIn && track.localUri == null) {
            try {
                rating = withContext(Dispatchers.IO) { songRating(track.id) }
                if (rating.startsWith("error:")) rating = "none" else RatingsCache.put(track.id, rating)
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
                try { withContext(Dispatchers.IO) { reportPlayStart(track.id) } } catch (e: Exception) { AppLog.swallowed("play-start", e) }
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
    // Background look (Settings › Appearance): pulse speed (0 = static),
    // image brightness (alpha), and dimming of bright covers.
    val bgPrefs = remember(context) {
        context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    }
    val bgSpeed = remember(bgPrefs) { bgPrefs.getFloat("bg_speed", 1f) }
    val bgBrightness = remember(bgPrefs) { bgPrefs.getFloat("bg_brightness", 0.5f) }
    val bgDimBright = remember(bgPrefs) { bgPrefs.getBoolean("bg_dim_bright", false) }
    var bgLuminance by remember(track.thumbUrl) { mutableFloatStateOf(-1f) }
    LaunchedEffect(bgBitmap) {
        val bmp = bgBitmap
        if (bmp != null && bgLuminance < 0f) {
            bgLuminance = withContext(Dispatchers.IO) {
                try {
                    val androidBmp = bmp.asAndroidBitmap()
                    val step = maxOf(1, minOf(androidBmp.width, androidBmp.height) / 48)
                    var sum = 0.0
                    var count = 0
                    var y = 0
                    while (y < androidBmp.height) {
                        var x = 0
                        while (x < androidBmp.width) {
                            val px = androidBmp.getPixel(x, y)
                            sum += (0.299 * android.graphics.Color.red(px) + 0.587 * android.graphics.Color.green(px) + 0.114 * android.graphics.Color.blue(px)) / 255.0
                            count++
                            x += step
                        }
                        y += step
                    }
                    if (count == 0) -1f else (sum / count).toFloat()
                } catch (e: Exception) {
                    -1f
                }
            }
        }
    }
    val bgPulse by rememberInfiniteTransition(label = "coverBg").animateFloat(
        initialValue = 1f,
        targetValue = if (bgSpeed > 0.05f) 1.07f else 1f,
        animationSpec = infiniteRepeatable(
            tween(if (bgSpeed > 0.05f) (6000f / bgSpeed).toInt().coerceIn(1000, 30000) else 6000, easing = LinearEasing),
            RepeatMode.Reverse
        ),
        label = "coverBgPulse"
    )

    val onDownloadClick: () -> Unit = {
        if (!downloaded && downloadProgress == null && track.localUri == null) {
            downloadError = null
            scope.launch {
                val err = Downloads.download(context, track) { downloadProgress = it }
                downloadProgress = null
                if (err == null) downloaded = true
                else if (err != "Download cancelled") downloadError = err
            }
        }
    }

    LaunchedEffect(track.id) {
        if (track.localUri == null && !previewTried) {
            previewTried = true
            try {
                previewSources = fetchLyricsStreaming(
                    track, durationMs,
                    context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                        .getStringSet("disabled_lyric_providers", emptySet()) ?: emptySet(),
                    onPartial = { partial ->
                        if (partial.sources.isNotEmpty()) {
                            previewSources = partial.sources
                        }
                    }
                ).sources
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
                val dimmed = bgDimBright && bgLuminance > 0.6f
                drawImage(bmp, alpha = (bgBrightness * if (dimmed) 0.7f else 1f).coerceIn(0f, 1f))
            }
            val scrimDimmed = bgDimBright && bgLuminance > 0.6f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        bgColor.copy(alpha = if (scrimDimmed) 0.75f else 0.62f),
                        bgColor.copy(alpha = if (scrimDimmed) 0.93f else 0.88f),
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
                    if (remember(context) {
                            context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                                .getBoolean("show_comments", true)
                        }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Comments") },
                            onClick = {
                                showMenu = false
                                showComments = true
                            }
                        )
                    }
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
            if (showRatingButtons) {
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
                                if (err.isBlank()) {
                                    rating = if (target) "like" else "none"
                                    RatingsCache.put(track.id, rating)
                                    actionError = null
                                    // Download liked songs: fetch on like, (cleanup) delete on unlike.
                                    if (target) {
                                        scope.launch { try { Downloads.onSongLiked(context, track) } catch (e: Exception) { AppLog.swallowed("downloads-liked-on-like", e) } }
                                    } else {
                                        withContext(Dispatchers.IO) { Downloads.onSongUnliked(context, track.id) }
                                    }
                                }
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
        }
        if (playbackError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(playbackError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (singStatus != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(singStatus, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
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
        val visualizerOn = remember(context) {
            context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                .getBoolean("visualizer", false)
        }
        if (visualizerOn) {
            Spacer(modifier = Modifier.height(6.dp))
            VisualizerBars(modifier = Modifier.fillMaxWidth().height(36.dp))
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
                onClick = {
                    // While a download runs, the button cancels it (the core
                    // checks between chunks and discards the partial song).
                    if (downloadProgress != null) Downloads.cancelActive() else onDownloadClick()
                },
                enabled = track.localUri == null && !downloaded
            ) {
                if (downloadProgress != null) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cancel download",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else {
                    Icon(
                        if (downloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "Download",
                        tint = if (downloaded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showRatingButtons) {
            IconButton(onClick = {
                if (!signedIn) {
                    actionError = "Sign in (Settings) to dislike songs"
                } else {
                    scope.launch {
                        val err = withContext(Dispatchers.IO) {
                            if (rating == "dislike") setLike(track.id, false) else setDislike(track.id)
                        }
                        if (err.isBlank()) {
                            rating = if (rating == "dislike") "none" else "dislike"
                            RatingsCache.put(track.id, rating)
                            actionError = null
                        }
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
                        val previewTrimMs = context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                            .getInt(if (preview.sync == "word") "lyrics_trim_word_ms" else "lyrics_trim_line_ms", 0)
                        val previewPosMs = LyricsTiming.adjusted(
                            positionMs,
                            effectiveLyricsOffsetMs(context, track.id, preview.providerKey) + previewTrimMs
                        )
                        val pIdx = if (preview.sync != "none") preview.lines.indexOfLast { it.startMs <= previewPosMs } else 0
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
                                        val fill = if (span > 0) ((previewPosMs - curLine.startMs).toFloat() / span).coerceIn(0f, 1f) else 1f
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

/** Spectrum bars along the bottom of the player (Settings › Visualizer),
 *  fed by `android.media.audiofx.Visualizer` on the player's audio session.
 *  Best-effort: devices without a working visualizer just show flat bars. */
@Composable
private fun VisualizerBars(modifier: Modifier = Modifier) {
    val sessionId = AudioSessionHolder.sessionIdState.value
    var bars by remember(sessionId) { mutableStateOf(FloatArray(16)) }
    val visualizer = remember(sessionId) {
        if (sessionId == 0) {
            null
        } else {
            try {
                android.media.audiofx.Visualizer(sessionId).apply { enabled = false }
            } catch (e: Exception) {
                AppLog.swallowed("visualizer-create", e)
                null
            }
        }
    }
    DisposableEffect(visualizer) {
        onDispose {
            try {
                visualizer?.enabled = false
                visualizer?.release()
            } catch (e: Exception) {
                AppLog.swallowed("visualizer-release", e)
            }
        }
    }
    LaunchedEffect(visualizer) {
        val viz = visualizer ?: return@LaunchedEffect
        try {
            viz.enabled = true
            val capture = ByteArray(viz.captureSize)
            while (true) {
                if (viz.getFft(capture) == 0) {
                    bars = VisualizerBands.bandsFromFft(capture, 16)
                }
                kotlinx.coroutines.delay(50)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.swallowed("visualizer", e)
        } finally {
            try {
                viz.enabled = false
            } catch (e: Exception) {
                // releasing in onDispose covers it
            }
        }
    }
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier) {
        val vals = bars
        if (vals.isEmpty()) return@Canvas
        val step = size.width / vals.size
        vals.forEachIndexed { i, v ->
            val clamped = v.coerceIn(0.03f, 1f)
            val h = size.height * clamped
            drawRect(
                color = primary.copy(alpha = 0.3f + 0.7f * clamped),
                topLeft = Offset(i * step, size.height - h),
                size = Size((step * 0.7f).coerceAtLeast(1f), h)
            )
        }
    }
}
