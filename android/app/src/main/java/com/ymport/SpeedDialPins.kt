package com.ymport

import android.content.Context

/** One Speed-dial (Listen again) pin as shown on Home. */
data class SpeedDialPin(val kind: String, val id: String, val title: String, val thumbUrl: String = "")

/**
 * Speed-dial pins, kept locally (the core only knows a pin toggle for items
 * its Listen again cards carried this run; the pin/unpin call is still made
 * best-effort so the account follows when it can).
 */
object SpeedDialPins {
    private const val KEY = "speed_dial_pins"

    fun load(context: Context): List<SpeedDialPin> {
        val raw = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SpeedDialPin(o.optString("kind"), o.optString("id"), o.optString("title"), o.optString("thumb"))
            }.filter { it.id.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun isPinned(context: Context, kind: String, id: String): Boolean =
        load(context).any { it.kind == kind && it.id == id }

    /**
     * Pure toggle step (unit-testable without Android): returns the new list
     * and whether the pin is pinned afterwards. A re-pin of the same
     * (kind, id) in a different position is a toggle-off, never a duplicate.
     */
    fun toggled(pins: List<SpeedDialPin>, pin: SpeedDialPin): Pair<List<SpeedDialPin>, Boolean> {
        val existing = pins.firstOrNull { it.kind == pin.kind && it.id == pin.id }
        return if (existing == null) {
            pins + pin to true
        } else {
            pins - existing to false
        }
    }

    /** Toggles the pin; returns the new pinned state. */
    fun toggle(context: Context, pin: SpeedDialPin): Boolean {
        val (pins, nowPinned) = toggled(load(context), pin)
        val arr = org.json.JSONArray()
        pins.forEach {
            arr.put(org.json.JSONObject().put("kind", it.kind).put("id", it.id).put("title", it.title).put("thumb", it.thumbUrl))
        }
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        return nowPinned
    }
}
