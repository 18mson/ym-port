package com.ymport

import kotlin.math.sqrt

/**
 * Pure FFT -> bar magnitudes for the player visualizer (Fase 7).
 *
 * Input is the signed-byte FFT `android.media.audiofx.Visualizer.getFft`
 * returns: `(re, im)` byte pairs, bin 0 = DC. Magnitudes are averaged over
 * exponentially widening bin ranges (like a spectrum display) and
 * normalised to 0..1, clamped so a hot signal saturates instead of wrapping.
 */
object VisualizerBands {

    fun bandsFromFft(fft: ByteArray, bandCount: Int = 16): FloatArray {
        if (bandCount <= 0) return FloatArray(0)
        val out = FloatArray(bandCount)
        val bins = fft.size / 2
        if (bins <= 1) return out
        var start = 1
        for (band in 0 until bandCount) {
            val endExclusive = minOf(bins, maxOf(start + 1, (start * 1.4).toInt()))
            var sum = 0.0
            var count = 0
            for (bin in start until endExclusive) {
                val re = fft[bin * 2].toDouble()
                val im = fft[bin * 2 + 1].toDouble()
                sum += sqrt(re * re + im * im)
                count++
            }
            out[band] = if (count == 0) 0f else (sum / count / 128.0).toFloat().coerceIn(0f, 1f)
            start = endExclusive
            if (start >= bins) break
        }
        return out
    }
}
