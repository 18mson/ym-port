package com.ymport

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import uniffi.ytm_core.CoreLyricSource
import uniffi.ytm_core.CoreLyricsListener
import uniffi.ytm_core.CoreLyricsSet
import uniffi.ytm_core.CoreLyricsExtras
import uniffi.ytm_core.lyricsExtras
import uniffi.ytm_core.manualLyricsSearch
import uniffi.ytm_core.saveCustomLyrics
import uniffi.ytm_core.getLyricsSet
import uniffi.ytm_core.getLyricsSetStreaming
import uniffi.ytm_core.contentLanguages
import androidx.compose.ui.draw.alpha

private fun filterLyricsSet(set: CoreLyricsSet, disabledProviders: Set<String>): CoreLyricsSet {
    if (disabledProviders.isEmpty()) return set
    val filtered = set.sources.filter { it.providerKey !in disabledProviders }
    return if (filtered.size == set.sources.size) set else CoreLyricsSet(filtered, set.error)
}

suspend fun fetchLyricsFor(
    track: TrackItem,
    durationMs: Long,
    disabledProviders: Set<String> = emptySet()
): CoreLyricsSet {
    val secs = parseDurationSecs(track.duration).takeIf { it > 0 }
        ?: (durationMs / 1000).takeIf { it > 0 } ?: 0L
    val set = withContext(Dispatchers.IO) {
        getLyricsSet(track.id, track.title, track.artist, track.album, secs)
    }
    return filterLyricsSet(set, disabledProviders)
}

/** Streams partial lyrics sets on [onPartial] as each provider completes,
 *  returning the final complete [CoreLyricsSet]. */
