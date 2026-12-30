package com.example.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

data class LunarPhaseInfo(
    /** Normalized synodic cycle in [0.0, 1.0): 0.0=New, 0.25=First Quarter, 0.5=Full, 0.75=Last Quarter. */
    val phase: Double,
    /** Illuminated fraction in [0.0, 1.0]. */
    val illumination: Double,
    /** True from New Moon through Full Moon (0.0 <= phase < 0.5). */
    val isWaxing: Boolean,
    /** Approximate lunar age in days since the last New Moon. */
    val ageDays: Double,
    val namePtBr: String,
) {
    val illuminationPercent: Int get() = (illumination * 100.0).roundToInt().coerceIn(0, 100)
}

object LunarPhase {
    // Reference astronomical New Moon: 2000-01-06 18:14:00 UTC
    private const val REFERENCE_NEW_MOON_MS = 947_182_440_000.0
    const val SYNODIC_MONTH_DAYS = 29.530588853
    private const val MS_PER_DAY = 86_400_000.0

    fun compute(epochMillis: Long): LunarPhaseInfo {
        val daysSinceRef = (epochMillis.toDouble() - REFERENCE_NEW_MOON_MS) / MS_PER_DAY
        val cycles = daysSinceRef / SYNODIC_MONTH_DAYS
        val phase = cycles - floor(cycles) // Always in [0.0, 1.0)
        val illumination = ((1.0 - cos(2.0 * PI * phase)) * 0.5).coerceIn(0.0, 1.0)
        val isWaxing = phase < 0.5
        val ageDays = phase * SYNODIC_MONTH_DAYS
        return LunarPhaseInfo(
            phase = phase,
            illumination = illumination,
            isWaxing = isWaxing,
            ageDays = ageDays,
            namePtBr = labelForPhase(phase),
        )
    }

    fun labelForPhase(phase: Double): String = when {
        phase < 0.03 || phase >= 0.97 -> "Lua nova"
        phase < 0.22 -> "Lua crescente"
        phase < 0.28 -> "Quarto crescente"
        phase < 0.47 -> "Crescente gibosa"
        phase < 0.53 -> "Lua cheia"
        phase < 0.72 -> "Minguante gibosa"
        phase < 0.78 -> "Quarto minguante"
        else -> "Lua minguante"
    }
}
