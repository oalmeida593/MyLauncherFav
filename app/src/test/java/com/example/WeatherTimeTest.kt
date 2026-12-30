package com.example

import com.example.core.WeatherTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherTimeTest {
    @Test
    fun parseIsoMinutes_validTimestamp_returnsMinutesFromMidnight() {
        assertEquals(372, WeatherTime.parseIsoMinutes("2026-12-16T06:12"))
        assertEquals(0, WeatherTime.parseIsoMinutes("2026-12-16T00:00"))
        assertEquals(1439, WeatherTime.parseIsoMinutes("2026-12-16T23:59"))
    }

    @Test
    fun parseIsoMinutes_invalid_returnsNull() {
        assertNull(WeatherTime.parseIsoMinutes(null))
        assertNull(WeatherTime.parseIsoMinutes(""))
        assertNull(WeatherTime.parseIsoMinutes("2026-12-16T25:99"))
    }

    @Test
    fun formatMinutes_wrapsAroundMidnight() {
        assertEquals("06:12", WeatherTime.formatMinutes(372))
        assertEquals("23:30", WeatherTime.formatMinutes(-30))
        assertEquals("00:30", WeatherTime.formatMinutes(1470))
    }
}
