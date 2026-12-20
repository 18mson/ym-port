package com.ymport

import android.content.Context

/**
 * Lyrics timing-offset storage.
 *
 * Global offset lives with the other settings (`lyrics_offset_ms` in the
 * "settings" prefs). Per-song offsets live in their own prefs file keyed
 * `"<videoId>|<providerKey>"` — the same key shape upstream uses
 * (`lyric_prefs.rs`), so a song corrected against one source is not
 * silently applied to a differently-timed source of the same song.
 */
internal fun readGlobalLyricsOffsetMs(context: Context): Int =
    context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        .getInt("lyrics_offset_ms", 0)

internal fun writeGlobalLyricsOffsetMs(context: Context, offsetMs: Int) {
    context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        .edit().putInt("lyrics_offset_ms", offsetMs).apply()
}

internal fun readSongLyricsOffsetMs(context: Context, videoId: String, providerKey: String): Int? {
    val prefs = context.getSharedPreferences("lyrics_offsets", Context.MODE_PRIVATE)
    val key = "$videoId|$providerKey"
    return if (prefs.contains(key)) prefs.getInt(key, 0) else null
}

internal fun writeSongLyricsOffsetMs(context: Context, videoId: String, providerKey: String, offsetMs: Int?) {
    val edit = context.getSharedPreferences("lyrics_offsets", Context.MODE_PRIVATE).edit()
    val key = "$videoId|$providerKey"
    if (offsetMs == null || offsetMs == 0) edit.remove(key) else edit.putInt(key, offsetMs)
    edit.apply()
}

/** Global + per-song offset for one (song, source) pair, in milliseconds. */
internal fun effectiveLyricsOffsetMs(context: Context, videoId: String, providerKey: String): Int =
    LyricsTiming.effective(
        readGlobalLyricsOffsetMs(context),
        readSongLyricsOffsetMs(context, videoId, providerKey)
    )
