package com.ymport

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.ytm_core.songRating

/**
 * In-memory like/dislike ratings ("like"/"dislike"/"none"), as observable
 * compose state so rows dimming disliked songs re-render when a rating
 * lands. Loads are sequential on IO and cached for the session; failures
 * are silent (treated as unrated).
 */
object RatingsCache {

    val ratingsState = mutableStateOf<Map<String, String>>(emptyMap())

    fun cached(id: String): String? = ratingsState.value[id]

    fun put(id: String, rating: String) {
        if (id.isBlank() || rating.startsWith("error:")) return
        if (ratingsState.value[id] != rating) {
            ratingsState.value = ratingsState.value + (id to rating)
        }
    }

    suspend fun preload(ids: Collection<String>) {
        val missing = ids.distinct().filter { it.isNotBlank() && it !in ratingsState.value }
        if (missing.isEmpty()) return
        withContext(Dispatchers.IO) {
            for (id in missing) {
                try {
                    put(id, songRating(id))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLog.swallowed("ratings-load", e)
                }
            }
        }
    }
}
