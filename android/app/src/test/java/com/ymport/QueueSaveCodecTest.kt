package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueSaveCodecTest {

    private val song = TrackItem(
        id = "abc123", title = "Tab\tTitle\nNewline", artist = "Back\\slash Artist",
        duration = "3:45", thumbUrl = "https://x/y.jpg", album = "Albüm 🎵",
        localUri = "file:///data/y.m4a", artistId = "UC1", albumId = "MP1",
        explicit = true, setId = "/watch?v=set", uploadEntity = "ent1"
    )
    private val bare = TrackItem(id = "z9", title = "Bare", artist = "", duration = "")

    @Test
    fun roundTripsAllFieldsIncludingEscapes() {
        val decoded = QueueSaveCodec.decode(QueueSaveCodec.encode(listOf(song, bare)))
        assertEquals(listOf(song, bare), decoded)
    }

    @Test
    fun emptyAndNullDecodeToEmpty() {
        assertEquals(emptyList<TrackItem>(), QueueSaveCodec.decode(null))
        assertEquals(emptyList<TrackItem>(), QueueSaveCodec.decode(""))
        assertEquals(emptyList<TrackItem>(), QueueSaveCodec.decode("\n\n"))
        assertEquals("", QueueSaveCodec.encode(emptyList()))
    }

    @Test
    fun malformedLinesAreSkipped() {
        val raw = "not-a-track line\n" +
            "only\ttwo\tfields\n" +
            QueueSaveCodec.encode(listOf(bare)) + "\n\n" +
            "\ttitle-without-id" + "\t".repeat(10) + "0\t\t"
        assertEquals(listOf(bare), QueueSaveCodec.decode(raw))
    }

    @Test
    fun unknownEscapeKeepsTheBackslash() {
        val tricky = bare.copy(title = "keep \\q literal")
        assertEquals(listOf(tricky), QueueSaveCodec.decode(QueueSaveCodec.encode(listOf(tricky))))
    }
}
