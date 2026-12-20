package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualizerBandsTest {

    @Test
    fun silenceIsAllZero() {
        val bands = VisualizerBands.bandsFromFft(ByteArray(64), 16)
        assertEquals(16, bands.size)
        assertTrue(bands.all { it == 0f })
    }

    @Test
    fun energyLandsInABandAndStaysInRange() {
        val fft = ByteArray(64)
        // Bin 2 (low frequency) at full magnitude on the real component.
        fft[2 * 2] = 127
        val bands = VisualizerBands.bandsFromFft(fft, 16)
        assertTrue("expected some band lit, got ${bands.toList()}", bands.any { it > 0.05f })
        assertTrue(bands.all { it in 0f..1f })
        // Energy only in the low bins: the top band stays near silent.
        assertTrue("top band ${bands.last()} should be quiet", bands.last() < 0.05f)
    }

    @Test
    fun degenerateInputsAreSafe() {
        assertEquals(0, VisualizerBands.bandsFromFft(ByteArray(64), 0).size)
        assertTrue(VisualizerBands.bandsFromFft(ByteArray(0), 8).all { it == 0f })
        assertTrue(VisualizerBands.bandsFromFft(ByteArray(2), 8).all { it == 0f })
        assertEquals(4, VisualizerBands.bandsFromFft(ByteArray(16), 4).size)
    }
}
