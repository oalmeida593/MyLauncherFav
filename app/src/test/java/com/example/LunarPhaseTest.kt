package com.example

import com.example.core.LunarPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class LunarPhaseTest {

    private fun utcMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun referenceNewMoon_isNew() {
        val info = LunarPhase.compute(utcMillis(2000, Calendar.JANUARY, 6, 18, 14))
        assertTrue(info.illumination < 0.01)
        assertEquals("Lua nova", info.namePtBr)
    }

    @Test
    fun knownNewMoon2024_isNew() {
        val info = LunarPhase.compute(utcMillis(2024, Calendar.JANUARY, 11, 11, 57))
        assertTrue("Expected < 2% illum, got ${info.illumination}", info.illumination < 0.02)
        assertEquals("Lua nova", info.namePtBr)
    }

    @Test
    fun knownFullMoon2024_isFull() {
        val info = LunarPhase.compute(utcMillis(2024, Calendar.JANUARY, 25, 17, 54))
        assertTrue("Expected > 98% illum, got ${info.illumination}", info.illumination > 0.98)
        assertEquals("Lua cheia", info.namePtBr)
    }

    @Test
    fun knownFirstQuarter2025_isWaxingHalf() {
        val info = LunarPhase.compute(utcMillis(2025, Calendar.JANUARY, 6, 23, 56))
        assertTrue(info.isWaxing)
        assertEquals(0.5, info.illumination, 0.06)
        assertEquals("Quarto crescente", info.namePtBr)
    }

    @Test
    fun knownLastQuarter2025_isWaningHalf() {
        val info = LunarPhase.compute(utcMillis(2025, Calendar.JANUARY, 21, 20, 31))
        assertFalse(info.isWaxing)
        assertEquals(0.5, info.illumination, 0.06)
        assertEquals("Quarto minguante", info.namePtBr)
    }
}
