package com.example.core

/**
 * Pure JVM helper for converting Open-Meteo ISO local timestamps (e.g. "2026-12-16T06:12")
 * into minutes since midnight (0..1439).
 */
object WeatherTime {
    fun parseIsoMinutes(isoDateTime: String?): Int? {
        if (isoDateTime.isNullOrBlank()) return null
        val tIndex = isoDateTime.indexOf('T')
        val timePart = if (tIndex >= 0) isoDateTime.substring(tIndex + 1) else isoDateTime
        val parts = timePart.trim().split(':')
        if (parts.size < 2) return null
        val hour = parts[0].take(2).toIntOrNull() ?: return null
        val minute = parts[1].take(2).toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = ((totalMinutes % 1440) + 1440) % 1440
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }

    fun formatShortHour(isoDateTime: String?): String {
        val mins = parseIsoMinutes(isoDateTime) ?: return "--:--"
        return formatMinutes(mins)
    }
}
