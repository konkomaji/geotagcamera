package com.geotagcamera.geotagginglocationonphoto.ui.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistogramTest {
    private fun grey(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun blackIsLeftAndWhiteIsRight() {
        val h = histogram(intArrayOf(grey(0), grey(0), grey(255)))
        assertEquals(1f, h.bars.first(), 0f)
        assertEquals(0.5f, h.bars.last(), 0f)
    }

    @Test
    fun warnsOnlyWhenDetailIsLost() {
        val normal = IntArray(100) { grey(40 + it) }
        assertFalse(histogram(normal).run { tooBright || tooDark })
        assertTrue(histogram(IntArray(100) { if (it < 10) grey(255) else grey(120) }).tooBright)
        assertTrue(histogram(IntArray(100) { if (it < 40) grey(2) else grey(120) }).tooDark)
    }

    @Test
    fun noPixelsIsNoCrash() = assertFalse(histogram(IntArray(0)).tooBright)
}
