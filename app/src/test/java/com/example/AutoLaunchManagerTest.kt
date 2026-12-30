package com.example

import com.example.core.AutoLaunchLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLaunchManagerTest {
    @Test
    fun isWithinWindow_handlesMidnightCrossover() {
        val start = 22 * 60
        val end = 6 * 60
        assertTrue(AutoLaunchLogic.isWithinWindow(23 * 60, start, end))
        assertTrue(AutoLaunchLogic.isWithinWindow(0 * 60 + 30, start, end))
        assertTrue(AutoLaunchLogic.isWithinWindow(5 * 60 + 59, start, end))
        assertFalse(AutoLaunchLogic.isWithinWindow(6 * 60, start, end))
        assertFalse(AutoLaunchLogic.isWithinWindow(15 * 60, start, end))
    }

    @Test
    fun computeCycleKey_sameCycleBeforeAndAfterMidnight() {
        val start = 22 * 60
        val end = 6 * 60
        val eveningKey = AutoLaunchLogic.computeCycleKey(epochDay = 20000L, minuteOfDay = 23 * 60, startMinute = start, endMinute = end)
        val afterMidnightKey = AutoLaunchLogic.computeCycleKey(epochDay = 20001L, minuteOfDay = 30, startMinute = start, endMinute = end)
        assertEquals(eveningKey, afterMidnightKey)
        assertNull(AutoLaunchLogic.computeCycleKey(epochDay = 20001L, minuteOfDay = 12 * 60, startMinute = start, endMinute = end))
    }

    @Test
    fun shouldTrigger_onlyOncePerCycle_andOnlyWhenUnlocked() {
        val key = AutoLaunchLogic.computeCycleKey(20000L, 23 * 60, 22 * 60, 6 * 60)
        assertFalse(AutoLaunchLogic.shouldTrigger(true, true, false, 20000L, 23 * 60, 22 * 60, 6 * 60, null))
        assertTrue(AutoLaunchLogic.shouldTrigger(true, true, true, 20000L, 23 * 60, 22 * 60, 6 * 60, null))
        assertFalse(AutoLaunchLogic.shouldTrigger(true, true, true, 20001L, 30, 22 * 60, 6 * 60, key))
    }
}
