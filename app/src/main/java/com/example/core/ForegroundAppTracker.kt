package com.example.core

/**
 * Pure JVM tracker used to confirm whether an auto-launched target app actually reached
 * the foreground (via Accessibility window events) or whether the launcher left foreground.
 */
class ForegroundAppTracker(
    private val launcherPackageName: String,
    private val confirmationWindowMs: Long = 10_000L,
) {
    private var pendingPackages: Set<String> = emptySet()
    private var pendingStartTimeMs: Long = -1L

    fun beginAttempt(targetPackages: Collection<String>, nowMs: Long) {
        pendingPackages = targetPackages.filter { it.isNotBlank() && it != launcherPackageName }.toSet()
        pendingStartTimeMs = if (pendingPackages.isNotEmpty()) nowMs else -1L
    }

    fun clear() {
        pendingPackages = emptySet()
        pendingStartTimeMs = -1L
    }

    fun hasPendingAttempt(nowMs: Long): Boolean {
        if (pendingPackages.isEmpty() || pendingStartTimeMs < 0L) return false
        return (nowMs - pendingStartTimeMs) in 0L..confirmationWindowMs
    }

    /**
     * Called when AccessibilityService observes a foreground package change.
     * Returns true if this confirms the pending auto-launch attempt.
     */
    fun onForegroundPackageChanged(packageName: String?, nowMs: Long): Boolean {
        if (!hasPendingAttempt(nowMs) || packageName.isNullOrBlank()) return false
        if (packageName in pendingPackages) {
            clear()
            return true
        }
        return false
    }

    /**
     * Fallback confirmation when AccessibilityService is disabled: launcher paused shortly after dispatch.
     */
    fun onLauncherLeftForeground(nowMs: Long): Boolean {
        if (!hasPendingAttempt(nowMs)) return false
        clear()
        return true
    }
}
