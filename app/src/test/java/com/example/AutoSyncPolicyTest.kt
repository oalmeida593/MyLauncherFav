package com.example

import com.example.core.AutoSyncPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AutoSyncPolicyTest {

    private fun localMillis(hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun isInsideWindow_allows0700Through1700Only() {
        assertFalse(AutoSyncPolicy.isInsideWindow(localMillis(6, 59)))
        assertTrue(AutoSyncPolicy.isInsideWindow(localMillis(7, 0)))
        assertTrue(AutoSyncPolicy.isInsideWindow(localMillis(12, 30)))
        assertTrue(AutoSyncPolicy.isInsideWindow(localMillis(17, 0)))
        assertFalse(AutoSyncPolicy.isInsideWindow(localMillis(17, 1)))
        assertFalse(AutoSyncPolicy.isInsideWindow(localMillis(23, 30)))
    }

    @Test
    fun shouldRun_respectsTwoHourIntervalInsideWindow() {
        val t9 = localMillis(9, 0)
        val t1030 = localMillis(10, 30)
        val t11 = localMillis(11, 0)
        val t18 = localMillis(18, 0)

        assertTrue(AutoSyncPolicy.shouldRun(nowMillis = t9, lastSyncMillis = 0L))
        assertFalse(AutoSyncPolicy.shouldRun(nowMillis = t1030, lastSyncMillis = t9))
        assertTrue(AutoSyncPolicy.shouldRun(nowMillis = t11, lastSyncMillis = t9))
        assertFalse(AutoSyncPolicy.shouldRun(nowMillis = t18, lastSyncMillis = t9))
    }
}
