package com.geotagcamera.geotagginglocationonphoto.exif

import androidx.exifinterface.media.ExifInterface
import com.geotagcamera.geotagginglocationonphoto.BuildConfig
import com.geotagcamera.geotagginglocationonphoto.location.LocationFix
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Embeds GPS + timing data into the JPEG's own EXIF tags, on top of the
 * visible stamp — so location survives even if a viewer strips or crops the
 * watermark, and GIS/photo tools that read EXIF pick it up automatically.
 */
object ExifWriter {

    /**
     * What the camera itself recorded (lens, exposure, maker), copied over
     * the stamped re-encode so photo tools still see real camera data.
     * Size, orientation, thumbnail and time tags are not copied: the app
     * writes its own, correct values for those.
     */
    private val CAMERA_TAGS = listOf(
        ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL,
        ExifInterface.TAG_LENS_MAKE, ExifInterface.TAG_LENS_MODEL, ExifInterface.TAG_LENS_SPECIFICATION,
        ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_APERTURE_VALUE, ExifInterface.TAG_MAX_APERTURE_VALUE,
        ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_SHUTTER_SPEED_VALUE,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_SENSITIVITY_TYPE,
        ExifInterface.TAG_EXPOSURE_BIAS_VALUE, ExifInterface.TAG_EXPOSURE_PROGRAM, ExifInterface.TAG_EXPOSURE_MODE,
        ExifInterface.TAG_METERING_MODE, ExifInterface.TAG_WHITE_BALANCE, ExifInterface.TAG_LIGHT_SOURCE,
        ExifInterface.TAG_FLASH, ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        ExifInterface.TAG_DIGITAL_ZOOM_RATIO, ExifInterface.TAG_SCENE_CAPTURE_TYPE, ExifInterface.TAG_SUBJECT_DISTANCE_RANGE,
        ExifInterface.TAG_BRIGHTNESS_VALUE, ExifInterface.TAG_COLOR_SPACE,
        ExifInterface.TAG_SUBJECT_DISTANCE, ExifInterface.TAG_SENSING_METHOD, ExifInterface.TAG_CUSTOM_RENDERED,
        ExifInterface.TAG_GAIN_CONTROL, ExifInterface.TAG_CONTRAST, ExifInterface.TAG_SATURATION, ExifInterface.TAG_SHARPNESS,
        ExifInterface.TAG_IMAGE_UNIQUE_ID
    )

    /** The camera's own tags from a freshly captured JPEG; empty if unreadable. */
    fun readCameraTags(file: File): Map<String, String> = runCatching {
        val exif = ExifInterface(file.absolutePath)
        CAMERA_TAGS.mapNotNull { tag -> exif.getAttribute(tag)?.takeIf { it.isNotBlank() }?.let { tag to it } }.toMap()
    }.getOrDefault(emptyMap())

    fun write(
        file: File,
        fix: LocationFix,
        capturedAtEpochMs: Long,
        userComment: String? = null,
        cameraTags: Map<String, String> = emptyMap()
    ) {
        val exif = ExifInterface(file.absolutePath)
        cameraTags.forEach { (tag, value) -> runCatching { exif.setAttribute(tag, value) } }

        exif.setLatLong(fix.latitude, fix.longitude)
        fix.altitudeMeters?.let { exif.setAltitude(it) }

        val dateTimeFormat = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
        exif.setAttribute(ExifInterface.TAG_DATETIME, dateTimeFormat.format(capturedAtEpochMs))
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateTimeFormat.format(capturedAtEpochMs))
        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, dateTimeFormat.format(capturedAtEpochMs))
        val millis = "%03d".format(Locale.US, capturedAtEpochMs % 1000)
        for (tag in listOf(ExifInterface.TAG_SUBSEC_TIME, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, ExifInterface.TAG_SUBSEC_TIME_DIGITIZED)) exif.setAttribute(tag, millis)

        val gpsDateFormat = SimpleDateFormat("yyyy:MM:dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val gpsTimeFormat = SimpleDateFormat("HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        exif.setAttribute(ExifInterface.TAG_GPS_DATESTAMP, gpsDateFormat.format(capturedAtEpochMs))
        exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, gpsTimeFormat.format(capturedAtEpochMs))

        // The pixels are already upright (the pipeline applies the camera's
        // rotation before stamping), so say so explicitly: 0 is not a valid value.
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        // Local time offset, so DateTimeOriginal isn't ambiguous across time zones.
        val offset = SimpleDateFormat("XXX", Locale.US).format(capturedAtEpochMs).replace("Z", "+00:00") // EXIF has no "Z" for UTC
        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME, offset)
        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offset)
        exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED, offset)
        // Horizontal accuracy, and the compass direction the camera faced (true north).
        fix.accuracyMeters?.takeIf { it.isFinite() && it >= 0f }?.let {
            exif.setAttribute(ExifInterface.TAG_GPS_H_POSITIONING_ERROR, "${(it * 100).toInt()}/100")
        }
        fix.bearingDegrees?.takeIf { it.isFinite() }?.let {
            exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION_REF, ExifInterface.GPS_DIRECTION_TRUE)
            exif.setAttribute(ExifInterface.TAG_GPS_IMG_DIRECTION, "${(it * 100).toInt()}/100")
        }
        exif.setAttribute(ExifInterface.TAG_SOFTWARE, "GeoTag Camera ${BuildConfig.VERSION_NAME}")

        userComment?.let { exif.setAttribute(ExifInterface.TAG_USER_COMMENT, it) }

        exif.saveAttributes()
    }
}
