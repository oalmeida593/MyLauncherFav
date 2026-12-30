package com.example

import com.example.core.WifiTransition
import com.example.core.WifiZoneLogic
import com.example.core.WifiZonePlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiZoneLogicTest {
    private val home = WifiZonePlace(
        id = "home",
        label = "Casa",
        address = "Centro, Araraquara - SP",
        latitude = -21.7946,
        longitude = -48.1766,
        radiusMeters = 500,
    )

    @Test
    fun distanceMeters_zeroForSameCoordinate() {
        val d = WifiZoneLogic.distanceMeters(home.latitude, home.longitude, home.latitude, home.longitude)
        assertEquals(0.0, d, 0.01)
    }

    @Test
    fun evaluate_detectsInsideAndOutside500mRadius() {
        // ~0.002 deg lat is ~222m (inside 500m)
        val inside = WifiZoneLogic.evaluate(home.latitude + 0.002, home.longitude, listOf(home), wasInside = false)
        assertTrue(inside.isInsideAny)
        assertEquals("Casa", inside.closestPlace?.label)

        // ~0.008 deg lat is ~890m (outside 500m)
        val outside = WifiZoneLogic.evaluate(home.latitude + 0.008, home.longitude, listOf(home), wasInside = false)
        assertFalse(outside.isInsideAny)
    }

    @Test
    fun evaluate_appliesExitHysteresisWhenAlreadyInside() {
        // ~0.0047 deg lat is ~522m (outside 500m normally, inside with +60m exit hysteresis)
        val latAt522m = home.latitude + 0.0047
        val entering = WifiZoneLogic.evaluate(latAt522m, home.longitude, listOf(home), wasInside = false)
        assertFalse(entering.isInsideAny)

        val staying = WifiZoneLogic.evaluate(latAt522m, home.longitude, listOf(home), wasInside = true)
        assertTrue(staying.isInsideAny)
    }

    @Test
    fun computeTransition_emitsOnlyOnStateChange() {
        assertEquals(WifiTransition.NONE, WifiZoneLogic.computeTransition(null, true))
        assertEquals(WifiTransition.TURN_ON, WifiZoneLogic.computeTransition(false, true))
        assertEquals(WifiTransition.TURN_OFF, WifiZoneLogic.computeTransition(true, false))
        assertEquals(WifiTransition.NONE, WifiZoneLogic.computeTransition(true, true))
    }

    @Test
    fun formatDistance_formatsMetersAndKilometers() {
        assertEquals("230 m", WifiZoneLogic.formatDistance(230.4))
        assertEquals("1,4 km", WifiZoneLogic.formatDistance(1420.0))
    }
}
