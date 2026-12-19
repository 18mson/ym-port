package com.ymport

import android.content.Context
import android.content.Intent
import android.media.audiofx.Equalizer
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** User-Agent the current stream was resolved with; see [DynamicUaDataSourceFactory]. */
object PlaybackHeaders {
    // innertube::UA (visionOS client), the default before the first resolve.
    @Volatile
    var userAgent: String =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
}

/**
 * Streams resolved by the Rust core are tied to the client that resolved them
 * (visionOS, or iOS Producer as fallback), so the player must ask with that
 * same User-Agent. Media3 media items carry no headers, and controller and
 * service run in this process, so the UI publishes the UA here and the
 * factory reads it each time a data source is opened.
 */
private class DynamicUaDataSourceFactory : HttpDataSource.Factory {
    @Volatile
    private var defaultRequestProperties: Map<String, String> = emptyMap()

    override fun setDefaultRequestProperties(defaultRequestProperties: Map<String, String>): HttpDataSource.Factory {
        this.defaultRequestProperties = defaultRequestProperties
        return this
    }

    override fun createDataSource(): HttpDataSource =
        DefaultHttpDataSource.Factory()
            .setUserAgent(PlaybackHeaders.userAgent)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(defaultRequestProperties)
            .createDataSource()
}

/** Equalizer presets shown in Settings; gains are millibels for five bands. */
val EQ_PRESETS = listOf("Off", "Flat", "Bass Boost", "Pop", "Rock", "Jazz", "Classical", "Vocal", "Treble Boost", "Custom")

/** One device equalizer band: centre frequency (Hz) and current gain (mB). */
data class EqBandInfo(val freqHz: Int, val levelMb: Int)

private val EQ_GAINS: Map<String, IntArray> = mapOf(
    "Flat" to intArrayOf(0, 0, 0, 0, 0),
    "Bass Boost" to intArrayOf(700, 450, 150, 0, 0),
    "Pop" to intArrayOf(-150, 250, 450, 250, -100),
    "Rock" to intArrayOf(500, 300, -100, 350, 550),
    "Jazz" to intArrayOf(350, 250, 0, 250, 350),
    "Classical" to intArrayOf(-250, -100, 100, 250, 350),
    "Vocal" to intArrayOf(-300, 100, 500, 450, 100),
    "Treble Boost" to intArrayOf(0, 0, 150, 450, 700)
)

/**
 * The device equalizer (`android.media.audiofx.Equalizer`) on the player's
 * audio session — the Android stand-in for the desktop's 10-band equalizer
 * (band counts and strength vary by phone). Best-effort: any failure just
 * leaves playback untouched. Presets are also read from prefs at service
 * start, so a choice made before the service exists still applies.
 */
object AudioFx {
    @Volatile
    private var equalizer: Equalizer? = null

    fun attach(context: Context, audioSessionId: Int) {
        try {
            equalizer?.release()
        } catch (e: Exception) { }
        equalizer = null
        if (audioSessionId == 0) return
        try {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            val preset = savedPreset(context)
            if (preset == "Custom") {
                applyCustomGains(savedCustomGains(context))
            } else {
                applyPreset(preset)
            }
        } catch (e: Exception) {
            Log.w("ymport-player", "equalizer unavailable: ${e.message}")
            equalizer = null
        }
    }

    /** Bands and their current gains, or empty when no device EQ is attached. */
    fun bands(): List<EqBandInfo> {
        val eq = equalizer ?: return emptyList()
        return try {
            (0 until eq.numberOfBands.toInt()).map { band ->
                val freq = try {
                    eq.getCenterFreq(band.toShort()).toInt() / 1000
                } catch (e: Exception) {
                    0
                }
                EqBandInfo(freq, eq.getBandLevel(band.toShort()).toInt())
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** The device's gain range in millibels, or null when unavailable. */
    fun rangeMb(): IntRange? {
        val eq = equalizer ?: return null
        return try {
            val r = eq.bandLevelRange
            r[0].toInt()..r[1].toInt()
        } catch (e: Exception) {
            null
        }
    }

    /** Apply per-band gains (millibels), stretching if the counts differ. */
    fun applyCustomGains(gainsMb: IntArray) {
        val eq = equalizer ?: return
        if (gainsMb.isEmpty()) return
        try {
            eq.enabled = true
            val bands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val min = range[0].toInt()
            val max = range[1].toInt()
            for (band in 0 until bands) {
                val src = if (gainsMb.size == bands) band
                else if (bands == 1) gainsMb.lastIndex / 2
                else (band * (gainsMb.size - 1) + (bands - 1) / 2) / (bands - 1)
                val gain = gainsMb[src.coerceIn(0, gainsMb.lastIndex)].coerceIn(min, max).toShort()
                try {
                    eq.setBandLevel(band.toShort(), gain)
                } catch (e: Exception) { }
            }
        } catch (e: Exception) {
            Log.w("ymport-player", "custom equalizer failed: ${e.message}")
        }
    }

    fun savedCustomGains(context: Context): IntArray {
        val raw = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getString("eq_gains", "") ?: ""
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.toIntArray()
    }

    fun applyPreset(preset: String) {
        val eq = equalizer ?: return
        try {
            if (preset == "Off") {
                eq.enabled = false
                return
            }
            eq.enabled = true
            val gains = EQ_GAINS[preset] ?: return
            val bands = eq.numberOfBands.toInt().coerceIn(1, gains.size * 2)
            val range = eq.bandLevelRange
            val min = range[0].toInt()
            val max = range[1].toInt()
            for (band in 0 until bands) {
                // Stretch the five preset gains over however many bands exist.
                val src = if (bands == 1) 2 else (band * (gains.size - 1) + (bands - 1) / 2) / (bands - 1)
                val gain = gains[src.coerceIn(0, gains.lastIndex)].coerceIn(min, max).toShort()
                try {
                    eq.setBandLevel(band.toShort(), gain)
                } catch (e: Exception) { }
            }
        } catch (e: Exception) {
            Log.w("ymport-player", "equalizer preset failed: ${e.message}")
        }
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (e: Exception) { }
        equalizer = null
    }

    fun savedPreset(context: Context): String =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("eq_preset", "Off") ?: "Off"
}

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val mediaSourceFactory =
            DefaultMediaSourceFactory(this).setDataSourceFactory(DynamicUaDataSourceFactory())
        val player =
            ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true
                )
                .build()
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.e(
                    "ymport-player",
                    "service playback error code=${error.errorCode} ${error.errorCodeName} " +
                        "msg=${error.message} cause=${error.cause}"
                )
            }
        })
        AudioFx.attach(this, player.audioSessionId)
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        AudioFx.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
