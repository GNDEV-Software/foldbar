package dev.foldbar.config

import android.content.Context
import android.os.SystemClock

/** When the hook inside One UI Home last asked Foldbar for its settings. */
object HookStatus {
    const val LAUNCHER = "com.sec.android.app.launcher"
    private const val PREFS = "hook_status"
    private const val SEEN_AT = "seen_at"

    /** Written once per boot: the hook asks on every swipe, and only the first time matters. */
    fun markSeen(context: Context) {
        if (seenSinceBoot(context)) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(SEEN_AT, System.currentTimeMillis()).apply()
    }

    /** The hook has run since the phone last started. */
    fun seenSinceBoot(context: Context): Boolean {
        val seen = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(SEEN_AT, 0)
        val bootedAt = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        return seen > bootedAt
    }
}
