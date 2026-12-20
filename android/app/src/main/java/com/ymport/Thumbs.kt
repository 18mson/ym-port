package com.ymport

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Tiny in-memory thumbnail cache; loads on IO, falls back to a placeholder on any failure. */
internal object ThumbCache {
    val map = ConcurrentHashMap<String, ImageBitmap>()
}

@Composable
fun AsyncThumb(url: String, modifier: Modifier = Modifier) {
    var bmp by remember(url) { mutableStateOf(ThumbCache.map[url]) }
    LaunchedEffect(url) {
        if (url.isNotBlank() && bmp == null) {
            bmp = withContext(Dispatchers.IO) {
                ThumbCache.map[url] ?: try {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }?.asImageBitmap()?.also {
                        ThumbCache.map[url] = it
                    }
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
    val image = bmp
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
