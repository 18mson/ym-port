package com.ymport

import android.content.Intent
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
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
