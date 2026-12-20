package com.ymport

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ytm_core.deleteDownload
import uniffi.ytm_core.downloadCancel
import uniffi.ytm_core.downloadClearKept
import uniffi.ytm_core.downloadIsIndexed
import uniffi.ytm_core.downloadProgress
import uniffi.ytm_core.downloadRelist
import uniffi.ytm_core.downloadSetCleanup
import uniffi.ytm_core.downloadTagKept
import uniffi.ytm_core.downloadTrack
import uniffi.ytm_core.downloadedTracks
import uniffi.ytm_core.fetchCollectionTracks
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

    /** Ask the download in flight to stop (core checks between chunks). */
    fun cancelActive() {
        try {
            downloadCancel()
        } catch (e: Exception) {
            AppLog.swallowed("downloads-cancel", e)
        }
    }

    /**
     * Download one song through the core downloader (Settings › Downloads
     * choices apply). [listId]/[listTitle]/[listAlbum] place the file in
     * its list's folder when folder-per-list is on; [keptPlaylistId] tags
     * the file for kept-playlist cleanup. The core streams the file in
     * chunks now, so [onProgress] follows its byte progress (0.05 until the
     * size is known, 1 on success) and [cancelActive] stops it mid-file,
     * discarding the partial song. Returns null on success, an error
     * message otherwise.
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
        // Poll the core's byte progress while the blocking fetch runs.
        val poller = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    val p = downloadProgress()
                    if (p.active && p.total > 0) {
                        onProgress((p.done.toFloat() / p.total).coerceIn(0.05f, 0.98f))
                    }
                } catch (e: Exception) {
                    AppLog.swallowed("downloads-progress", e)
                }
                delay(250)
            }
        }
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
        } finally {
            poller.cancel()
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
        // Liked Music rides along as a kept list while the setting is on.
        val kept = keptPlaylists(context).toMutableSet().apply {
            if (likedDownloadsEnabled(context)) add(LIKED_MUSIC_ID)
        }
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

    // -- Download liked songs (Settings › Downloads) ---------------------------
    // Upstream treats Liked Music as a kept playlist ("LM"): with the setting
    // on, liked songs download as they are liked (and the whole liked list is
    // synced at startup / when the list opens). Files downloaded *for* liking
    // are remembered here so unliking deletes only those (with cleanup on),
    // never a file the listener downloaded by hand.

    const val LIKED_MUSIC_ID = "LM"
    const val LIKED_VIDEOS_ID = "FEmusic_liked_videos"

    fun likedDownloadsEnabled(context: Context): Boolean =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("download_liked", false)

    private fun autoLikedIds(context: Context): MutableSet<String> =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getStringSet("auto_liked_downloads", emptySet())?.toMutableSet() ?: mutableSetOf()

    private fun recordAutoLiked(context: Context, id: String) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit().putStringSet("auto_liked_downloads", autoLikedIds(context).apply { add(id) }).apply()
    }

    private fun unrecordAutoLiked(context: Context, id: String) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs.edit().putStringSet("auto_liked_downloads", autoLikedIds(context).apply { remove(id) }).apply()
    }

    /** After a song is liked: download it when the setting is on. */
    suspend fun onSongLiked(context: Context, item: TrackItem) {
        if (!likedDownloadsEnabled(context)) return
        if (isDownloaded(context, item.id)) {
            recordAutoLiked(context, item.id)
            return
        }
        val err = download(
            context, item,
            listId = LIKED_MUSIC_ID, listTitle = "Liked Songs", listAlbum = false,
            keptPlaylistId = LIKED_MUSIC_ID
        )
        if (err == null) recordAutoLiked(context, item.id) else AppLog.w("downloads-liked", err)
    }

    /** After a song is unliked: with cleanup on, delete a file that was only
     *  ever downloaded because of the like. When kept playlists exist the
     *  delete is left to their relist sync (the file may be kept for one of
     *  them too); the core decides only once every kept list is loaded. */
    fun onSongUnliked(context: Context, id: String) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("kept_cleanup", false)) return
        if (id !in autoLikedIds(context)) return
        unrecordAutoLiked(context, id)
        if (keptPlaylists(context).isNotEmpty()) return
        try {
            val err = deleteDownload(id)
            if (err.isNotBlank()) AppLog.w("downloads-liked-unlike", err)
        } catch (e: Exception) {
            AppLog.swallowed("downloads-liked-unlike", e)
        }
    }

    /**
     * Sync the liked list: download every liked song not on disk yet.
     * Returns how many were downloaded. The core's collection fetch returns
     * the list whole (continuations are the player's paging concern; liked
     * lists are fetched here in one page like the Liked Songs screen does).
     */
    suspend fun syncLikedDownloads(context: Context): Int = withContext(Dispatchers.IO) {
        if (!likedDownloadsEnabled(context)) return@withContext 0
        val page = try {
            fetchCollectionTracks(LIKED_VIDEOS_ID, "playlist")
        } catch (e: Exception) {
            AppLog.swallowed("downloads-liked-sync", e)
            return@withContext 0
        }
        if (page.error.isNotBlank()) {
            AppLog.w("downloads-liked-sync", page.error)
            return@withContext 0
        }
        val tracks = page.tracks.map { it.toItem() }
        var downloaded = 0
        for (t in tracks) {
            if (isDownloaded(context, t.id)) {
                recordAutoLiked(context, t.id)
                continue
            }
            val err = download(
                context, t,
                listId = LIKED_MUSIC_ID, listTitle = "Liked Songs", listAlbum = false,
                keptPlaylistId = LIKED_MUSIC_ID
            )
            if (err == null) {
                downloaded++
                recordAutoLiked(context, t.id)
            } else {
                AppLog.w("downloads-liked-sync", "${t.id}: $err")
            }
        }
        // Reconcile with cleanup (unliked elsewhere since the last sync).
        if (tracks.isNotEmpty()) {
            relist(context, mapOf(LIKED_MUSIC_ID to tracks.map { it.id }))
        }
        downloaded
    }

    /** Downloads grouped by the folder they were saved in ("Downloads" for the
     *  loose folder itself), first-seen order — Library › Downloads sections. */
    fun groupByFolder(tracks: List<DownloadedTrack>): List<Pair<String, List<DownloadedTrack>>> {
        val groups = LinkedHashMap<String, MutableList<DownloadedTrack>>()
        for (t in tracks) {
            val parent = t.file.parentFile?.name?.takeIf { it.isNotBlank() }
            val name = if (parent == null || parent == "downloads") "Downloads" else parent
            groups.getOrPut(name) { mutableListOf() }.add(t)
        }
        return groups.map { (name, list) -> name to list }
    }

    private val fileExts = listOf(".m4a", ".webm", ".opus", ".mp3", ".ts")
}
