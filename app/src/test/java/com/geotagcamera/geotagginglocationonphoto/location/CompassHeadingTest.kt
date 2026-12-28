package com.geotagcamera.geotagginglocationonphoto.location

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rotation matrices are row-major, device to world (X east, Y north, Z up),
 * the layout SensorManager.getRotationMatrixFromVector produces.
 */
class CompassHeadingTest {
    /** Phone upright in portrait, back camera facing [heading] degrees. */
    private fun upright(heading: Double): FloatArray {
        val h = Math.toRadians(heading)
        // Device X (right edge) points heading+90, Y (top) points up, Z (screen) points at the user.
        val x = floatArrayOf(cos(h).toFloat(), (-sin(h)).toFloat(), 0f)
        val y = floatArrayOf(0f, 0f, 1f)
        val z = floatArrayOf((-sin(h)).toFloat(), (-cos(h)).toFloat(), 0f)
        return floatArrayOf(x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2])
    }

    /** Phone flat on a table, screen up, top edge pointing [heading] degrees. */
    private fun flat(heading: Double): FloatArray {
        val h = Math.toRadians(heading)
        val x = floatArrayOf(cos(h).toFloat(), (-sin(h)).toFloat(), 0f)
        val y = floatArrayOf(sin(h).toFloat(), cos(h).toFloat(), 0f)
        val z = floatArrayOf(0f, 0f, 1f)
        return floatArrayOf(x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2])
    }

    @Test fun uprightPhoneReportsWhereTheCameraFaces() {
        for (h in listOf(0.0, 45.0, 90.0, 180.0, 270.0, 359.0)) {
            val got = CompassHeading.cameraAzimuthDegrees(upright(h))
            assertNotNull(got)
            assertEquals("heading $h", 0f, CompassHeading.angleDiff(got!!, h.toFloat()), 0.01f)
        }
    }

    @Test fun flatPhoneFallsBackToTheTopEdge() {
        for (h in listOf(0.0, 90.0, 225.0)) {
            val got = CompassHeading.cameraAzimuthDegrees(flat(h))!!
            assertEquals("heading $h", 0f, CompassHeading.angleDiff(got, h.toFloat()), 0.01f)
        }
    }

    @Test fun angleDiffWrapsAroundNorth() {
        assertEquals(2f, CompassHeading.angleDiff(359f, 1f), 0.001f)
        assertEquals(0f, CompassHeading.normalize(360f), 0.001f)
        assertEquals(350f, CompassHeading.normalize(-10f), 0.001f)
    }

    /** Back camera facing [heading], pitched [up] degrees above the horizon, phone held as [rotation]. */
    private fun held(heading: Double, up: Double, rotation: Int): FloatArray {
        val h = Math.toRadians(heading); val e = Math.toRadians(up)
        val view = doubleArrayOf(sin(h) * cos(e), cos(h) * cos(e), sin(e))
        val top = doubleArrayOf(-sin(h) * sin(e), -cos(h) * sin(e), cos(e)) // the photo's top edge
        val right = doubleArrayOf(cos(h), -sin(h), 0.0)
        fun neg(v: DoubleArray) = DoubleArray(3) { -v[it] }
        val (x, y) = when (rotation) {
            Surface.ROTATION_90 -> neg(top) to right
            Surface.ROTATION_180 -> neg(right) to neg(top)
            Surface.ROTATION_270 -> top to neg(right)
            else -> right to top
        }
        val z = neg(view)
        return FloatArray(9) { i -> when (i % 3) { 0 -> x[i / 3]; 1 -> y[i / 3]; else -> z[i / 3] }.toFloat() }
    }

    @Test fun everyTiltAndEveryHoldGivesTheSameHeading() {
        for (rotation in 0..3) for (up in listOf(-89.0, -70.0, -60.0, -20.0, 0.0, 30.0, 60.0, 70.0, 89.0)) for (h in listOf(10.0, 200.0, 355.0)) {
            val got = CompassHeading.cameraAzimuthDegrees(held(h, up, rotation), rotation = rotation)!!
            assertEquals("heading $h, $up up, rotation $rotation", 0f, CompassHeading.angleDiff(got, h.toFloat()), 0.1f)
        }
    }

    @Test fun frontCameraLooksTheOtherWay() {
        for (tilt in listOf(-80.0, 0.0, 40.0, 80.0)) {
            val got = CompassHeading.cameraAzimuthDegrees(held(90.0, tilt, Surface.ROTATION_0), front = true)!!
            assertEquals("tilt $tilt", 0f, CompassHeading.angleDiff(got, 270f), 0.1f)
        }
    }

    @Test fun weakCompassNeedsTwoSecondsAndRecovers() {
        val q = CompassQuality()
        q.add(46f, 3, 46f, 0); assertFalse(q.weak)
        q.add(90f, 3, 46f, 100); q.add(46f, 3, 46f, 1_500); q.add(90f, 3, 46f, 2_200); assertFalse("a short disturbance", q.weak)
        q.add(90f, 3, 46f, 4_300); assertTrue("metal close by", q.weak)
        q.add(46f, 3, 46f, 4_400); assertTrue(q.weak); q.add(46f, 3, 46f, 6_500); assertFalse(q.weak)
        q.add(46f, 0, null, 7_000); q.add(46f, 0, null, 9_100); assertTrue("the sensor asks for calibration", q.weak)
    }
}
