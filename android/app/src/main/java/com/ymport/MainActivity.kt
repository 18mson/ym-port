package com.ymport

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import uniffi.ytm_core.initCore

class MainActivity : ComponentActivity() {
    private var deepLinkVideoId by mutableStateOf<String?>(null)
    // The whole pasted/opened link (song, album, playlist, artist, channel);
    // the old video-only path is kept as the fast case inside the app.
    private var deepLinkUrl by mutableStateOf<String?>(null)
    private var themeMode by mutableStateOf("dark")
    private var accentHex by mutableStateOf("#FF0033")
    private var themeId by mutableStateOf("")
    private var themePalettes: List<AppThemePalette> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        System.loadLibrary("ytm_core")
        AppLog.init(this)
        initCore(filesDir.absolutePath, cacheDir.absolutePath)
        SingEngine.init(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        themeMode = prefs.getString("theme_mode", "dark") ?: "dark"
        accentHex = prefs.getString("accent", "#FF0033") ?: "#FF0033"
        themeId = prefs.getString("theme_id", "") ?: ""
        themePalettes = loadAppThemes(this)
        deepLinkVideoId = extractVideoId(intent)
        deepLinkUrl = extractLink(intent)
        setContent {
            val activePalette = themePalettes.firstOrNull { it.id == themeId }
            YtmPortTheme(themeMode, accentHex, activePalette) {
                YtmPortApp(
                    deepLinkVideoId = deepLinkVideoId,
                    deepLinkUrl = deepLinkUrl,
                    onDeepLinkHandled = { deepLinkVideoId = null; deepLinkUrl = null },
                    themeMode = themeMode,
                    accentHex = accentHex,
                    onThemeChange = { mode, accent ->
                        themeMode = mode
                        accentHex = accent
                        themeId = ""
                        prefs.edit().putString("theme_mode", mode).putString("accent", accent).putString("theme_id", "").apply()
                    },
                    themeId = themeId,
                    themeOptions = themePalettes.map { it.id to it.name },
                    onThemeIdChange = { id ->
                        themeId = id
                        prefs.edit().putString("theme_id", id).apply()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkVideoId = extractVideoId(intent)
        deepLinkUrl = extractLink(intent)
    }

    private fun extractVideoId(intent: Intent?): String? {
        val uri = intent?.data ?: return null
        return uri.getQueryParameter("v")
            ?: uri.lastPathSegment?.takeIf { uri.host == "youtu.be" }
    }

    /** The full link: a VIEW intent's data, or a shared text containing one. */
    private fun extractLink(intent: Intent?): String? {
        intent ?: return null
        intent.data?.toString()?.let { return it }
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return text.split(Regex("\\s+")).firstOrNull { it.startsWith("http") }
    }
}

enum class Tab(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Jam("Jam"),
    Settings("Settings")
}

