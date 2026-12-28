package com.geotagcamera.geotagginglocationonphoto.location.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapDetailTest {
    private val side = 512
    private fun detail(colour: (x: Int, y: Int) -> Int) = mapDetail(IntArray(side * side) { colour(it % side, it / side) }, side)

    @Test fun plainLandHasNoDetailWhateverItsColour() {
        assertEquals(0f, detail { _, _ -> 0xFFF8F4F0.toInt() }, 0f)
        assertEquals(0f, detail { _, _ -> 0xFFB0D59A.toInt() }, 0f)
    }

    @Test fun oneRoadAcrossTheMapIsEnough() {
        val road = { d: Int -> if (d in 250..252 || d in 262..264) 0xFFCFCDCA.toInt() else if (d in 253..261) 0xFFFFFFFF.toInt() else 0xFFF8F4F0.toInt() }
        assertTrue(detail { x, _ -> road(x) } >= ENOUGH_DETAIL)
        assertTrue(detail { _, y -> road(y) } >= ENOUGH_DETAIL)
    }

    @Test fun aShortTrackInTheCornerIsNotEnough() {
        assertTrue(detail { x, y -> if (x in 0..40 && y in 100..103) 0xFFCFCDCA.toInt() else 0xFFF8F4F0.toInt() } < ENOUGH_DETAIL)
    }
}
