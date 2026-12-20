package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedDialPinsTest {

    private val song = SpeedDialPin("song", "abc", "A Song", "http://x/y.jpg")
    private val album = SpeedDialPin("album", "xyz", "An Album")

    @Test
    fun pinningAnUnpinnedSongAddsIt() {
        val (pins, pinned) = SpeedDialPins.toggled(emptyList(), song)
        assertTrue(pinned)
        assertEquals(listOf(song), pins)
    }

    @Test
    fun pinningAPinnedSongRemovesIt() {
        val (pins, pinned) = SpeedDialPins.toggled(listOf(song, album), song)
        assertFalse(pinned)
        assertEquals(listOf(album), pins)
    }

    @Test
    fun sameIdDifferentKindIsADifferentPin() {
        val asAlbum = song.copy(kind = "album")
        val (pins, pinned) = SpeedDialPins.toggled(listOf(song), asAlbum)
        assertTrue(pinned)
        assertEquals(listOf(song, asAlbum), pins)
    }

    @Test
    fun rePinningWithStaleTitleStillTogglesOffByKindAndId() {
        val renamed = song.copy(title = "Renamed", thumbUrl = "")
        val (pins, pinned) = SpeedDialPins.toggled(listOf(song), renamed)
        assertFalse(pinned)
        assertEquals(emptyList<SpeedDialPin>(), pins)
    }

    @Test
    fun togglingTwiceRoundTrips() {
        val (once, pinned1) = SpeedDialPins.toggled(emptyList(), song)
        val (twice, pinned2) = SpeedDialPins.toggled(once, song)
        assertTrue(pinned1)
        assertFalse(pinned2)
        assertEquals(emptyList<SpeedDialPin>(), twice)
    }
}
