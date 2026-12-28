package com.geotagcamera.geotagginglocationonphoto.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class NearestStepTest {
    @Test
    fun `the default shutter shows 1-60 also when the sensor has no 1 s step`() {
        val steps = listOf(8000, 4000, 2000, 1000, 500, 250, 125, 60, 30, 15, 8, 4, 2).map { 1_000_000_000L / it }
        assertEquals("1/60 s", shutterLabel(steps[nearestStep(steps, ProState().shutterNs)]))
    }

    @Test
    fun `a value outside the range takes the closest end`() {
        assertEquals(0, nearestStep(listOf(100, 200, 400), 50))
        assertEquals(2, nearestStep(listOf(100, 200, 400), 6400))
    }
}
