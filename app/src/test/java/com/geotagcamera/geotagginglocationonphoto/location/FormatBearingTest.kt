package com.geotagcamera.geotagginglocationonphoto.location

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatBearingTest {
    @Test
    fun `degrees come with the nearest compass point`() {
        assertEquals("245° SW", formatBearing(245f))
        assertEquals("22° N", formatBearing(22.4f))
        assertEquals("23° NE", formatBearing(22.6f))
        assertEquals("338° N", formatBearing(338f))
    }

    @Test
    fun `a full turn is north, never 360`() {
        assertEquals("0° N", formatBearing(359.7f))
        assertEquals("270° W", formatBearing(-90f))
    }
}
