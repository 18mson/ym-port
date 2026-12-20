package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTimingTest {

    private val starts = listOf(0L, 10_000L, 20_000L, 30_000L)

    @Test
    fun noOffsetBehavesLikeRawPosition() {
        assertEquals(-1, LyricsTiming.currentIndex(listOf(500L, 1500L), 0L, 0))
        assertEquals(0, LyricsTiming.currentIndex(starts, 0L, 0))
        assertEquals(1, LyricsTiming.currentIndex(starts, 10_000L, 0))
        assertEquals(1, LyricsTiming.currentIndex(starts, 19_999L, 0))
    }

    @Test
    fun positiveOffsetDelaysLyrics() {
        // +2s: at playback 11s the lyric clock is at 9s — still line 0.
        assertEquals(0, LyricsTiming.currentIndex(starts, 11_000L, 2_000))
        assertEquals(1, LyricsTiming.currentIndex(starts, 12_000L, 2_000))
    }

    @Test
    fun negativeOffsetBringsLyricsEarlier() {
        // -2s: at playback 8.5s the lyric clock is already at 10.5s — line 1.
        assertEquals(1, LyricsTiming.currentIndex(starts, 8_500L, -2_000))
        assertEquals(0, LyricsTiming.currentIndex(starts, 7_999L, -2_000))
    }

    @Test
    fun effectiveSumsGlobalAndPerSong() {
        assertEquals(0, LyricsTiming.effective(0, null))
        assertEquals(500, LyricsTiming.effective(500, null))
        assertEquals(300, LyricsTiming.effective(500, -200))
        assertEquals(-700, LyricsTiming.effective(-500, -200))
    }

    @Test
    fun formatOffsetShowsSignAndTenths() {
        assertEquals("+0.0s", LyricsTiming.formatOffset(0))
        assertEquals("+0.5s", LyricsTiming.formatOffset(500))
        assertEquals("-2.0s", LyricsTiming.formatOffset(-2000))
        assertEquals("-0.3s", LyricsTiming.formatOffset(-300))
    }

    @Test
    fun scaleClampsToUpstreamBounds() {
        assertEquals(0.6f, LyricsTiming.clampScale(0.1f), 0.0001f)
        assertEquals(1.0f, LyricsTiming.clampScale(1.0f), 0.0001f)
        assertEquals(1.8f, LyricsTiming.clampScale(9f), 0.0001f)
    }

    @Test
    fun decoScaleClampsToUpstreamBounds() {
        assertEquals(0.6f, LyricsTiming.clampDecoScale(0.1f), 0.0001f)
        assertEquals(1.4f, LyricsTiming.clampDecoScale(1.4f), 0.0001f)
        assertEquals(2.0f, LyricsTiming.clampDecoScale(9f), 0.0001f)
    }

    @Test
    fun fillFractionClampsAndRespectsOffset() {
        assertEquals(0f, LyricsTiming.fillFraction(0L, 1_000L, 0L, 0), 0.0001f)
        assertEquals(0.5f, LyricsTiming.fillFraction(0L, 1_000L, 500L, 0), 0.0001f)
        assertEquals(1f, LyricsTiming.fillFraction(0L, 1_000L, 5_000L, 0), 0.0001f)
        // +500ms offset at position 500 shows nothing sung yet.
        assertEquals(0f, LyricsTiming.fillFraction(0L, 1_000L, 500L, 500), 0.0001f)
        assertEquals(0.5f, LyricsTiming.fillFraction(0L, 1_000L, 1_000L, 500), 0.0001f)
        // Degenerate span.
        assertEquals(0f, LyricsTiming.fillFraction(1_000L, 1_000L, 0L, 0), 0.0001f)
        assertEquals(1f, LyricsTiming.fillFraction(1_000L, 1_000L, 1_000L, 0), 0.0001f)
    }
}
