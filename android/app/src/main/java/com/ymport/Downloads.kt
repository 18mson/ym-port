package com.ymport

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import uniffi.ytm_core.startHlsProxy
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** One downloaded track: an audio file in filesDir/downloads plus its sidecar metadata. */
data class DownloadedTrack(
    val id: String,
    val title: String,
    val artist: String,
    val file: File,
    val thumbUrl: String = "",
)

object Downloads {
    fun dir(context: Context): File = File(context.filesDir, "downloads").apply { mkdirs() }

    private fun metaFile(context: Context, id: String): File = File(dir(context), "$id.json")
    private fun audioFile(context: Context, id: String, ext: String): File = File(dir(context), "$id.$ext")

    fun isDownloaded(context: Context, id: String): Boolean = list(context).any { it.id == id }

    fun list(context: Context): List<DownloadedTrack> {
        val d = dir(context)
        return d.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".json") && fileExts.any { ext -> it.name.endsWith(ext) } }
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
            ?.sortedBy { it.title.lowercase() }
            ?: emptyList()
    }

    fun delete(context: Context, track: DownloadedTrack) {
        track.file.delete()
        metaFile(context, track.id).delete()
    }

    /**
     * Download through the loopback proxy's HLS path (the file path is
     * refused with 403 on some networks, verified on device): fetch the
     * generated playlist, then each segment in order, concatenating the
     * MPEG-TS segments into one playable .ts file.
     * Returns null on success, an error message otherwise.
     */
    suspend fun download(context: Context, item: TrackItem, onProgress: (Float) -> Unit): String? =
        withContext(Dispatchers.IO) {
            val playlistUrl = try {
                startHlsProxy(item.id)
            } catch (e: Exception) {
                return@withContext "Couldn't start stream: ${e.message}"
            }
            if (playlistUrl.isBlank()) {
                return@withContext "Couldn't start stream: no track selected"
            }
            val ext = "ts"
            val out = audioFile(context, item.id, ext)
            val part = File(dir(context), "${item.id}.$ext.part")
            try {
                fun httpGet(url: String): HttpURLConnection =
                    (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 30_000
                    }

                fun errorBody(conn: HttpURLConnection): String = try {
                    conn.errorStream?.bufferedReader()?.readText()?.take(200) ?: ""
                } catch (e: Exception) {
                    ""
                }

                val playlistConn = httpGet(playlistUrl)
                if (playlistConn.responseCode !in 200..299) {
                    return@withContext "Download failed: HTTP ${playlistConn.responseCode} ${errorBody(playlistConn)}"
                }
                val segmentUrls = playlistConn.inputStream.bufferedReader().readLines()
                    .filter { it.startsWith("http") }
                if (segmentUrls.isEmpty()) {
                    return@withContext "Download failed: empty playlist"
                }
                part.outputStream().use { output ->
                    segmentUrls.forEachIndexed { index, segUrl ->
                        val conn = httpGet(segUrl)
                        if (conn.responseCode !in 200..299) {
                            throw IllegalStateException(
                                "segment ${index + 1}/${segmentUrls.size}: HTTP ${conn.responseCode} ${errorBody(conn)}"
                            )
                        }
                        conn.inputStream.use { input ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                            }
                        }
                        onProgress((index + 1).toFloat() / segmentUrls.size)
                    }
                }
                if (out.exists()) out.delete()
                if (!part.renameTo(out)) {
                    part.copyTo(out, overwrite = true)
                    part.delete()
                }
                metaFile(context, item.id).writeText(
                    JSONObject()
                        .put("title", item.title)
                        .put("artist", item.artist)
                        .put("thumb", item.thumbUrl)
                        .toString()
                )
                onProgress(1f)
                null
            } catch (e: Exception) {
                part.delete()
                "Download failed: ${e.message}"
            }
        }

    private val fileExts = listOf(".m4a", ".webm", ".opus", ".mp3", ".ts")
}
