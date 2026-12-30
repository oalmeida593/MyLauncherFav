package com.example.core

import java.util.Calendar
import java.util.Locale

data class SleepMediaConfig(
    val enabled: Boolean = false,
    val hour: Int = SleepMediaLogic.DEFAULT_HOUR,
    val minute: Int = SleepMediaLogic.DEFAULT_MINUTE,
    val pauseAudio: Boolean = true,
    val returnToHome: Boolean = true,
    val muteMediaVolume: Boolean = false,
    val selectedPackages: List<String> = SleepMediaLogic.DEFAULT_SELECTED_PACKAGES,
    val lastTriggeredDateKey: String? = null,
)

object SleepMediaLogic {
    const val DEFAULT_HOUR = 0
    const val DEFAULT_MINUTE = 0

    const val PKG_YOUTUBE = "com.google.android.youtube"
    const val PKG_TIKTOK = "com.zhiliaoapp.musically"
    const val PKG_TIKTOK_TRILL = "com.ss.android.ugc.trill"
    const val PKG_TIKTOK_LITE = "com.zhiliaoapp.musically.go"

    val DEFAULT_SELECTED_PACKAGES: List<String> = listOf(
        PKG_YOUTUBE,
        PKG_TIKTOK,
        PKG_TIKTOK_TRILL,
        PKG_TIKTOK_LITE,
    )

    val KNOWN_MEDIA_PACKAGES: Set<String> = setOf(
        "com.spotify.music",
        PKG_YOUTUBE,
        "com.google.android.apps.youtube.music",
        "com.netflix.mediaclient",
        "deezer.android.app",
        "com.amazon.avod.thirdpartyclient",
        "com.amazon.mp3",
        "com.disney.disneyplus",
        "tv.twitch.android.app",
        PKG_TIKTOK,
        PKG_TIKTOK_TRILL,
        PKG_TIKTOK_LITE,
        "com.soundcloud.android",
        "com.aspiro.tidal",
        "com.apple.android.music",
        "au.com.shiftyjelly.pocketcasts",
        "org.videolan.vlc",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.sec.android.app.music",
        "com.globo.globotv",
        "com.wbd.stream",
        "com.crunchyroll.crunchyroid",
        "com.google.android.apps.podcasts",
    )

    fun clampHour(hour: Int): Int = hour.coerceIn(0, 23)
    fun clampMinute(minute: Int): Int = minute.coerceIn(0, 59)

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", clampHour(hour), clampMinute(minute))

    fun buildDateKey(nowMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    /**
     * Computes the next epoch timestamp strictly in the future for [hour]:[minute] local time.
     */
    fun computeNextTriggerMillis(
        nowMillis: Long,
        hour: Int,
        minute: Int,
    ): Long {
        val safeHour = clampHour(hour)
        val safeMinute = clampMinute(minute)
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= nowMillis) {
            target.add(Calendar.DAY_OF_MONTH, 1)
        }
        return target.timeInMillis
    }

    fun resolveTargetPackages(
        selectedPackages: List<String>,
        installedPackages: Collection<String>,
    ): List<String> {
        return if (selectedPackages.isNotEmpty()) {
            selectedPackages.filter { it in installedPackages }.distinct()
        } else {
            installedPackages.filter { it in KNOWN_MEDIA_PACKAGES }.distinct()
        }
    }
}
