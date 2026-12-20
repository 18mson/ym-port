package com.ymport

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

/**
 * Songs hidden by the user (TrackRow menu): dimmed in lists and skipped
 * by queue advance (upstream `hidden_tracks`). The id set is observable
 * compose state, so every list reading it re-renders on change, and it
 * persists in the "settings" prefs under `hidden_tracks`.
 */
object HiddenTracks {

    private var prefs: SharedPreferences? = null

    val idsState = mutableStateOf<Set<String>>(emptySet())

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext
                .getSharedPreferences("settings", Context.MODE_PRIVATE)
            idsState.value = prefs?.getStringSet("hidden_tracks", emptySet())?.toSet() ?: emptySet()
        }
    }

    fun contains(id: String): Boolean = idsState.value.contains(id)

    fun setHidden(id: String, hidden: Boolean) {
        if (id.isBlank()) return
        val next = idsState.value.toMutableSet()
        if (hidden) next.add(id) else next.remove(id)
        idsState.value = next
        prefs?.edit()?.putStringSet("hidden_tracks", next)?.apply()
    }

    fun clearAll() {
        idsState.value = emptySet()
        prefs?.edit()?.putStringSet("hidden_tracks", emptySet())?.apply()
    }
}
