package com.example.core

/**
 * Pure JVM rules for Auto-Launch time windows (including midnight crossover),
 * cycle keys (identified by window start), and confirmation gating.
 */
object AutoLaunchLogic {

    /**
     * Returns true when [minuteOfDay] (0..1439) falls inside [startMinute]..[endMinute].
     * Supports windows crossing midnight (e.g., 22:00 (1320) -> 06:00 (360)).
     */
    fun isWithinWindow(
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int,
    ): Boolean {
        val m = normalizeMinute(minuteOfDay)
        val start = normalizeMinute(startMinute)
        val end = normalizeMinute(endMinute)
        if (start == end) return true // full 24h window
        return if (start < end) {
            m in start until end
        } else {
            m >= start || m < end
        }
    }

    /**
     * Computes a stable cycle key identified by the date of the *start* of the active window.
     * For example, for window 22:00-06:00:
     * - 2026-12-25 23:00 -> "2026-12-25@1320"
     * - 2026-12-26 00:30 -> "2026-12-25@1320" (same cycle!)
     * - 2026-12-26 12:00 -> null (outside window)
     */
    fun computeCycleKey(
        epochDay: Long,
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int,
    ): String? {
        val m = normalizeMinute(minuteOfDay)
        val start = normalizeMinute(startMinute)
        val end = normalizeMinute(endMinute)
        if (!isWithinWindow(m, start, end)) return null
        val cycleDay = if (start > end && m < end) epochDay - 1L else epochDay
        return "$cycleDay@$start"
    }

    fun shouldTrigger(
        enabled: Boolean,
        hasTargetApps: Boolean,
        isUnlocked: Boolean,
        epochDay: Long,
        minuteOfDay: Int,
        startMinute: Int,
        endMinute: Int,
        lastConsumedCycleKey: String?,
    ): Boolean {
        if (!enabled || !hasTargetApps || !isUnlocked) return false
        val cycleKey = computeCycleKey(epochDay, minuteOfDay, startMinute, endMinute) ?: return false
        return cycleKey != lastConsumedCycleKey
    }

    fun cycleKeyToConsumeOnConfirmation(
        confirmed: Boolean,
        pendingCycleKey: String?,
    ): String? = if (confirmed) pendingCycleKey else null

    private fun normalizeMinute(minute: Int): Int = ((minute % 1440) + 1440) % 1440
}
