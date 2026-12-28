package com.geotagcamera.geotagginglocationonphoto.exif

import com.geotagcamera.geotagginglocationonphoto.TestJpeg
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class JpegSpliceTest {
    private val work = File.createTempFile("splice", ".jpg")

    @Test
    fun metadataIsAddedAndTheImageAndItsHashStayTheSame() {
        val jpeg = TestJpeg.minimal()
        val out = JpegSplice.withMetadata(jpeg, work) { XmpWriter.write(it, "{\"h\":\"ab\"}") }
        assertArrayEquals(XmpWriter.embed(jpeg, "{\"h\":\"ab\"}"), out)
        assertEquals(JpegCanonical.sha256Hex(jpeg), JpegCanonical.sha256Hex(out))
        assertFalse(work.exists())
    }

    @Test
    fun noMetadataLeavesThePhotoAsItIs() {
        val jpeg = TestJpeg.minimal()
        assertArrayEquals(jpeg, JpegSplice.withMetadata(jpeg, work) {})
    }

    @Test
    fun halfAJpegIsRefused() {
        assertThrows(java.io.IOException::class.java) { JpegSplice.withMetadata(TestJpeg.minimal().copyOf(12), work) {} }
    }
}
