package com.ymport

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Accent choices for Settings › Appearance (hex ARGB). */
val ACCENTS = listOf(
    "#FF0033" to "Crimson",
    "#2979FF" to "Blue",
    "#00C853" to "Green",
    "#AA00FF" to "Purple",
    "#FF6D00" to "Orange",
    "#FF4081" to "Pink",
    "#00BFA5" to "Teal"
)

/** Normalize a user-typed accent hex ("12ab34" or "#12AB34") to "#12AB34", or null if invalid. */
internal fun normalizeAccentHex(raw: String): String? {
    val t = raw.trim().removePrefix("#")
    if (t.length != 6 || !t.all { it in "0123456789abcdefABCDEF" }) return null
    return "#" + t.uppercase()
}

fun accentColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (e: Exception) {
    Color(0xFFFF0033)
}

/** One upstream theme preset reduced to the colours Compose can use. */
data class AppThemePalette(
    val id: String,
    val name: String,
    val primary: Color,
    val background: Color,
    val surface: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color
)

internal fun blendColor(a: Color, b: Color, frac: Float): Color = Color(
    red = a.red + (b.red - a.red) * frac,
    green = a.green + (b.green - a.green) * frac,
    blue = a.blue + (b.blue - a.blue) * frac,
    alpha = 1f
)

/**
 * The desktop's 30 theme presets (the preset JSON files, copied
 * into `assets/themes/`): read their accent, solid background and text
 * colours. The full preset system (shaders, fonts, glass) is desktop-only;
 * on Android a theme restyles the palette (light mode derives a light
 * palette from the preset's dark colours in YtmPortTheme).
 */
fun loadAppThemes(context: Context): List<AppThemePalette> {
    val out = mutableListOf<AppThemePalette>()
    try {
        val files = context.assets.list("themes")?.filter { it.endsWith(".json") }?.sorted() ?: emptyList()
        for (file in files) {
            try {
                val json = org.json.JSONObject(
                    context.assets.open("themes/$file").bufferedReader().use { it.readText() }
                )
                val id = json.optString("id").ifBlank { file.removeSuffix(".json") }
                val name = json.optString("name").ifBlank { id }
                val accentRaw = json.optString("accent")
                val primary = if (accentRaw.startsWith("#")) accentColor(accentRaw) else Color(0xFFFF0033)
                val bgRaw = json.optJSONObject("background")?.optString("solid").orEmpty()
                val background = if (bgRaw.startsWith("#")) accentColor(bgRaw) else Color(0xFF030303)
                val app = json.optJSONObject("app") ?: org.json.JSONObject()
                val surfaceRaw = app.optString("menu_color").ifBlank { app.optJSONObject("search_look")?.optString("color").orEmpty() }
                val surface = if (surfaceRaw.startsWith("#")) accentColor(surfaceRaw)
                else blendColor(background, Color.White, 0.09f)
                val onBgRaw = app.optString("text_color")
                val onBackground = if (onBgRaw.startsWith("#")) accentColor(onBgRaw) else Color.White
                val dimRaw = app.optString("text_dim")
                val onDim = if (dimRaw.startsWith("#")) accentColor(dimRaw) else Color(0xFFAAAAAA)
                out += AppThemePalette(id, name, primary, background, surface, onBackground, onBackground, onDim)
            } catch (e: Exception) { }
        }
    } catch (e: Exception) { }
    return out
}

@Composable
fun YtmPortTheme(
    themeMode: String = "dark",
    accentHex: String = "#FF0033",
    palette: AppThemePalette? = null,
    content: @Composable () -> Unit
) {
    val accent = accentColor(accentHex)
    val dark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val scheme = if (dark) {
        if (palette != null) {
            darkColorScheme(
                primary = palette.primary,
                background = palette.background,
                surface = palette.surface,
                surfaceVariant = blendColor(palette.surface, Color.White, 0.08f),
                onPrimary = Color.White,
                onBackground = palette.onBackground,
                onSurface = palette.onSurface,
                onSurfaceVariant = palette.onSurfaceVariant,
                error = Color(0xFFFF6B6B)
            )
        } else {
            darkColorScheme(
                primary = accent,
                background = Color(0xFF030303),
                surface = Color(0xFF121212),
                surfaceVariant = Color(0xFF212121),
                onPrimary = Color.White,
                onBackground = Color.White,
                onSurface = Color.White,
                onSurfaceVariant = Color(0xFFAAAAAA),
                error = Color(0xFFFF6B6B)
            )
        }
    } else if (palette != null) {
        // Light variant derived from the preset's dark palette (presets are
        // dark skins): background pulled near-white, text pulled near-black,
        // accent kept. Surface sits between the two.
        val lightBg = blendColor(palette.background, Color.White, 0.92f)
        val lightOn = blendColor(palette.onBackground, Color.Black, 0.85f)
        val lightSurface = blendColor(lightBg, Color.White, 0.5f)
        lightColorScheme(
            primary = palette.primary,
            background = lightBg,
            surface = lightSurface,
            surfaceVariant = blendColor(lightSurface, lightOn, 0.08f),
            onPrimary = Color.White,
            onBackground = lightOn,
            onSurface = lightOn,
            onSurfaceVariant = blendColor(lightOn, lightBg, 0.35f),
            error = Color(0xFFB3261E)
        )
    } else {
        lightColorScheme(
            primary = accent,
            background = Color(0xFFFAFAFA),
            surface = Color.White,
            surfaceVariant = Color(0xFFE8E8E8),
            onPrimary = Color.White,
            onBackground = Color(0xFF121212),
            onSurface = Color(0xFF121212),
            onSurfaceVariant = Color(0xFF5A5A5A),
            error = Color(0xFFB3261E)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
