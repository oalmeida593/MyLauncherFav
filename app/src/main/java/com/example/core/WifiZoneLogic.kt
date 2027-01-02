package com.example.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure domain models and Haversine geofence rules for location-based Wi-Fi control.
 */
data class WifiZonePlace(
    val id: String,
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int = WifiZoneLogic.DEFAULT_RADIUS_METERS,
)

enum class WifiZoneTheme(val key: String, val label: String) {
    CYAN("cyan", "Ciano"),
    EMERALD("emerald", "Esmeralda"),
    VIOLET("violet", "Violeta"),
    AMBER("amber", "Âmbar");

    companion object {
        fun fromKey(key: String?): WifiZoneTheme =
            entries.firstOrNull { it.key == key } ?: CYAN
    }
}

data class WifiZoneConfig(
    val enabled: Boolean = false,
    val notifyOnTransition: Boolean = true,
    val manageMobileData: Boolean = true,
    val defaultRadiusMeters: Int = WifiZoneLogic.DEFAULT_RADIUS_METERS,
    val places: List<WifiZonePlace> = emptyList(),
    val lastInsideState: Boolean? = null,
    val lastMatchedPlaceLabel: String? = null,
    val theme: WifiZoneTheme = WifiZoneTheme.CYAN,
)

data class WifiZoneEvaluation(
    val isInsideAny: Boolean,
    val closestPlace: WifiZonePlace?,
    val distanceMeters: Double?,
)

enum class WifiTransition {
    NONE,
    TURN_ON,
    TURN_OFF,
}

data class AddressCandidate(
    val displayAddress: String,
    val latitude: Double,
    val longitude: Double,
)

object WifiZoneLogic {
    const val DEFAULT_RADIUS_METERS = 500
    const val MIN_RADIUS_METERS = 100
    const val MAX_RADIUS_METERS = 2000
    const val RADIUS_STEP_METERS = 50
    private const val HYSTERESIS_METERS = 60.0
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun clampRadiusMeters(meters: Int): Int {
        val clamped = meters.coerceIn(MIN_RADIUS_METERS, MAX_RADIUS_METERS)
        val snapped = (clamped.toFloat() / RADIUS_STEP_METERS).roundToInt() * RADIUS_STEP_METERS
        return snapped.coerceIn(MIN_RADIUS_METERS, MAX_RADIUS_METERS)
    }

    /** Haversine great-circle distance in meters. */
    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Evaluates whether the current coordinates fall inside any saved place.
     * Applies small exit hysteresis (+60m) when already inside to avoid jitter at the edge.
     */
    fun evaluate(
        currentLat: Double,
        currentLon: Double,
        places: List<WifiZonePlace>,
        wasInside: Boolean? = null,
    ): WifiZoneEvaluation {
        if (places.isEmpty()) {
            return WifiZoneEvaluation(
                isInsideAny = false,
                closestPlace = null,
                distanceMeters = null,
            )
        }
        var closestPlace: WifiZonePlace? = null
        var closestDistance = Double.MAX_VALUE
        var insideAny = false

        for (place in places) {
            val d = distanceMeters(currentLat, currentLon, place.latitude, place.longitude)
            val effectiveRadius = place.radiusMeters.toDouble() + if (wasInside == true) HYSTERESIS_METERS else 0.0
            if (d <= effectiveRadius) {
                insideAny = true
            }
            if (d < closestDistance) {
                closestDistance = d
                closestPlace = place
            }
        }

        return WifiZoneEvaluation(
            isInsideAny = insideAny,
            closestPlace = closestPlace,
            distanceMeters = closestDistance,
        )
    }

    fun computeTransition(
        previousInside: Boolean?,
        nowInside: Boolean,
    ): WifiTransition = when {
        previousInside == null -> WifiTransition.NONE
        !previousInside && nowInside -> WifiTransition.TURN_ON
        previousInside && !nowInside -> WifiTransition.TURN_OFF
        else -> WifiTransition.NONE
    }

    fun formatDistance(meters: Double): String {
        val safe = meters.coerceAtLeast(0.0)
        return if (safe < 1000.0) {
            "${safe.roundToInt()} m"
        } else {
            "%.1f km".format(safe / 1000.0).replace('.', ',')
        }
    }
}
