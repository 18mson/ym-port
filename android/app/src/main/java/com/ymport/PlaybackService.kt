package com.ymport

import android.content.Context
import android.content.Intent
import android.media.audiofx.Equalizer
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.compose.runtime.mutableStateOf
import androidx.media3.session.MediaSessionService
import java.io.File

/** The ExoPlayer audio session id, published for the visualizer (same process). */
object AudioSessionHolder {
    val sessionIdState = mutableStateOf(0)
}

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
            AppLog.w("eq", "device equalizer unavailable", e)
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
            val stretched = EqMath.stretch(gainsMb, bands)
            for (band in 0 until bands) {
                val gain = EqMath.clamp(stretched[band], min..max).toShort()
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
            // Stretch the preset gains over however many bands exist.
            val stretched = EqMath.stretch(gains, bands)
            for (band in 0 until bands) {
                val gain = EqMath.clamp(stretched[band], min..max).toShort()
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

    /** On-disk audio cache (Settings › Audio cache); null when disabled/unavailable. */
    private var audioCache: SimpleCache? = null

    /**
     * The data-source stack: a [DefaultDataSource] routing `file://` (and
     * content/other local schemes) to the local data sources and http/https
     * to the HTTP factory below (the loopback proxy, optionally wrapped in a
     * [SimpleCache]). Without the routing layer, handing ExoPlayer the
     * HTTP-only factory made every downloaded/local song fail to play: the
     * extractor tried to open its `file://` URI through [DefaultHttpDataSource].
     * Cache keys: a `?v=<video id>` query on proxy URLs (added by the UI)
     * makes the same song cache-hit across plays even though each play
     * registers a fresh proxy token; anything else keys by full URL.
     * Read from prefs at service start, like the EQ preset, so a change
     * applies on the next app start.
     */
    private fun buildDataSourceFactory(): DataSource.Factory {
        val upstream = DynamicUaDataSourceFactory()
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        // A clear requested from Settings: safe here because no SimpleCache
        // instance exists yet (deleting under a live one would corrupt it).
        if (prefs.getBoolean("clear_audio_cache_on_start", false)) {
            try {
                File(cacheDir, "audio-cache").deleteRecursively()
            } catch (e: Exception) {
                AppLog.swallowed("audio-cache-clear", e)
            }
            prefs.edit().remove("clear_audio_cache_on_start").apply()
        }
        if (!prefs.getBoolean("audio_cache", true)) {
            return DefaultDataSource.Factory(this, upstream)
        }
        val capBytes = prefs.getInt("audio_cache_mb", 256).coerceIn(16, 2048) * 1024L * 1024L
        val httpFactory: DataSource.Factory = try {
            val cache = SimpleCache(
                File(cacheDir, "audio-cache"),
                LeastRecentlyUsedCacheEvictor(capBytes),
                StandaloneDatabaseProvider(this)
            )
            audioCache = cache
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(upstream)
                .setCacheKeyFactory { spec ->
                    spec.key ?: spec.uri.getQueryParameter("v") ?: spec.uri.toString()
                }
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } catch (e: Exception) {
            AppLog.swallowed("audio-cache", e)
            upstream
        }
        // Local files (downloads, Sing renders) never go through the HTTP
        // cache stack above; DefaultDataSource opens them itself.
        return DefaultDataSource.Factory(this, httpFactory)
    }

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        val mediaSourceFactory =
            DefaultMediaSourceFactory(this).setDataSourceFactory(buildDataSourceFactory())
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
                AppLog.e(
                    "playback-service",
                    "code=${error.errorCode} ${error.errorCodeName} msg=${error.message}",
                    error.cause
                )
            }
        })
        AudioSessionHolder.sessionIdState.value = player.audioSessionId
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
        try {
            audioCache?.release()
        } catch (e: Exception) {
            AppLog.swallowed("audio-cache-release", e)
        }
        audioCache = null
        super.onDestroy()
    }
}
