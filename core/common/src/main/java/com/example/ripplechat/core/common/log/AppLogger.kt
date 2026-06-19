package com.example.ripplechat.core.common.log

import android.util.Log

/**
 * Thin wrapper over [android.util.Log] so the rest of the app logs through one
 * seam instead of calling the platform logger directly. This keeps tag usage
 * consistent, lets debug spam be stripped in release builds (see [enabled]), and
 * gives us a single place to later route logs to crash reporting/telemetry.
 *
 * Usage: `AppLogger.e(TAG, "sendMessage failed", throwable)`.
 */
object AppLogger {

    /** Flip to `false` (e.g. from `BuildConfig.DEBUG`) to silence verbose/debug logs. */
    @Volatile
    var enabled: Boolean = true

    fun d(tag: String, message: String) {
        if (enabled) Log.d(tag, message)
    }

    fun i(tag: String, message: String) {
        if (enabled) Log.i(tag, message)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        Log.w(tag, message, throwable)
    }

    /** Errors are always logged, even when [enabled] is false. */
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        Log.e(tag, message, throwable)
    }
}
