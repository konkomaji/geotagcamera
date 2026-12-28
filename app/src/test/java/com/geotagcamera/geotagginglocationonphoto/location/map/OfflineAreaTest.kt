package com.geotagcamera.geotagginglocationonphoto.location.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAreaTest {
    private val kolkata = 22.57
    private fun mb(radius: Int, streets: Boolean) = OfflineMaps.estimate(kolkata, radius, OfflineMaps.maxZoom(radius, streets)) / 1_000_000

    /** Measured for Kolkata on 2026-12-28: 20 MB, 3 MB and 40 MB. The guess may be high, never far too low. */
    @Test fun theSizeGuessIsCloseToWhatWasMeasured() {
        assertTrue("30 km, every street: ${mb(30, true)}", mb(30, true) in 18..35)
        assertTrue("30 km, main roads: ${mb(30, false)}", mb(30, false) in 3..12)
        assertTrue("300 km, main roads: ${mb(300, false)}", mb(300, false) in 35..60)
    }

    @Test fun wideAreasNeverAskForEveryStreet() {
        assertEquals(14.0, OfflineMaps.maxZoom(100, true), 0.0)
        assertEquals(12.0, OfflineMaps.maxZoom(101, true), 0.0)
        assertEquals(12.0, OfflineMaps.maxZoom(10, false), 0.0)
    }

    @Test fun zoomAndRadiusAreTheSameThing() {
        for (km in listOf(2.0, 30.0, 300.0)) for (lat in listOf(0.0, kolkata, -60.0)) {
            assertEquals(km, OfflineMaps.radiusFor(OfflineMaps.zoomFor(km, lat, 150.0), lat, 150.0), 0.001)
        }
    }
}
