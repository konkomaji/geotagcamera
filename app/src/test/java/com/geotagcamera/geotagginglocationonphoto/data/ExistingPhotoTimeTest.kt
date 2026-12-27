package com.geotagcamera.geotagginglocationonphoto.data

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExistingPhotoTimeTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private fun at(original: String?, offset: String? = null, gpsDate: String? = null, gpsTime: String? = null) =
        ExistingPhotoStamper.takenAtEpochMs(original, offset, gpsDate, gpsTime, india)?.let { Instant.ofEpochMilli(it).toString() }

    @Test fun cameraDateWithItsOwnZone() = assertEquals("2026-03-01T13:00:00Z", at("2026:03:01 10:00:00", "-03:00"))
    @Test fun cameraDateWithoutZoneIsPhoneTime() = assertEquals("2026-03-01T04:30:00Z", at("2026:03:01 10:00:00"))
    @Test fun brokenZoneIsPhoneTime() = assertEquals("2026-03-01T04:30:00Z", at("2026:03:01 10:00:00", "   "))
    @Test fun gpsClockWhenCameraDateIsMissing() = assertEquals("2026-03-01T10:00:00Z", at(null, null, "2026:03:01", "10:00:00"))
    @Test fun emptyCameraDateFallsBackToGps() = assertEquals("2026-03-01T10:00:00Z", at("0000:00:00 00:00:00", null, "2026:03:01", "10:00:00"))
    @Test fun noDateAtAll() = assertNull(at(null))

    @Test fun sourceIsTheAppFolderElseThePhone() {
        assertEquals("OpenCamera", ExistingPhotoStamper.sourceName("OpenCamera", "Nothing", "A001"))
        assertEquals("Nothing A001", ExistingPhotoStamper.sourceName("Camera", "Nothing", "A001"))
        assertEquals("Canon EOS R6", ExistingPhotoStamper.sourceName("100CANON", "Canon", "Canon EOS R6"))
        assertNull(ExistingPhotoStamper.sourceName("Download", null, " "))
    }

    @Test fun zeroZeroMeansNoLocation() {
        assertFalse(ExistingPhotoStamper.isRealPlace(0.0, 0.0))
        assertFalse(ExistingPhotoStamper.isRealPlace(91.0, 10.0))
        assertTrue(ExistingPhotoStamper.isRealPlace(0.0, 32.5))
    }
}
