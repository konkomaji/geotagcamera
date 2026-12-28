package com.geotagcamera.geotagginglocationonphoto.ui.capture

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Test

class SteadyRotationTest {
    @Test
    fun `sensor noise around 45 degrees never flips the side`() {
        for (start in listOf(Surface.ROTATION_0, Surface.ROTATION_270)) {
            var side = start
            listOf(44, 46, 43, 47, 40, 50, 45).forEach { side = steadyRotation(it, side) }
            assertEquals(start, side)
        }
    }

    @Test
    fun `a clear turn is followed in every direction`() {
        assertEquals(Surface.ROTATION_270, steadyRotation(61, Surface.ROTATION_0))
        assertEquals(Surface.ROTATION_90, steadyRotation(299, Surface.ROTATION_0))
        assertEquals(Surface.ROTATION_0, steadyRotation(29, Surface.ROTATION_270))
        assertEquals(Surface.ROTATION_0, steadyRotation(331, Surface.ROTATION_90))
        assertEquals(Surface.ROTATION_180, steadyRotation(180, Surface.ROTATION_0))
        assertEquals(Surface.ROTATION_0, steadyRotation(359, Surface.ROTATION_0))
    }
}
