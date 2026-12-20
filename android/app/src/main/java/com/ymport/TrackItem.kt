package com.ymport

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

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


/**
 * MIME type for a local audio file URI, by extension. Explicit types keep
 * ExoPlayer's type inference from having to guess — notably legacy `.ts`
 * downloads (concatenated MPEG-TS segments, not an HLS playlist) and `.opus`.
 */
internal fun localMimeType(uri: String): String? = when (uri.substringAfterLast('.', "").lowercase()) {
    "m4a" -> "audio/mp4"
    "opus", "ogg", "oga" -> "audio/ogg"
    "mp3" -> "audio/mpeg"
    "wav" -> "audio/wav"
    "flac" -> "audio/flac"
    "webm" -> "audio/webm"
    "ts" -> "video/mp2t"
    else -> null
}

/** Whether [uri] is a `file://` URI whose file is no longer on disk. */
internal fun localFileMissing(uri: String?): Boolean {
    if (uri == null || !uri.startsWith("file://")) return false
    return try {
        // java.net.URI (not android.net.Uri): percent-decoded path, JVM-testable.
        val path = java.net.URI(uri).path ?: return false
        !java.io.File(path).isFile
    } catch (e: Exception) {
        false
    }
}

internal fun fmtMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}


internal fun parseDurationSecs(duration: String): Long {
    val parts = duration.trim().split(":")
    if (parts.size !in 1..2) return 0L
    val secs = parts.getOrNull(parts.size - 1)?.toLongOrNull() ?: return 0L
    val mins = if (parts.size == 2) parts[0].toLongOrNull() ?: 0L else 0L
    return mins * 60 + secs
}

