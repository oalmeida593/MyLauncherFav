package com.example.core

import android.content.Context
import java.util.Calendar

object AutoSyncPolicy {
    const val START_HOUR = 7
    const val END_HOUR = 17
    const val START_MINUTE_OF_DAY = START_HOUR * 60       // 07:00
    const val END_MINUTE_OF_DAY = END_HOUR * 60           // 17:00
    const val INTERVAL_MS = 2L * 60L * 60L * 1000L        // 2 hours

    private const val KEY_LAST_AUTO_SYNC_MS = "last_auto_sync_ms"

    fun isInsideWindow(epochMillis: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return minuteOfDay in START_MINUTE_OF_DAY..END_MINUTE_OF_DAY
    }

    fun shouldRun(nowMillis: Long, lastSyncMillis: Long): Boolean {
        if (!isInsideWindow(nowMillis)) return false
        if (lastSyncMillis <= 0L) return true
        return (nowMillis - lastSyncMillis) >= INTERVAL_MS
    }

    fun loadLastSyncMillis(context: Context): Long {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_AUTO_SYNC_MS, 0L)
    }

    fun saveLastSyncMillis(context: Context, epochMillis: Long) {
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_AUTO_SYNC_MS, epochMillis)
            .apply()
    }
}