suspend fun fetchLyricsStreaming(
    track: TrackItem,
    durationMs: Long,
    disabledProviders: Set<String> = emptySet(),
    onPartial: (CoreLyricsSet) -> Unit
): CoreLyricsSet {
    val secs = parseDurationSecs(track.duration).takeIf { it > 0 }
        ?: (durationMs / 1000).takeIf { it > 0 } ?: 0L
    val listener = object : CoreLyricsListener {
        override fun onLyrics(set: CoreLyricsSet) {
            val filtered = filterLyricsSet(set, disabledProviders)
            if (filtered.sources.isNotEmpty()) {
                onPartial(filtered)
            }
        }
    }
    val set = withContext(Dispatchers.IO) {
        getLyricsSetStreaming(track.id, track.title, track.artist, track.album, secs, listener)
    }
    return filterLyricsSet(set, disabledProviders)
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
    var userPickedSource by remember(track.id) { mutableStateOf(false) }
    var translateOn by remember(track.id) { mutableStateOf(false) }
    // Translation target language, remembered across songs (defaults to the
    // historical "id" so existing users see no change until they pick another).
    var translationLang by remember {
        mutableStateOf(
            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getString("lyrics_translation_lang", "id") ?: "id"
        )
    }
    var translationLanguages by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var showTranslationPicker by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            translationLanguages = withContext(Dispatchers.IO) { contentLanguages() }.mapNotNull {
                val i = it.indexOf('|')
                if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
            }
        } catch (e: Exception) { }
    }
    // Romaji and furigana are Japanese-lyrics only, and remembered across songs.
    var romajiOn by remember {
        mutableStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("lyrics_romaji", false))
    }
    var furiganaOn by remember {
        mutableStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("lyrics_furigana", false))
    }
    // Look prefs (Fase 3.4): romanized-only lines, text scale and weight.
    var romanOnly by remember {
        mutableStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("lyrics_roman_only", false))
    }
    var lyricScale by remember {
        mutableFloatStateOf(
            LyricsTiming.clampScale(
                context.getSharedPreferences("settings", Context.MODE_PRIVATE).getFloat("lyrics_scale", 1f)
            )
        )
    }
    var lyricWeightKey by remember {
        mutableStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("lyrics_weight", "normal") ?: "normal")
    }
    val lyricWeightFont = lyricWeightFromKey(lyricWeightKey)
    // Trim: extra delay added to the offset by sync type (upstream
    // lyric_trim_word / lyric_trim_line are part of its offset too).
    var trimWordMs by remember {
        mutableIntStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getInt("lyrics_trim_word_ms", 0))
    }
    var trimLineMs by remember {
        mutableIntStateOf(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getInt("lyrics_trim_line_ms", 0))
    }
    var decoScale by remember {
        mutableFloatStateOf(
            LyricsTiming.clampDecoScale(
                context.getSharedPreferences("settings", Context.MODE_PRIVATE).getFloat("lyrics_deco_scale", 1f)
            )
        )
    }
    val disabledProviders = remember(context) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getStringSet("disabled_lyric_providers", emptySet()) ?: emptySet()
    }
    var extras by remember(track.id, selected) { mutableStateOf<CoreLyricsExtras?>(null) }
    var extrasLoading by remember(track.id, selected) { mutableStateOf(false) }
    var showManual by remember(track.id) { mutableStateOf(false) }
    var manualMsg by remember(track.id) { mutableStateOf<String?>(null) }
    // Timing offset: global (all songs) + per-song/source, persisted.
    var showOffsetDialog by remember(track.id) { mutableStateOf(false) }
    var globalOffsetMs by remember { mutableIntStateOf(readGlobalLyricsOffsetMs(context)) }
    val currentProviderKey = sources?.getOrNull(selected)?.providerKey ?: ""
    var songOffsetMs by remember(track.id, currentProviderKey) {
        mutableStateOf(readSongLyricsOffsetMs(context, track.id, currentProviderKey))
    }
    val effectiveOffsetMs = LyricsTiming.effective(globalOffsetMs, songOffsetMs) +
        if (sources?.getOrNull(selected)?.sync == "word") trimWordMs else trimLineMs
    val lyricPosMs = LyricsTiming.adjusted(positionMs, effectiveOffsetMs)

    LaunchedEffect(translateOn, translationLang, romajiOn, furiganaOn, romanOnly, selected, sources) {
        val srcNow = sources?.getOrNull(selected) ?: return@LaunchedEffect
        val japanese = isJapaneseLyrics(srcNow)
        if (!translateOn && !(japanese && (romajiOn || furiganaOn || romanOnly))) {
            extras = null
            return@LaunchedEffect
        }
        extrasLoading = true
        try {
            extras = withContext(Dispatchers.IO) {
                lyricsExtras(track.id, srcNow.providerKey, srcNow.lines.map { it.text }, translationLang, translateOn)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.swallowed("lyrics-extras", e)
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
            val res = fetchLyricsStreaming(track, durationMs, disabledProviders) { partial ->
                if (partial.sources.isNotEmpty()) {
                    val prevKey = sources?.getOrNull(selected)?.providerKey
                    sources = partial.sources
                    selected = if (userPickedSource && prevKey != null) {
                        partial.sources.indexOfFirst { it.providerKey == prevKey }.takeIf { it >= 0 } ?: 0
                    } else 0
                }
            }
            if (res.sources.isEmpty()) error = res.error.ifBlank { "No lyrics for this song" }
            else {
                val prevKey = sources?.getOrNull(selected)?.providerKey
                sources = res.sources
                selected = if (userPickedSource && prevKey != null) {
                    res.sources.indexOfFirst { it.providerKey == prevKey }.takeIf { it >= 0 } ?: 0
                } else 0
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Couldn't load lyrics: ${e.message}"
        }
    }

    val srcs = sources
    val src = srcs?.getOrNull(selected.coerceIn(0, (srcs.size - 1).coerceAtLeast(0)))
    val synced = src?.sync != "none" && src != null
    val currentIndex = if (synced && src != null) src.lines.indexOfLast { it.startMs <= lyricPosMs } else -1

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
            IconButton(onClick = { showOffsetDialog = true }) {
                Icon(Icons.Default.Timer, contentDescription = "Lyrics timing offset")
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
                                onClick = {
                                    userPickedSource = true
                                    selected = i
                                },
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
                        label = { Text("Translation") }
                    )
                    TextButton(
                        onClick = { showTranslationPicker = true },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(translationLang.uppercase())
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose translation language")
                    }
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

                if (showTranslationPicker) {
                    AlertDialog(
                        onDismissRequest = { showTranslationPicker = false },
                        title = { Text("Translation language") },
                        text = {
                            if (translationLanguages.isEmpty()) {
                                Text("Loading languages…")
                            } else {
                                LazyColumn(modifier = Modifier.height(360.dp)) {
                                    items(translationLanguages) { (code, label) ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                translationLang = code
                                                translateOn = true
                                                context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                                    .edit().putString("lyrics_translation_lang", code).apply()
                                                showTranslationPicker = false
                                            }.padding(vertical = 4.dp)
                                        ) {
                                            RadioButton(selected = code == translationLang, onClick = {
                                                translationLang = code
                                                translateOn = true
                                                context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                                    .edit().putString("lyrics_translation_lang", code).apply()
                                                showTranslationPicker = false
                                            })
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(label)
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showTranslationPicker = false }) { Text("Close") }
                        }
                    )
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
                    if (synced && currentIndex == -1 && source.lines.isNotEmpty() && lyricPosMs < source.lines[0].startMs && source.lines[0].startMs > 1500) {
                        item {
                            InstrumentalNotes(
                                progress = (lyricPosMs.toFloat() / source.lines[0].startMs.toFloat()).coerceIn(0f, 1f)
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
                                    if (span > 0) ((lyricPosMs - line.startMs).toFloat() / span).coerceIn(0f, 1f) else 1f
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
                            val romanLineForIdx = extras?.roman?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                            val romanOnlyActive = romanOnly && isJapanese && romanLineForIdx != null
                            val annotated = if (isCurrent && !romanOnlyActive) {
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
                                        val f = if (ce > cs) ((lyricPosMs - cs).toFloat() / (ce - cs).toFloat()).coerceIn(0f, 1f)
                                        else if (lyricPosMs >= ce) 1f else 0f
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
                            val lineBaseStyle = if (isCurrent) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleMedium
                            val displayStyle = lineBaseStyle.copy(
                                fontSize = lineBaseStyle.fontSize * lyricScale,
                                lineHeight = lineBaseStyle.lineHeight * lyricScale,
                                fontWeight = if (isCurrent) FontWeight.Bold else lyricWeightFont
                            )
                            Column {
                            if (furiganaSegs != null && !romanOnlyActive) {
                                FuriganaLine(
                                    segments = furiganaSegs,
                                    isCurrent = isCurrent,
                                    // Only the active line reads the ticking position, so
                                    // the rest don't recompose (and re-measure) every tick.
                                    positionMs = if (isCurrent) lyricPosMs else line.startMs,
                                    lineStartMs = line.startMs,
                                    lineEndMs = nextStart,
                                    baseStyle = displayStyle,
                                    restWeight = lyricWeightFont,
                                    baseColor = animatedColor,
                                    currentColor = primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = synced) { onSeek(line.startMs) }
                                        .padding(vertical = 7.dp, horizontal = 8.dp)
                                )
                            } else {
                                Text(
                                    text = annotated ?: buildAnnotatedString { append(if (romanOnlyActive) romanLineForIdx!! else line.text) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = synced) { onSeek(line.startMs) }
                                        .padding(vertical = 7.dp, horizontal = 8.dp),
                                    style = displayStyle,
                                    color = if (annotated != null) primary else animatedColor
                                )
                            }
                            if (((romajiOn && isJapanese) || translateOn) && extras != null) {
                                val romanLine = extras?.roman?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                val transLine = extras?.trans?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                                if (romajiOn && isJapanese && romanLine != null && !romanOnlyActive) {
                                    Text(
                                        romanLine,
                                        style = if (isCurrent) {
                                            MaterialTheme.typography.bodyLarge.copy(
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = MaterialTheme.typography.bodyLarge.fontSize * decoScale,
                                                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * decoScale
                                            )
                                        } else {
                                            MaterialTheme.typography.bodySmall.copy(
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                                fontSize = MaterialTheme.typography.bodySmall.fontSize * decoScale,
                                                lineHeight = MaterialTheme.typography.bodySmall.lineHeight * decoScale
                                            )
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isCurrent) 0.95f else 0.8f),
                                        modifier = Modifier.padding(start = 8.dp, top = 2.dp)
                                    )
                                }
                                if (translateOn && transLine != null) {
                                    Text(
                                        transLine,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = MaterialTheme.typography.bodySmall.fontSize * decoScale,
                                            lineHeight = MaterialTheme.typography.bodySmall.lineHeight * decoScale
                                        ),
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
                                // Icon-first status: while downloading just the
                                // percentage, once downloaded just the check.
                                Icon(
                                    if (downloaded) Icons.Default.Check else Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (downloaded) MaterialTheme.colorScheme.primary
                                    else Color.Unspecified
                                )
                                if (downloadProgress != null) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "${(downloadProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                } else if (!downloaded) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "Download",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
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
        ManualLyricsDialog(
            track = track,
            durationMs = durationMs,
            onDismiss = { showManual = false },
            onPickSource = { res, idx ->
                sources = res
                selected = idx
            },
            onSaved = { fetched ->
                if (fetched != null) {
                    sources = fetched
                    selected = 0
                }
                manualMsg = "Custom lyrics saved"
                showManual = false
            }
        )
    }

    if (showOffsetDialog) {
        AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text("Lyrics timing & look") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Positive delays the lyrics, negative brings them earlier. " +
                            "The per-song offset applies to this source only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "All songs: ${LyricsTiming.formatOffset(globalOffsetMs)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = globalOffsetMs.toFloat(),
                        onValueChange = { globalOffsetMs = ((it / 100f).roundToInt() * 100).coerceIn(-5000, 5000) },
                        onValueChangeFinished = { writeGlobalLyricsOffsetMs(context, globalOffsetMs) },
                        valueRange = -5000f..5000f,
                        steps = 99
                    )
                    Text(
                        "This song (this source): ${songOffsetMs?.let { LyricsTiming.formatOffset(it) } ?: "none"}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = (songOffsetMs ?: 0).toFloat(),
                        onValueChange = {
                            val v = ((it / 100f).roundToInt() * 100).coerceIn(-5000, 5000)
                            songOffsetMs = if (v == 0) null else v
                        },
                        onValueChangeFinished = {
                            writeSongLyricsOffsetMs(context, track.id, currentProviderKey, songOffsetMs)
                        },
                        valueRange = -5000f..5000f,
                        steps = 99
                    )
                    Text(
                        "Word-timing trim: ${LyricsTiming.formatOffset(trimWordMs)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = trimWordMs.toFloat(),
                        onValueChange = { trimWordMs = ((it / 100f).roundToInt() * 100).coerceIn(0, 2000) },
                        onValueChangeFinished = {
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putInt("lyrics_trim_word_ms", trimWordMs).apply()
                        },
                        valueRange = 0f..2000f,
                        steps = 19
                    )
                    Text(
                        "Line-timing trim: ${LyricsTiming.formatOffset(trimLineMs)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = trimLineMs.toFloat(),
                        onValueChange = { trimLineMs = ((it / 100f).roundToInt() * 100).coerceIn(0, 2000) },
                        onValueChangeFinished = {
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putInt("lyrics_trim_line_ms", trimLineMs).apply()
                        },
                        valueRange = 0f..2000f,
                        steps = 19
                    )
                    Text(
                        "Text size: ${"%.1f".format(lyricScale)}×",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = lyricScale,
                        onValueChange = { lyricScale = LyricsTiming.clampScale((it * 10).roundToInt() / 10f) },
                        onValueChangeFinished = {
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putFloat("lyrics_scale", lyricScale).apply()
                        },
                        valueRange = LyricsTiming.SCALE_MIN..LyricsTiming.SCALE_MAX,
                        steps = 11
                    )
                    Text("Text weight", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("normal" to "Normal", "medium" to "Medium", "semibold" to "SemiBold", "bold" to "Bold", "extrabold" to "ExtraBold").forEach { (key, label) ->
                            FilterChip(
                                selected = lyricWeightKey == key,
                                onClick = {
                                    lyricWeightKey = key
                                    context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                        .edit().putString("lyrics_weight", key).apply()
                                },
                                label = { Text(label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Text(
                        "Romanization/translation size: ${"%.1f".format(decoScale)}×",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = decoScale,
                        onValueChange = { decoScale = LyricsTiming.clampDecoScale((it * 10).roundToInt() / 10f) },
                        onValueChangeFinished = {
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putFloat("lyrics_deco_scale", decoScale).apply()
                        },
                        valueRange = LyricsTiming.DECO_MIN..LyricsTiming.DECO_MAX,
                        steps = 13
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Romanized lyrics only", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Show the romanization in place of each line, where available (Japanese lines).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = romanOnly,
                            onCheckedChange = { on ->
                                romanOnly = on
                                context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                    .edit().putBoolean("lyrics_roman_only", on).apply()
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            songOffsetMs = null
                            writeSongLyricsOffsetMs(context, track.id, currentProviderKey, null)
                        }) { Text("Reset this song") }
                        TextButton(onClick = {
                            globalOffsetMs = 0
                            writeGlobalLyricsOffsetMs(context, 0)
                            songOffsetMs = null
                            writeSongLyricsOffsetMs(context, track.id, currentProviderKey, null)
                            lyricScale = 1f
                            lyricWeightKey = "normal"
                            romanOnly = false
                            trimWordMs = 0
                            trimLineMs = 0
                            decoScale = 1f
                            context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                                .edit().putFloat("lyrics_scale", 1f).putString("lyrics_weight", "normal")
                                .putBoolean("lyrics_roman_only", false)
                                .putInt("lyrics_trim_word_ms", 0).putInt("lyrics_trim_line_ms", 0)
                                .putFloat("lyrics_deco_scale", 1f).apply()
                        }) { Text("Reset all") }
                    }
                    Text(
                        "Effective: ${LyricsTiming.formatOffset(effectiveOffsetMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showOffsetDialog = false }) { Text("Done") }
            }
        )
    }
}

/** The “Search other lyrics” dialog: manual search, pick a source, save it as
 * this song's custom lyrics. Extracted from LyricsPage (states are local to
 * the dialog; results/saving report back through the callbacks). */
@Composable
private fun ManualLyricsDialog(
    track: TrackItem,
    durationMs: Long,
    onDismiss: () -> Unit,
    onPickSource: (List<CoreLyricSource>, Int) -> Unit,
    onSaved: (List<CoreLyricSource>?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dialogContext = LocalContext.current
    var disabledProviders by remember {
        mutableStateOf(
            dialogContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getStringSet("disabled_lyric_providers", emptySet()) ?: emptySet()
        )
    }
    fun setProviderDisabled(key: String, disabled: Boolean) {
        val next = disabledProviders.toMutableSet()
        if (disabled) next.add(key) else next.remove(key)
        disabledProviders = next
        dialogContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putStringSet("disabled_lyric_providers", next).apply()
    }
    var mTitle by remember(track.id) { mutableStateOf(track.title) }
    var mArtist by remember(track.id) { mutableStateOf(track.artist) }
    var mAlbum by remember(track.id) { mutableStateOf(track.album) }
    var mDuration by remember(track.id) { mutableStateOf(track.duration) }
    var mBusy by remember { mutableStateOf(false) }
    var mError by remember { mutableStateOf<String?>(null) }
    var mResults by remember { mutableStateOf<List<CoreLyricSource>?>(null) }
    var mSelectedKey by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { onDismiss() },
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
                    Text(
                        "Hidden sources are skipped automatically, but stay searchable here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                        onPickSource(res, idx)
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
                                    val providerHidden = sp.providerKey in disabledProviders
                                    TextButton(
                                        onClick = { setProviderDisabled(sp.providerKey, !providerHidden) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            if (providerHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            if (providerHidden) "Hidden — tap to show" else "Hide this source",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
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
                TextButton(onClick = { onDismiss() }) { Text("Close") }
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
                                try {
                                    onSaved(fetchLyricsFor(track, durationMs).sources)
                                } catch (e: Exception) {
                                    AppLog.swallowed("lyrics-custom-save-refetch", e)
                                    onSaved(null)
                                }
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

private fun lyricWeightFromKey(key: String): FontWeight = when (key) {
    "medium" -> FontWeight.Medium
    "semibold" -> FontWeight.SemiBold
    "bold" -> FontWeight.Bold
    "extrabold" -> FontWeight.ExtraBold
    else -> FontWeight.Normal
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
    restWeight: FontWeight = FontWeight.Normal,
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
                                        fontWeight = if (f > 0.02f) FontWeight.Bold else restWeight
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
                        style = baseStyle.copy(fontWeight = if (isCurrent) FontWeight.Bold else restWeight),
                        color = segColor,
                        softWrap = false
                    )
                }
            }
        }
    }
}
