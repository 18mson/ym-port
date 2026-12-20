package com.ymport

/**
 * Pure (de)serialisation of the pick-up queue snapshot saved by
 * `YtmPortApp` for "Resume playback when the app opens".
 *
 * Format: one track per line, fields separated by a tab, in TrackItem order:
 * id, title, artist, duration, thumbUrl, album, localUri, artistId, albumId,
 * explicit (0/1), setId, uploadEntity. Backslash, tab and newline inside a
 * field are escaped (`\\`, `\t`, `\n`) so titles cannot break the format.
 * Decoding is forgiving: malformed lines are skipped, never fatal.
 */
object QueueSaveCodec {

    fun encode(tracks: List<TrackItem>): String =
        tracks.joinToString("\n") { t ->
            listOf(
                t.id, t.title, t.artist, t.duration, t.thumbUrl, t.album,
                t.localUri ?: "", t.artistId, t.albumId,
                if (t.explicit) "1" else "0", t.setId, t.uploadEntity
            ).joinToString("\t") { escape(it) }
        }

    fun decode(raw: String?): List<TrackItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val f = line.split('\t').map { unescape(it) }
            if (f.size != 12 || f[0].isBlank()) return@mapNotNull null
            TrackItem(
                id = f[0], title = f[1], artist = f[2], duration = f[3],
                thumbUrl = f[4], album = f[5],
                localUri = f[6].takeIf { it.isNotBlank() },
                artistId = f[7], albumId = f[8], explicit = f[9] == "1",
                setId = f[10], uploadEntity = f[11]
            )
        }.toList()
    }

    private fun escape(value: String): String = buildString(value.length) {
        for (c in value) {
            when (c) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                else -> append(c)
            }
        }
    }

    private fun unescape(value: String): String {
        if ('\\' !in value) return value
        return buildString(value.length) {
            var i = 0
            while (i < value.length) {
                val c = value[i]
                if (c == '\\' && i + 1 < value.length) {
                    when (value[i + 1]) {
                        't' -> { append('\t'); i += 2 }
                        'n' -> { append('\n'); i += 2 }
                        '\\' -> { append('\\'); i += 2 }
                        else -> { append(c); i += 1 }
                    }
                } else {
                    append(c); i += 1
                }
            }
        }
    }
}
