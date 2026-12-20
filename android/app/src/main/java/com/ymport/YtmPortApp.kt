package com.ymport

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ytm_core.accountStatus
import uniffi.ytm_core.fetchTrack
import uniffi.ytm_core.reportWatchtimeNow
import uniffi.ytm_core.fetchRadio
import uniffi.ytm_core.proxyLastError
import uniffi.ytm_core.startHlsProxy
import uniffi.ytm_core.startStreamProxy
import uniffi.ytm_core.setPodcastsEnabled
import uniffi.ytm_core.resolveLink
import uniffi.ytm_core.setRestrictedMode
import uniffi.ytm_core.listenbrainzStatus
import uniffi.ytm_core.scrobbleNowPlaying
import uniffi.ytm_core.jamCreateRoom
import uniffi.ytm_core.jamJoinRoom
import uniffi.ytm_core.jamPoll
import uniffi.ytm_core.jamSendState
import uniffi.ytm_core.jamSetControl
import uniffi.ytm_core.jamClearRequests
import uniffi.ytm_core.jamLeave
import androidx.compose.ui.draw.alpha
import androidx.media3.common.PlaybackParameters
import android.view.WindowManager
import java.net.URL
import kotlin.random.Random

private const val PLAYER_TAG = "ymport-player"

/**
 * Append `?v=<video id>` to a loopback *file* proxy URL (`/s/`) so the
 * player's [androidx.media3.datasource.cache.CacheDataSource] can key the
 * cache by song instead of by the one-off proxy token (the core proxy's
 * /s/ token parsing already ignores a trailing query).
 *
 * Deliberately NOT applied to the HLS playlist URL (`/h/`): a cached
 * manifest would freeze its segment URLs (signed, expiring, IP-bound)
 * across plays and guarantee 403s on repeats. Within one play the same
 * segment URLs are reused, so seek-backs still cache-hit by URL.
 */
