package com.example

import com.example.core.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSettingsTest {
    @Test
    fun iconSize_clampsAndSnapsToStep4() {
        assertEquals(36, LauncherSettings.clampIconSizeDp(20))
        assertEquals(72, LauncherSettings.clampIconSizeDp(120))
        assertEquals(48, LauncherSettings.clampIconSizeDp(49))
        assertEquals(52, LauncherSettings.clampIconSizeDp(51))
    }

    @Test
    fun dockHeight_neverBelow88dp() {
        assertEquals(88, LauncherSettings.computeDockHeightDp(36))
        assertTrue(LauncherSettings.computeDockHeightDp(72) > 88)
    }

    @Test
    fun gridIcon_shrinksOnlyWhenHeightInsufficient() {
        assertEquals(64f, LauncherSettings.computeEffectiveGridIconDp(64, availableGridHeightDp = 700f), 0.1f)
        val shrunk = LauncherSettings.computeEffectiveGridIconDp(72, availableGridHeightDp = 420f)
        assertTrue(shrunk < 72f)
        assertEquals(44f, shrunk, 0.1f)
    }

    @Test
    fun totalPages_neverHidesOccupiedPage_andHidesMostUsedOn1Screen() {
        assertEquals(1, LauncherSettings.computeTotalPages(1, 0, true, true))
        assertEquals(2, LauncherSettings.computeTotalPages(1, 1, true, true))
        assertEquals(3, LauncherSettings.computeTotalPages(2, 0, true, true))
        assertEquals(2, LauncherSettings.computeTotalPages(2, 0, true, false))
    }

    @Test
    fun shouldDrawRain_strictlyRespectsThreshold() {
        assertFalse(LauncherSettings.shouldDrawRain(true, true, 0.0, 0.0f))
        assertFalse(LauncherSettings.shouldDrawRain(true, true, 0.8, 1.0f))
        assertTrue(LauncherSettings.shouldDrawRain(true, true, 1.0, 1.0f))
        assertTrue(LauncherSettings.shouldDrawRain(true, true, 0.1, 0.0f))
        assertFalse(LauncherSettings.shouldDrawRain(false, true, 5.0, 0.0f))
    }
}
