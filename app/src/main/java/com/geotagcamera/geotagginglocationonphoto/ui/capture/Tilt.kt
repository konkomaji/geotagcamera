package com.geotagcamera.geotagginglocationonphoto.ui.capture

/**
 * How the phone was held, from the gravity sensor. [rollDegrees]: rotation
 * away from the nearest upright or sideways hold (0 = level horizon).
 * [pitchDegrees]: camera aimed up (+) or down (-) from the horizon.
 */
data class Tilt(val rollDegrees: Float, val pitchDegrees: Float) {
    val level: Boolean get() = kotlin.math.abs(rollDegrees) < LEVEL_WITHIN

    companion object {
        const val LEVEL_WITHIN = 1f

        /** From an accelerometer/gravity reading in device axes (x right, y up, z out of the screen). */
        fun fromGravity(x: Float, y: Float, z: Float): Tilt {
            // Angle of "down" in the screen plane: 0 when held upright in portrait.
            val screenAngle = Math.toDegrees(kotlin.math.atan2(x.toDouble(), y.toDouble())).toFloat()
            // Distance to the nearest of 0/90/180/270, so landscape holds read level too.
            var roll = ((screenAngle % 90f) + 90f) % 90f
            if (roll > 45f) roll -= 90f
            val flat = kotlin.math.sqrt((x * x + y * y).toDouble())
            // Screen facing up while held upright means the camera points down.
            val pitch = -Math.toDegrees(kotlin.math.atan2(z.toDouble(), flat)).toFloat()
            return Tilt(roll, pitch)
        }

        /** The horizon line's on-screen rotation (Compose degrees, clockwise) for the same reading. */
        fun horizonAngle(x: Float, y: Float): Float =
            Math.toDegrees(kotlin.math.atan2(x.toDouble(), y.toDouble())).toFloat()
    }
}
