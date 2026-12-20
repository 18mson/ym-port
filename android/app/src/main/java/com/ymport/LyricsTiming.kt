package com.ymport

/**
 * Pure lyric-timing maths for the offset feature (Fase 3.2).
 *
 * Sign convention, matching upstream (`lyric_prefs.rs`): the effective
 * lyric clock is `position - offset`, and the offset is
 * global + per-song(source). A positive offset therefore *delays* the
 * lyrics relative to the audio.
 */
object LyricsTiming {

    /** The lyric clock for a playback [positionMs] under [offsetMs]. */
    fun adjusted(positionMs: Long, offsetMs: Int): Long = positionMs - offsetMs

    /** Effective offset: global plus the per-song/source value, if one is set. */
    fun effective(globalMs: Int, perSongMs: Int?): Int = globalMs + (perSongMs ?: 0)

    /** Index of the line being sung at [positionMs] under [offsetMs], or -1. */
    fun currentIndex(startsMs: List<Long>, positionMs: Long, offsetMs: Int): Int {
        val t = adjusted(positionMs, offsetMs)
        return startsMs.indexOfLast { it <= t }
    }

    /** Text-scale bounds, as upstream's TEXT_SCALE (min, max, step). */
    val SCALE_MIN = 0.6f
    val SCALE_MAX = 1.8f

    fun clampScale(scale: Float): Float = scale.coerceIn(SCALE_MIN, SCALE_MAX)

    /** Decoration (romanization/translation subline) scale bounds, upstream DECO_SCALE. */
    val DECO_MIN = 0.6f
    val DECO_MAX = 2.0f

    fun clampDecoScale(scale: Float): Float = scale.coerceIn(DECO_MIN, DECO_MAX)

    /** "+0.5s" / "-2.0s" label for an offset in ms (tenths; slider writes multiples of 100). */
    fun formatOffset(offsetMs: Int): String {
        val sign = if (offsetMs < 0) "-" else "+"
        val a = kotlin.math.abs(offsetMs)
        return "$sign${a / 1000}.${(a % 1000) / 100}s"
    }

    /** Fill fraction 0..1 of a span `[startMs, endMs)` at [positionMs] under [offsetMs]. */
    fun fillFraction(startMs: Long, endMs: Long, positionMs: Long, offsetMs: Int): Float {
        val t = adjusted(positionMs, offsetMs)
        if (endMs <= startMs) return if (t >= endMs) 1f else 0f
        return ((t - startMs).toFloat() / (endMs - startMs).toFloat()).coerceIn(0f, 1f)
    }
}
