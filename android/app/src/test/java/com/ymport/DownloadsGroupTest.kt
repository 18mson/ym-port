package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DownloadsGroupTest {

    private fun track(id: String, path: String) =
        DownloadedTrack(id, id, "", File(path))

    @Test
    fun groupsByFolderWithLooseFilesUnderDownloads() {
        val tracks = listOf(
            track("a", "/files/downloads/one.m4a"),
            track("b", "/files/downloads/My Playlist/two.m4a"),
            track("c", "/files/downloads/My Playlist/three.opus"),
            track("d", "/files/downloads/four.mp3"),
        )
        val groups = Downloads.groupByFolder(tracks)
        assertEquals(listOf("Downloads", "My Playlist"), groups.map { it.first })
        assertEquals(listOf("a", "d"), groups[0].second.map { it.id })
        assertEquals(listOf("b", "c"), groups[1].second.map { it.id })
    }

    @Test
    fun emptyStaysEmpty() {
        assertEquals(emptyList<Pair<String, List<DownloadedTrack>>>(), Downloads.groupByFolder(emptyList()))
    }
}
