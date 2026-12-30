package com.example

import com.example.core.ForegroundAppTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundAppTrackerTest {
    @Test
    fun confirmsWhenTargetAppEntersForeground() {
        val tracker = ForegroundAppTracker("com.example")
        tracker.beginAttempt(listOf("com.target.app"), nowMs = 1_000L)
        assertFalse(tracker.onForegroundPackageChanged("com.other.app", nowMs = 2_000L))
        assertTrue(tracker.onForegroundPackageChanged("com.target.app", nowMs = 3_000L))
        assertFalse(tracker.hasPendingAttempt(nowMs = 3_100L))
    }

    @Test
    fun fallbackConfirmsWhenLauncherLeavesForegroundWithinWindow() {
        val tracker = ForegroundAppTracker("com.example", confirmationWindowMs = 5_000L)
        tracker.beginAttempt(listOf("com.target.app"), nowMs = 1_000L)
        assertTrue(tracker.onLauncherLeftForeground(nowMs = 2_500L))
        assertFalse(tracker.onLauncherLeftForeground(nowMs = 2_600L))
    }

    @Test
    fun expiresAfterConfirmationWindow() {
        val tracker = ForegroundAppTracker("com.example", confirmationWindowMs = 5_000L)
        tracker.beginAttempt(listOf("com.target.app"), nowMs = 1_000L)
        assertFalse(tracker.onForegroundPackageChanged("com.target.app", nowMs = 9_000L))
    }
}
