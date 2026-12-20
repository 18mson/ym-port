/**
 * Pure equalizer maths, extracted from `AudioFx` in PlaybackService so the
 * band stretching/clamping can be unit-tested on the JVM (no Android types).
 */
object EqMath {

    /**
     * Map [gains] (millibels) onto [bands] device bands: identity when the
     * counts match, the middle gain when there is one band, otherwise evenly
     * stretched. [gains] must not be empty and [bands] at least 1.
     */
    fun stretch(gains: IntArray, bands: Int): IntArray {
        require(gains.isNotEmpty()) { "gains must not be empty" }
        require(bands >= 1) { "bands must be at least 1" }
        if (gains.size == bands) return gains.copyOf()
        if (bands == 1) return intArrayOf(gains[gains.lastIndex / 2])
        return IntArray(bands) { band ->
            val src = band * (gains.size - 1) / (bands - 1)
            gains[src.coerceIn(0, gains.lastIndex)]
        }
    }

    /** Clamp [gain] into the device's reported millibel [range]. */
    fun clamp(gain: Int, range: IntRange): Int = gain.coerceIn(range.first, range.last)
}
