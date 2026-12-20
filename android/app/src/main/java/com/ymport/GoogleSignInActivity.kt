package com.ymport

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Which sign-in a [GoogleSignInActivity] window runs. The activity is named for
 * its main case (upstream's "Sign in with Google"); Spotify reuses the same
 * window for the transfer's `sp_dc` cookie.
 */
enum class WebSignInSite(val startUrl: String, val homeUrl: String, val sessionCookie: String, val title: String) {
    Google(
        startUrl = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F",
        homeUrl = "https://music.youtube.com/",
        sessionCookie = "SAPISID",
        title = "Sign in with Google",
    ),
    Spotify(
        startUrl = "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F",
        homeUrl = "https://open.spotify.com/",
        sessionCookie = "sp_dc",
        title = "Sign in to Spotify",
    ),
}

/**
 * The `Cookie:` header worth keeping from a harvested cookie string: everything
 * except the device-bound session keys (`__Secure-1PSIDRTS` / `__Secure-3PSIDRTS`).
 * A browser that offers device-bound sessions binds the sign-in to a key only that
 * browser holds, renewed every 10 minutes, so a copy carrying those cookies stops
 * working after some hours (upstream disables the feature for the same reason).
 * Without them the copy is a plain browser session copy and lasts.
 */
internal fun harvestedCookieHeader(raw: String): String =
    raw.split(";").map { it.trim() }.filter { pair ->
        val name = pair.substringBefore('=').trim()
        name.isNotEmpty() && name != "__Secure-1PSIDRTS" && name != "__Secure-3PSIDRTS"
    }.joinToString("; ")

/** Whether a cookie header carries a non-empty [name] cookie. */
internal fun cookieHeaderHas(header: String, name: String): Boolean =
    header.split(";").any { it.trim().startsWith("$name=") && it.substringAfter('=').isNotBlank() }

/** The value of cookie [name] in a cookie header, or null. */
internal fun cookieHeaderValue(header: String, name: String): String? =
    header.split(";").firstOrNull { it.trim().startsWith("$name=") }
        ?.substringAfter('=')
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

/**
 * "Sign in with Google" (and Spotify) in a WebView window, upstream's
 * `login.rs` on Android: the service's own sign-in page, and once the flow
 * lands on the app's site with its session cookie present, the cookies are
 * handed back to the caller (which validates and stores them via the core).
 * The WebView's cookies are wiped before loading and again on the way out, so
 * every sign-in starts clean and nothing session-shaped stays behind.
 */
class GoogleSignInActivity : ComponentActivity() {

    private var site: WebSignInSite = WebSignInSite.Google
    private var finished = false
    private var webView: WebView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var harvestAttempts = 0

    companion object {
        const val EXTRA_SITE = "site"
        const val EXTRA_COOKIE = "cookie"

        fun intent(context: android.content.Context, site: WebSignInSite): Intent =
            Intent(context, GoogleSignInActivity::class.java).putExtra(EXTRA_SITE, site.name)
    }

    private val harvestTick = object : Runnable {
        override fun run() {
            if (finished) return
            harvestAttempts++
            val cookies = CookieManager.getInstance().getCookie(site.homeUrl) ?: ""
            val header = harvestedCookieHeader(cookies)
            if (cookieHeaderHas(header, site.sessionCookie)) {
                finishWithCookie(header)
                return
            }
            if (harvestAttempts < 16) handler.postDelayed(this, 1500)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        site = intent.getStringExtra(EXTRA_SITE)
            ?.let { runCatching { WebSignInSite.valueOf(it) }.getOrNull() }
            ?: WebSignInSite.Google

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { finishCancelled() }) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel sign-in")
                            }
                            Text(site.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Finish signing in, then this returns to the app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val context = LocalContext.current
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val manager = CookieManager.getInstance()
                                manager.removeAllCookies(null)
                                manager.flush()
                                WebView(ctx).apply {
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            if (url != null && url.startsWith(site.homeUrl)) {
                                                harvestAttempts = 0
                                                handler.removeCallbacks(harvestTick)
                                                handler.post(harvestTick)
                                            }
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?
                                        ) {
                                            if (request?.isForMainFrame == true && !finished) {
                                                handler.removeCallbacks(harvestTick)
                                                // Stay open: the error text/cancel above is the way out.
                                                AppLog.w("signin-webview", "load error ${error?.description}")
                                            }
                                        }
                                    }
                                    webChromeClient = WebChromeClient()
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.databaseEnabled = true
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    // An embedded WebView's default UA (with its `; wv` marker)
                                    // is refused by Google's sign-in; present as Chrome mobile.
                                    settings.userAgentString = settings.userAgentString
                                        .replace("; wv", "")
                                        .replace("Version/4.0 ", "")
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    clearHistory()
                                    clearCache(true)
                                    loadUrl(site.startUrl)
                                }.also { webView = it }
                            },
                            onRelease = { view ->
                                handler.removeCallbacks(harvestTick)
                                view.stopLoading()
                                view.destroy()
                                if (webView === view) webView = null
                            }
                        )
                    }
                }
                BackHandler {
                    val wv = webView
                    if (wv != null && wv.canGoBack()) wv.goBack() else finishCancelled()
                }
            }
        }
    }

    private fun finishWithCookie(header: String) {
        if (finished) return
        finished = true
        handler.removeCallbacks(harvestTick)
        val value = if (site == WebSignInSite.Spotify) {
            cookieHeaderValue(header, site.sessionCookie) ?: header
        } else {
            header
        }
        wipeWebViewData()
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_COOKIE, value))
        finish()
    }

    private fun finishCancelled() {
        if (finished) return
        finished = true
        handler.removeCallbacks(harvestTick)
        wipeWebViewData()
        setResult(Activity.RESULT_CANCELED)
        finish()
    }

    /** Cookies and site data go, whatever the outcome (a fresh profile next time). */
    private fun wipeWebViewData() {
        try {
            val manager = CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        } catch (e: Exception) {
            AppLog.swallowed("signin-wipe", e)
        }
        try {
            webView?.clearCache(true)
            webView?.clearHistory()
        } catch (e: Exception) {
            AppLog.swallowed("signin-wipe", e)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(harvestTick)
        super.onDestroy()
    }
}
