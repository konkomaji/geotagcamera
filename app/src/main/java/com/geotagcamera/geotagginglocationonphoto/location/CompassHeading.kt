package com.geotagcamera.geotagginglocationonphoto.location

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The compass direction the camera in use faces, for the stamp's bearing chip
 * and EXIF GPSImgDirection.
 *
 * GPS bearing ([android.location.Location.getBearing]) is the direction of
 * travel: it needs the user to be walking, lags by seconds, and is often
 * wrong for a photo taken while standing still (GitHub issue #11). This reads
 * the phone's orientation sensors instead, like a compass app does.
 *
 * The back camera looks along the device's -Z axis, the front camera along +Z.
 * That vector in world coordinates gives the heading whatever way the phone
 * is held (portrait, landscape, tilted). When the camera points almost
 * straight down or up that heading means nothing, so the direction of the
 * photo's top edge is used instead, as a map app does.
 *
 * Values are magnetic headings in degrees, 0..360. [toTrueNorth] applies the
 * local declination once a fix is known.
 */
class CompassHeading(context: Context) {
    private val sensors = context.applicationContext.getSystemService(SensorManager::class.java)

    // Rotation vector fuses gyro, accelerometer and magnetometer. The
    // geomagnetic one has no gyro (cheaper phones) but still points north.
    private fun pickSensor(): Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: sensors?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)

    /** False on phones without a compass: they have no direction to show. */
    val available: Boolean get() = pickSensor() != null

    /**
     * Magnetic headings, smoothed, emitted when they change by a degree or more.
     * [rotation] is how the photo is held (Surface.ROTATION_*); [expectedField] the
     * strength of the Earth's field here in microtesla, or null while the place is unknown.
     */
    fun headings(front: Boolean, rotation: Int, expectedField: () -> Float?): Flow<Heading> {
        val sm = sensors ?: return emptyFlow()
        val sensor = pickSensor() ?: return emptyFlow()
        val magnet = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        return callbackFlow {
            val r = FloatArray(9)
            var sinAvg = 0.0
            var cosAvg = 0.0
            var started = false
            var last: Heading? = null
            val quality = CompassQuality()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                        val (x, y, z) = event.values
                        quality.add(sqrt(x * x + y * y + z * z), event.accuracy, expectedField(), event.timestamp / 1_000_000L)
                        return
                    }
                    SensorManager.getRotationMatrixFromVector(r, event.values)
                    val raw = cameraAzimuthDegrees(r, front, rotation) ?: return
                    val rad = Math.toRadians(raw.toDouble())
                    // Average on the circle, so 359° and 1° give 0°, not 180°.
                    if (!started) { sinAvg = sin(rad); cosAvg = cos(rad); started = true }
                    else { sinAvg += SMOOTHING * (sin(rad) - sinAvg); cosAvg += SMOOTHING * (cos(rad) - cosAvg) }
                    val smooth = normalize(Math.toDegrees(atan2(sinAvg, cosAvg)).toFloat())
                    val sent = last
                    if (sent == null || sent.weak != quality.weak || angleDiff(smooth, sent.degrees) >= 1f) {
                        last = Heading(smooth, quality.weak).also { trySend(it) }
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            if (!sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) close()
            magnet?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
            awaitClose { sm.unregisterListener(listener) }
        }
    }

    companion object {
        private const val SMOOTHING = 0.2

        /**
         * Heading of the camera from a rotation matrix (device to world;
         * world X = east, Y = north, Z = up). Null if the matrix is degenerate.
         */
        internal fun cameraAzimuthDegrees(r: FloatArray, front: Boolean = false, rotation: Int = Surface.ROTATION_0): Float? {
            // Device Z (column 2) in world coordinates: out of the screen, so the back camera looks along its negative.
            val out = if (front) 1f else -1f
            var east = out * r[2]
            var north = out * r[5]
            if (hypot(east, north) < FLAT_LIMIT) {
                // Straight down, the photo's top edge points ahead; straight up, it points behind.
                val sign = if (out * r[8] > 0f) -1f else 1f
                val (column, side) = when (rotation) {
                    Surface.ROTATION_90 -> 0 to -sign
                    Surface.ROTATION_180 -> 1 to -sign
                    Surface.ROTATION_270 -> 0 to sign
                    else -> 1 to sign
                }
                east = side * r[column]
                north = side * r[column + 3]
            }
            if (hypot(east, north) < 1e-3f) return null
            return normalize(Math.toDegrees(atan2(east.toDouble(), north.toDouble())).toFloat())
        }

        /** Below this horizontal share the camera faces the ground or the sky (about 25° from vertical). */
        private const val FLAT_LIMIT = 0.42f

        /** Magnetic to true north at [fix]. */
        fun toTrueNorth(magneticDegrees: Float, fix: LocationFix): Float =
            normalize(magneticDegrees + earthField(fix).declination)

        /** Strength of the Earth's magnetic field at [fix], in microtesla. */
        fun fieldStrength(fix: LocationFix): Float = earthField(fix).fieldStrength / 1000f

        private fun earthField(fix: LocationFix) = GeomagneticField(
            fix.latitude.toFloat(),
            fix.longitude.toFloat(),
            (fix.altitudeMeters ?: 0.0).toFloat(),
            fix.timestampEpochMs
        )

        internal fun normalize(deg: Float): Float = ((deg % 360f) + 360f) % 360f

        internal fun angleDiff(a: Float, b: Float): Float {
            val d = abs(a - b) % 360f
            return if (d > 180f) 360f - d else d
        }
    }
}

/** Where the camera points, magnetic. [weak]: metal, a magnet or a missing calibration disturbs the compass. */
data class Heading(val degrees: Float, val weak: Boolean)

/**
 * Tells a disturbed compass from a good one: the sensor says so itself, or the field it
 * measures is not the Earth's. A change counts only after [HOLD_MS], so walking past a car
 * does not switch it.
 */
internal class CompassQuality {
    var weak = false
        private set
    private var changedAt: Long? = null

    fun add(microtesla: Float, accuracy: Int, expected: Float?, timeMs: Long) {
        val ok = expected?.let { it * (1 - TOLERANCE)..it * (1 + TOLERANCE) } ?: ANYWHERE_ON_EARTH
        val now = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW || microtesla !in ok
        if (now == weak) { changedAt = null; return }
        val since = changedAt ?: timeMs.also { changedAt = it }
        if (timeMs - since >= HOLD_MS) { weak = now; changedAt = null }
    }

    private companion object {
        const val HOLD_MS = 2_000L
        const val TOLERANCE = 0.35f
        val ANYWHERE_ON_EARTH = 20f..70f
    }
}

/** "245° SW": whole degrees, 0 to 359, and the nearest of the eight compass points. */
fun formatBearing(degrees: Float): String {
    val whole = Math.floorMod(Math.round(degrees), 360)
    val points = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    return "$whole° ${points[Math.floorMod(Math.round(whole / 45f), 8)]}"
}
