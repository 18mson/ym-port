package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SingMathTest {

    @Test
    fun segmentLengthScalesWithRate() {
        assertEquals(261120, singSegLenAt(44_100))
        assertEquals(284212, singSegLenAt(48_000))
        assertEquals(130560, singSegLenAt(22_050))
    }

    @Test
    fun olaWindowFadesAtBothEnds() {
        val w = singOlaWindow(1000, 250)
        assertEquals(1000, w.size)
        assertTrue(w[0] < 0.01f)
        assertTrue(w[999] < 0.01f)
        assertEquals(1f, w[500], 1e-6f)
        // Symmetric.
        assertEquals(w[10], w[989], 1e-6f)
    }

    @Test
    fun mixRemovesVocalByKeptLevel() {
        // mix 1.0 with vocal 0.4: kept 0 -> 0.6, kept 0.3 -> 0.72, kept 1 -> 1.0.
        assertEquals(0.6f, singMix(1f, 0.4f, 0f), 1e-6f)
        assertEquals(0.72f, singMix(1f, 0.4f, 0.3f), 1e-6f)
        assertEquals(1f, singMix(1f, 0.4f, 1f), 1e-6f)
    }

    @Test
    fun wavHeaderIsCanonicalPcm() {
        val h = SingPrep.wavHeader(44_100, 8000)
        assertEquals(44, h.size)
        val b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(h, 0, 4))
        assertEquals(8036, b.getInt(4))
        assertEquals("WAVE", String(h, 8, 4))
        assertEquals(1, b.getShort(20).toInt()) // PCM
        assertEquals(2, b.getShort(22).toInt()) // stereo
        assertEquals(44100, b.getInt(24))
        assertEquals(176400, b.getInt(28)) // byte rate
        assertEquals(8000, b.getInt(40)) // data size
    }
}
