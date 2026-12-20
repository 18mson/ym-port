package com.ymport

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Central diagnostic log (Fase 0 of IMPROVEMENT_PLAN.md): replaces the many
 * silently-swallowed `catch (e: Exception) {}` sites. Best-effort callers
 * record here instead of failing loudly; the file can be shared from
 * Settings › About › Share diagnostics.
 *
 * Mirrors to logcat under tag `ym-port`. The file is capped: once it passes
 * [MAX_BYTES] it is restarted, so diagnostics never grow without bound.
 * Logging must never break the caller — every failure here is swallowed.
 */
object AppLog {

    private const val TAG = "ym-port"
    private const val MAX_BYTES = 512 * 1024
    private val lock = Any()
    private val stamp = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var file: File? = null

    fun init(context: Context) {
        try {
            val dir = File(context.cacheDir, "logs").apply { mkdirs() }
            file = File(dir, "ym-port.log")
        } catch (e: Exception) {
            file = null
        }
    }

    fun i(tag: String, message: String, error: Throwable? = null) = record(Log.INFO, tag, message, error)

    fun w(tag: String, message: String, error: Throwable? = null) = record(Log.WARN, tag, message, error)

    fun e(tag: String, message: String, error: Throwable? = null) = record(Log.ERROR, tag, message, error)

    private fun record(level: Int, tag: String, message: String, error: Throwable?) {
        val line = buildString {
            append(stamp.format(Date()))
            append(' ')
            append(when (level) {
                Log.INFO -> "I"
                Log.WARN -> "W"
                else -> "E"
            })
            append('/')
            append(tag)
            append(": ")
            append(message)
            if (error != null) {
                append(" — ")
                append(error.javaClass.simpleName)
                error.message?.let { append(": "); append(it) }
            }
        }
        try {
            Log.println(level, TAG, line.substringAfter(' '))
        } catch (e: Exception) {
            // android.util.Log is a stub in unit tests; the file is what matters.
        }
        val target = file ?: return
        synchronized(lock) {
            try {
                if (target.exists() && target.length() > MAX_BYTES) target.delete()
                target.appendText(line + "\n")
            } catch (e: Exception) {
                // Diagnostics are best-effort by design.
            }
        }
    }

    /** The tail of the log (at most [maxChars] chars), for sharing. Empty if none yet. */
    fun recent(maxChars: Int = 48 * 1024): String {
        val target = file ?: return ""
        return synchronized(lock) {
            try {
                if (!target.exists()) return ""
                val text = target.readText()
                if (text.length <= maxChars) text else text.takeLast(maxChars)
            } catch (e: Exception) {
                ""
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            try {
                file?.delete()
            } catch (e: Exception) {
                // ignored, diagnostics are best-effort
            }
        }
    }

    fun sizeBytes(): Long = try {
        file?.takeIf { it.exists() }?.length() ?: 0L
    } catch (e: Exception) {
        0L
    }

    /** Record a swallowed best-effort failure with the same message the caller saw. */
    fun swallowed(tag: String, error: Throwable) = w(tag, error.message ?: "failed", error)
}
