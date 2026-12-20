package com.ymport

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ytm_core.deleteDownload
import uniffi.ytm_core.downloadClearKept
import uniffi.ytm_core.downloadIsIndexed
import uniffi.ytm_core.downloadRelist
import uniffi.ytm_core.downloadSetCleanup
import uniffi.ytm_core.downloadTagKept
import uniffi.ytm_core.downloadTrack
import uniffi.ytm_core.downloadedTracks
import java.io.File

/** Human size for a downloaded file, e.g. "4.2 MB" (truncated, locale-free). */
internal fun formatDownloadSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> {
        val tenths = bytes * 10 / (1024 * 1024)
        "${tenths / 10}.${tenths % 10} MB"
    }
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

/** One downloaded track: a file produced by the core downloader (tagged
 *  .m4a/.opus/.mp3 in filesDir/downloads, indexed in downloads.json), or a
 *  legacy `.ts` file from the pre-core downloader (see [Downloads.list]). */
data class DownloadedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val file: File,
    val thumbUrl: String = "",
    val sizeBytes: Long = file.length(),
)

object Downloads {

    fun dir(context: Context): File = File(context.filesDir, "downloads").apply { mkdirs() }

    private fun metaFile(context: Context, id: String): File = File(dir(context), "$id.json")

    fun isDownloaded(context: Context, id: String): Boolean = list(context).any { it.id == id }

    /**
     * Core-downloaded songs (indexed, file present) merged with legacy
     * pre-core `.ts` downloads still on disk (identified by their sidecar
     * JSON, kept playable and deletable). Sorted by title, as before.
     */
    fun list(context: Context): List<DownloadedTrack> {
        val core = try {
            downloadedTracks().map { t ->
                DownloadedTrack(t.id, t.title, t.artist, File(t.path), t.thumbUrl)
            }
        } catch (e: Exception) {
            AppLog.swallowed("downloads-list", e)
            emptyList()
        }
        val corePaths = core.map { it.file.absolutePath }.toSet()
        val coreIds = core.map { it.id }.toSet()
        val legacy = dir(context).listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".json") && fileExts.any { ext -> it.name.endsWith(ext) } }
            ?.filter { it.absolutePath !in corePaths }
            ?.map { file ->
                val id = file.name.substringBeforeLast('.')
                val meta = try {
                    JSONObject(metaFile(context, id).readText())
                } catch (e: Exception) {
                    null
                }
                DownloadedTrack(
                    id = id,
                    title = meta?.optString("title")?.takeIf { it.isNotBlank() } ?: id,
                    artist = meta?.optString("artist") ?: "",
                    file = file,
                    thumbUrl = meta?.optString("thumb") ?: "",
                )
            }
            ?.filter { it.id !in coreIds }
            ?: emptyList()
        return (core + legacy).sortedBy { it.title.lowercase() }
    }


    /** Share the downloaded file itself (via FileProvider) with other apps. */
    fun share(context: Context, track: DownloadedTrack) {
        try {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", track.file
            )
            val mime = when (track.file.extension.lowercase()) {
                "m4a" -> "audio/mp4"
                "opus", "ogg" -> "audio/ogg"
                "mp3" -> "audio/mpeg"
                "ts" -> "video/mp2t"
                else -> "audio/*"
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share download"))
        } catch (e: Exception) {
            AppLog.swallowed("downloads-share", e)
            Toast.makeText(context, "Couldn't share: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun delete(context: Context, track: DownloadedTrack) {
        val indexed = try {
            downloadIsIndexed(track.id)
        } catch (e: Exception) {
            false
        }
        if (indexed) {
            try {
                val err = deleteDownload(track.id)
                if (err.isNotBlank()) AppLog.w("downloads-delete", err)
            } catch (e: Exception) {
                AppLog.swallowed("downloads-delete", e)
            }
        } else {
            track.file.delete()
        }
        // A legacy sidecar, if this was a legacy file.
        metaFile(context, track.id).delete()
    }

    /**
     * Download one song through the core downloader (Settings › Downloads
     * choices apply). [listId]/[listTitle]/[listAlbum] place the file in
     * its list's folder when folder-per-list is on; [keptPlaylistId] tags
     * the file for kept-playlist cleanup. Progress is coarse (the core
     * call is one blocking fetch): 0.05 at start, 1 on success.
     * Returns null on success, an error message otherwise.
     */
    suspend fun download(
        context: Context,
        item: TrackItem,
        listId: String = "",
        listTitle: String = "",
        listAlbum: Boolean = false,
        keptPlaylistId: String? = null,
        onProgress: (Float) -> Unit = {}
    ): String? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        onProgress(0.05f)
        try {
            val res = downloadTrack(
                item.id, item.title, item.artist, item.artistId,
                item.album, item.albumId,
                parseDurationSecs(item.duration),
                item.thumbUrl,
                prefs.getString("download_format", "aac") ?: "aac",
                prefs.getString("download_lyrics", "synced") ?: "synced",
                prefs.getBoolean("download_folder_per_list", false),
                prefs.getBoolean("download_folder_per_artist", false),
                prefs.getBoolean("download_opus_only", false),
                listId, listTitle, listAlbum
            )
            if (!res.ok) {
                return@withContext res.error.ifBlank { "Download failed" }
            }
            if (keptPlaylistId != null) {
                try {
                    downloadTagKept(item.id, res.path, listOf(keptPlaylistId))
                } catch (e: Exception) {
                    AppLog.swallowed("downloads-tag-kept", e)
                }
            }
            onProgress(1f)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.swallowed("downloads-download", e)
            "Download failed: ${e.message}"
        }
    }

    // -- Kept-downloaded playlists -------------------------------------------
    // Ids persist in prefs; the core tracks which files were saved *for*
    // them (tag_kept) and deletes only on relist when cleanup is on.

    fun keptPlaylists(context: Context): Set<String> =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getStringSet("kept_playlists", emptySet()) ?: emptySet()

    fun setKeptPlaylist(context: Context, id: String, kept: Boolean) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val next = keptPlaylists(context).toMutableSet()
        if (kept) next.add(id) else next.remove(id)
        prefs.edit().putStringSet("kept_playlists", next).apply()
        if (!kept) {
            try {
                downloadClearKept(listOf(id))
            } catch (e: Exception) {
                AppLog.swallowed("downloads-clear-kept", e)
            }
        }
    }

    fun applyCleanupSetting(context: Context) {
        try {
            downloadSetCleanup(
                context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                    .getBoolean("kept_cleanup", false)
            )
        } catch (e: Exception) {
            AppLog.swallowed("downloads-cleanup-setting", e)
        }
    }

    /**
     * Reconcile kept playlists with the core after [tracks] (the current
     * playlist, read whole) changed: retags kept_for for this list and,
     * when every kept playlist is in [lists] and cleanup is on, deletes
     * songs no kept playlist lists any more. Returns deleted ids.
     */
    fun relist(context: Context, lists: Map<String, List<String>>): List<String> {
        val kept = keptPlaylists(context)
        val json = JSONArray().apply {
            for ((listId, songIds) in lists) {
                put(JSONArray().apply {
                    put(listId)
                    put(JSONArray(songIds))
                })
            }
        }.toString()
        return try {
            downloadRelist(kept.toList(), json)
        } catch (e: Exception) {
            AppLog.swallowed("downloads-relist", e)
            emptyList()
        }
    }

    private val fileExts = listOf(".m4a", ".webm", ".opus", ".mp3", ".ts")
}