internal fun withCacheKey(url: String, videoId: String): String {
    if (!url.contains("/s/")) return url
    return try {
        Uri.parse(url).buildUpon().appendQueryParameter("v", videoId).build().toString()
    } catch (e: Exception) {
        url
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
    val context = LocalContext.current
    var currentTab by remember {
        // Start page (Settings › Appearance), default Home.
        val saved = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getString("start_page", "home") ?: "home"
        mutableStateOf(Tab.values().firstOrNull { it.name.equals(saved, ignoreCase = true) } ?: Tab.Home)
    }
    val scope = rememberCoroutineScope()

    // Resume on open (upstream's resume_on_open, default off): the last
    // session's queue snapshot is always saved (see persistPickup below),
    // but only restored — and played from the saved position — when on.
    val resumeOnOpenState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("resume_on_open", false))
    }
    // Audio cache toggle, read by PlaybackService from the same prefs.
    val audioCacheState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("audio_cache", true))
    }
    val restoredQueue = remember {
        if (resumeOnOpenState.value) {
            val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            QueueSaveCodec.decode(prefs.getString("pickup_queue", null))
        } else {
            emptyList()
        }
    }
    val restoredIndex = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val idx = prefs.getInt("pickup_index", -1)
        if (idx in restoredQueue.indices) idx else -1
    }
    val restoredPositionMs = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.getLong("pickup_position_ms", 0L)
    }
    val resumePendingState = remember { mutableStateOf(restoredIndex >= 0) }

    val queueState = remember { mutableStateOf(restoredQueue) }
    val indexState = remember { mutableIntStateOf(restoredIndex) }
    val currentTrackState = remember {
        // No track until the user plays one: the mini player stays hidden
        // while there is nothing to show (it is not seeded with a demo song).
        // With resume-on-open, last session's track is restored instead.
        mutableStateOf(restoredQueue.getOrNull(restoredIndex) ?: TrackItem("", "", "", ""))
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
    remember(context) { HiddenTracks.init(context); true }
    val repeatModeState = remember { mutableIntStateOf(0) }
    val shuffleState = remember { mutableStateOf(false) }
    // Shuffle only unplayed (upstream default off): with shuffle on, next
    // picks come from songs not yet started in this queue.
    val shuffleUnplayedState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("shuffle_unplayed_albums", false))
    }
    val playedIdsState = remember { mutableStateOf<Set<String>>(emptySet()) }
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
    // Keep pitch when only the speed changes (the historical behaviour);
    // off = record-style, pitch follows the speed. Transpose always shifts pitch.
    val keepPitchState = remember {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        mutableStateOf(prefs.getBoolean("keep_pitch", true))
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

    // Sing (karaoke vocal separation, on-device): while on, the current song
    // is rendered in the background (see SingPrep) and swapped in at the same
    // position once ready, upstream's "passes through until vocals are in".
    val singOnState = remember { mutableStateOf(SingSettings.on(context)) }
    val singLevelState = remember { mutableIntStateOf(SingSettings.level(context)) }
    val singModelState = remember { mutableStateOf(SingSettings.model(context)) }
    val singReadyState = remember { mutableStateOf(false) }
    val singStatusState = remember { mutableStateOf<String?>(null) }
    val singPrepJobState = remember { mutableStateOf<Job?>(null) }
    val singPrepKeyState = remember { mutableStateOf("") }
    val singAppliedKeyState = remember { mutableStateOf("") }

    fun singKey(trackId: String, level: Int, model: String) = "$trackId|$level|$model"

    fun cancelSingPrep() {
        singPrepJobState.value?.cancel()
        singPrepJobState.value = null
        singPrepKeyState.value = ""
        singStatusState.value = null
    }

    suspend fun singSourceUri(track: TrackItem): String? {
        if (track.localUri != null && !localFileMissing(track.localUri)) return track.localUri
        return try {
            withContext(Dispatchers.IO) { startStreamProxy(track.id, qualityState.value) }
                .takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            AppLog.swallowed("sing-source", e)
            null
        }
    }

    /** Swap the player over to the rendered Sing file at the current position. */
    fun applySingFile(track: TrackItem, file: java.io.File) {
        val controller = controllerState.value ?: return
        if (currentTrackState.value.id != track.id) return
        val pos = controller.currentPosition
        val wasPlaying = controller.playWhenReady
        val artwork = track.thumbUrl.takeIf { it.isNotBlank() }?.let {
            try { Uri.parse(it) } catch (e: Exception) { null }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .apply { if (track.album.isNotBlank()) setAlbumTitle(track.album) }
            .apply { if (artwork != null) setArtworkUri(artwork) }
            .build()
        // One rendered file replaces the (possibly gapless) timeline; the
        // ended-handler plays the queue's next song from here as usual.
        gaplessActiveState.value = false
        controller.setMediaItem(
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(Uri.fromFile(file))
                .setMimeType("audio/wav")
                .setMediaMetadata(metadata)
                .build()
        )
        controller.prepare()
        controller.seekTo(pos.coerceAtLeast(0L))
        if (wasPlaying) controller.play()
        singAppliedKeyState.value = singKey(track.id, singLevelState.value, singModelState.value)
        Log.i(PLAYER_TAG, "sing applied to ${track.id} at ${pos}ms")
    }

    fun maybeStartSingPrep(track: TrackItem) {
        if (!singOnState.value || singLevelState.value >= 100 || !singReadyState.value) return
        if (jamActiveState.value || track.id.isBlank()) return
        val key = singKey(track.id, singLevelState.value, singModelState.value)
        if (singPrepKeyState.value == key || singAppliedKeyState.value == key) return
        val cached = SingPrep.cached(context, track.id, singLevelState.value, singModelState.value)
        if (cached != null) {
            applySingFile(track, cached)
            return
        }
        singPrepJobState.value?.cancel()
        singPrepKeyState.value = key
        singStatusState.value = "Sing: preparing…"
        singPrepJobState.value = scope.launch {
            try {
                val source = singSourceUri(track)
                if (source == null) {
                    if (singPrepKeyState.value == key) singStatusState.value = "Sing: no audio source for this song"
                    return@launch
                }
                val file = SingPrep.prepare(
                    context, track.id, source, singLevelState.value, singModelState.value,
                    onProgress = { p ->
                        if (singPrepKeyState.value == key) {
                            singStatusState.value = "Sing: preparing ${(p * 100).toInt()}%"
                        }
                    },
                    isCancelled = { !isActive || singPrepKeyState.value != key }
                )
                if (file != null && isActive && singPrepKeyState.value == key &&
                    singOnState.value && currentTrackState.value.id == track.id
                ) {
                    singStatusState.value = null
                    applySingFile(track, file)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.swallowed("sing-prep", e)
                if (singPrepKeyState.value == key) singStatusState.value = "Sing unavailable for this song"
            } finally {
                if (singPrepKeyState.value == key) {
                    singPrepKeyState.value = ""
                    singPrepJobState.value = null
                }
            }
        }
    }

    // (The Sing effects live below playAt/restoreOriginalFromSing: local
    // functions here can't be called before their declarations.)

    DisposableEffect(Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    setRestrictedMode(restrictedState.value)
                    setPodcastsEnabled(podcastsState.value)
                    Downloads.applyCleanupSetting(context)
                }
            } catch (e: Exception) { }
        }
        onDispose { }
    }

    fun persistSetting(key: String, value: Boolean) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean(key, value).apply()
    }

    // Download liked songs: at each start (and sign-in), fetch the liked list
    // and download what's missing, upstream-style. One run per account label.
    LaunchedEffect(accountLabelState.value) {
        if (accountLabelState.value.isBlank()) return@LaunchedEffect
        if (!Downloads.likedDownloadsEnabled(context)) return@LaunchedEffect
        scope.launch {
            try {
                Downloads.syncLikedDownloads(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.swallowed("downloads-liked-startup", e)
            }
        }
    }

    /** Save the queue snapshot resume-on-open restores from (cheap; called on
     *  queue/index changes, on pause, and every few seconds while playing). */
    fun persistPickup(positionMs: Long) {
        try {
            val q = queueState.value
            val edit = context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            if (q.isEmpty() || indexState.value !in q.indices) {
                edit.remove("pickup_queue").remove("pickup_index").remove("pickup_position_ms").apply()
            } else {
                edit.putString("pickup_queue", QueueSaveCodec.encode(q))
                    .putInt("pickup_index", indexState.value)
                    .putLong("pickup_position_ms", positionMs.coerceAtLeast(0L))
                    .apply()
            }
        } catch (e: Exception) {
            AppLog.swallowed("pickup-save", e)
        }
    }

    // Snapshot on every queue/track change (position 0 for the new track; the
    // periodic saver below and the pause hook keep the position fresh).
    LaunchedEffect(queueState.value, indexState.value) {
        persistPickup(0L)
    }
    LaunchedEffect(currentTrackState.value.id) {
        if (currentTrackState.value.id.isBlank()) return@LaunchedEffect
        while (true) {
            delay(5000)
            controllerState.value?.let { persistPickup(it.currentPosition) }
        }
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
        val hidden = HiddenTracks.idsState.value
        val skipDisliked = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("ratings_skip_disliked", false)
        fun visible(i: Int) = q[i].id !in hidden &&
            !(skipDisliked && RatingsCache.cached(q[i].id) == "dislike")
        if (shuffleState.value && q.size > 1) {
            var candidates = q.indices.filter { it != idx && visible(it) }
            if (shuffleUnplayedState.value) {
                val unplayed = candidates.filter { q[it].id !in playedIdsState.value }
                if (unplayed.isNotEmpty()) candidates = unplayed
            }
            return candidates.randomOrNull()
        }
        // Sequential advance skips hidden songs.
        var n = idx + 1
        while (n < q.size && !visible(n)) n++
        if (n < q.size) return n
        // At the end of the queue: wrap only on a manual Next press, or on
        // auto-advance when repeat-all is on.
        if (!fromAutoAdvance || repeatModeState.value == 1) {
            var w = 0
            while (w < q.size && !visible(w)) w++
            return if (w < q.size) w else null
        }
        return null
    }

    val playAt: (Int, Boolean) -> Unit = remember {
        { index: Int, useHls: Boolean ->
            // Flush the previous track's watchtime before switching away.
            val prevId = currentTrackState.value.id
            val prevPos = controllerState.value?.currentPosition ?: 0L
            if (prevId.isNotBlank() && accountLabelState.value.isNotBlank()) {
                scope.launch {
                    try { withContext(Dispatchers.IO) { reportWatchtimeNow(prevId, prevPos / 1000.0, true) } } catch (e: Exception) { AppLog.swallowed("watchtime", e) }
                }
            }
            val track = queueState.value.getOrNull(index)
            if (track != null) {
                indexState.value = index
                currentTrackState.value = track
                // A fresh play loads the original; any Sing render the player
                // was holding is no longer what's playing.
                singAppliedKeyState.value = ""
                playedIdsState.value = playedIdsState.value + track.id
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
                    if (track.localUri != null && !localFileMissing(track.localUri)) {
                        controller.setMediaItem(
                            MediaItem.Builder()
                                .setMediaId(track.id)
                                .setUri(Uri.parse(track.localUri))
                                .apply { localMimeType(track.localUri)?.let { setMimeType(it) } }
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
                                if (t.localUri != null && !localFileMissing(t.localUri)) {
                                    built += MediaItem.Builder()
                                        .setMediaId(t.id)
                                        .setUri(Uri.parse(t.localUri))
                                        .apply { localMimeType(t.localUri)?.let { setMimeType(it) } }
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
                                        .setUri(Uri.parse(withCacheKey(url, t.id)))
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
                            .setUri(Uri.parse(withCacheKey(localUrl, track.id)))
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

    /** Put the original (stream or download) back at the current position. */
    fun restoreOriginalFromSing() {
        if (singAppliedKeyState.value.isBlank()) return
        singAppliedKeyState.value = ""
        val controller = controllerState.value ?: return
        val index = indexState.value
        if (index !in queueState.value.indices) return
        val pos = controller.currentPosition
        val wasPlaying = controller.playWhenReady
        playAt(index, true)
        if (pos > 1000L) {
            scope.launch {
                repeat(120) {
                    delay(250)
                    val c = controllerState.value ?: return@repeat
                    if (c.playbackState == Player.STATE_READY) {
                        c.seekTo(pos)
                        if (wasPlaying) c.play()
                        return@repeat
                    }
                }
            }
        } else if (wasPlaying) {
            scope.launch {
                repeat(40) {
                    delay(250)
                    val c = controllerState.value ?: return@repeat
                    if (c.playbackState == Player.STATE_READY) {
                        c.play()
                        return@repeat
                    }
                }
            }
        }
    }

    // Sing readiness (model downloaded), rechecked when toggled/model changes.
    LaunchedEffect(singOnState.value, singModelState.value) {
        val st = try {
            withContext(Dispatchers.IO) { SingEngine.status() }
        } catch (e: Exception) {
            AppLog.swallowed("sing-ready", e)
            null
        }
        singReadyState.value = st?.installed == true
        if (singReadyState.value) {
            withContext(Dispatchers.IO) { SingEngine.setModel(singModelState.value) }
        }
    }

    // Start (or restart) preparation for the current song whenever the inputs
    // change; cancel + restore the original when Sing no longer applies.
    LaunchedEffect(
        currentTrackState.value.id, singOnState.value, singLevelState.value,
        singModelState.value, singReadyState.value, jamActiveState.value
    ) {
        if (jamActiveState.value) {
            cancelSingPrep()
            singAppliedKeyState.value = ""
            return@LaunchedEffect
        }
        if (!singOnState.value || singLevelState.value >= 100 || !singReadyState.value) {
            cancelSingPrep()
            restoreOriginalFromSing()
            return@LaunchedEffect
        }
        maybeStartSingPrep(currentTrackState.value)
    }

    // Resume on open: once the controller exists, play the restored track
    // and seek to where it was left (once per launch).
    LaunchedEffect(controllerState.value) {
        val c = controllerState.value ?: return@LaunchedEffect
        if (!resumePendingState.value) return@LaunchedEffect
        resumePendingState.value = false
        if (indexState.value in queueState.value.indices) {
            playAt(indexState.value, true)
        }
        if (restoredPositionMs > 1000L) {
            var seeked = false
            repeat(120) {
                if (seeked) return@repeat
                delay(250)
                if (c.playbackState == Player.STATE_READY) {
                    c.seekTo(restoredPositionMs)
                    seeked = true
                }
            }
        }
    }

    DisposableEffect(controllerState.value) {
        val controller = controllerState.value
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingState.value = isPlaying
                if (isPlaying) {
                    retriedIdState.value = null
                } else {
                    persistPickup(controller?.currentPosition ?: 0L)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (!gaplessActiveState.value) return
                val pos = controller?.currentMediaItemIndex ?: return
                val qi = timelineBaseState.value + pos
                val t = queueState.value.getOrNull(qi) ?: return
                indexState.value = qi
                currentTrackState.value = t
                if (singAppliedKeyState.value.isNotBlank() &&
                    !singAppliedKeyState.value.startsWith("${t.id}|")
                ) {
                    singAppliedKeyState.value = ""
                }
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
                AppLog.e(
                    "playback",
                    "code=${error.errorCode} ${error.errorCodeName} msg=${error.message}$causeText$responseText track=${currentTrackState.value.id}$proxyText"
                )
                errorState.value =
                    "Playback error ${error.errorCodeName}: ${error.message}$causeText$responseText$proxyText"
                // One automatic retry via the file path (HLS is the primary
                // path on Android; see playAt call sites). A local file that
                // vanished (deleted download, cleared cache) retries too:
                // playAt then falls back to streaming the song.
                val track = currentTrackState.value
                if (retriedIdState.value != track.id &&
                    (track.localUri == null || localFileMissing(track.localUri)) &&
                    indexState.value >= 0
                ) {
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
    LaunchedEffect(speedState.value, transposeState.value, keepPitchState.value, controllerState.value) {
        try {
            // Transpose is a pitch multiplier. With keep-pitch on (default) the
            // speed change alone does not move pitch; with it off the pitch
            // follows the speed, like a record.
            val transposePitch = Math.pow(2.0, transposeState.value / 12.0).toFloat()
            val pitch = if (keepPitchState.value) transposePitch else speedState.value * transposePitch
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
        if (queueState.value.map { it.id } != queue.map { it.id }) {
            playedIdsState.value = emptySet()
        }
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
                try { withContext(Dispatchers.IO) { reportWatchtimeNow(prevId, prevPos / 1000.0, true) } } catch (e: Exception) { AppLog.swallowed("watchtime", e) }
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
                    singStatus = singStatusState.value,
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
                        keepPitch = keepPitchState.value,
                        onKeepPitchChange = { on -> keepPitchState.value = on; persistSetting("keep_pitch", on) },
                        resumeOnOpen = resumeOnOpenState.value,
                        onResumeOnOpenChange = { on -> resumeOnOpenState.value = on; persistSetting("resume_on_open", on) },
                        audioCache = audioCacheState.value,
                        onAudioCacheChange = { on -> audioCacheState.value = on; persistSetting("audio_cache", on) },
                        shuffleUnplayed = shuffleUnplayedState.value,
                        onShuffleUnplayedChange = { on -> shuffleUnplayedState.value = on; persistSetting("shuffle_unplayed_albums", on) },
                        animBg = animBgState.value,
                        onAnimBgChange = { on -> animBgState.value = on; persistSetting("anim_bg", on) },
                        themeId = themeId,
                        themeOptions = themeOptions,
                        onThemeIdChange = onThemeIdChange,
                        singOn = singOnState.value,
                        onSingOnChange = { on ->
                            singOnState.value = on
                            SingSettings.save(context, on, singLevelState.value, singModelState.value)
                            if (!on) cancelSingPrep()
                        },
                        singLevel = singLevelState.value,
                        onSingLevelChange = { level ->
                            singLevelState.value = level
                            SingSettings.save(context, singOnState.value, level, singModelState.value)
                        },
                        singModel = singModelState.value,
                        onSingModelChange = { model ->
                            singModelState.value = model
                            SingSettings.save(context, singOnState.value, singLevelState.value, model)
                            scope.launch(Dispatchers.IO) { SingEngine.setModel(model) }
                        }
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
                    // One solid card, like every other card in the app. It used
                    // to be translucent over the dismiss background and the page
                    // behind it, and the stacked layers read as a thick band of
                    // a different shade across the middle of the card.
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
