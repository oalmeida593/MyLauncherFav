package com.example

import com.example.core.SleepMediaConfig
import com.example.core.SleepMediaLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SleepMediaLogicTest {
    @Test
    fun formatTime_padsZeroesForMidnight() {
        assertEquals("00:00", SleepMediaLogic.formatTime(0, 0))
        assertEquals("23:05", SleepMediaLogic.formatTime(23, 5))
    }

    @Test
    fun computeNextTriggerMillis_alwaysReturnsFutureMidnight() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, 22, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = SleepMediaLogic.computeNextTriggerMillis(cal.timeInMillis, hour = 0, minute = 0)
        assertTrue(next > cal.timeInMillis)

        val target = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(30, target.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, target.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, target.get(Calendar.MINUTE))
    }

    @Test
    fun defaultConfig_preselectsYouTubeAndTikTok() {
        val config = SleepMediaConfig()
        val installed = listOf(
            "com.spotify.music",
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.example.random",
        )
        val targets = SleepMediaLogic.resolveTargetPackages(config.selectedPackages, installed)
        assertEquals(listOf("com.google.android.youtube", "com.zhiliaoapp.musically"), targets)
    }

    @Test
    fun resolveTargetPackages_usesKnownMediaWhenNoneSelected() {
        val installed = listOf("com.spotify.music", "com.example.random", "com.google.android.youtube")
        val autoTargets = SleepMediaLogic.resolveTargetPackages(emptyList(), installed)
        assertEquals(listOf("com.spotify.music", "com.google.android.youtube"), autoTargets)

        val explicitTargets = SleepMediaLogic.resolveTargetPackages(listOf("com.example.random"), installed)
        assertEquals(listOf("com.example.random"), explicitTargets)
    }
}
