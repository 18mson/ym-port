package com.ymport

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EqMathTest {

    @Test
    fun identityWhenBandCountMatches() {
        val gains = intArrayOf(100, -200, 300)
        assertArrayEquals(gains, EqMath.stretch(gains, 3))
    }

    @Test
    fun singleBandTakesTheMiddleGain() {
        // The middle of a 5-band preset, as the device EQ path did before.
        assertArrayEquals(intArrayOf(150), EqMath.stretch(intArrayOf(700, 450, 150, 0, 0), 1))
        // Even count: middle rounds down (lastIndex / 2).
        assertArrayEquals(intArrayOf(2), EqMath.stretch(intArrayOf(1, 2, 3, 4), 1))
    }

    @Test
    fun stretchesEvenlyAcrossMoreBands() {
        val gains = intArrayOf(0, 100, 200, 300, 400)
        // 9 bands: indices 0,0,1,1,2,2,3,3,4 of the 5 gains.
        assertArrayEquals(
            intArrayOf(0, 0, 100, 100, 200, 200, 300, 300, 400),
            EqMath.stretch(gains, 9)
        )
        // 3 bands: first, middle, last.
        assertArrayEquals(intArrayOf(0, 200, 400), EqMath.stretch(gains, 3))
    }

    @Test
    fun twoGainsStretchToEnds() {
        assertArrayEquals(intArrayOf(50, 50, 90), EqMath.stretch(intArrayOf(50, 90), 3))
    }

    @Test
    fun rejectsEmptyGainsAndZeroBands() {
        assertThrows(IllegalArgumentException::class.java) { EqMath.stretch(intArrayOf(), 3) }
        assertThrows(IllegalArgumentException::class.java) { EqMath.stretch(intArrayOf(1), 0) }
    }

    @Test
    fun clampStaysInsideDeviceRange() {
        val range = -1500..1500
        assertEquals(1500, EqMath.clamp(2000, range))
        assertEquals(-1500, EqMath.clamp(-2000, range))
        assertEquals(300, EqMath.clamp(300, range))
    }
}
