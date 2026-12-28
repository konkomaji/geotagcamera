package com.geotagcamera.geotagginglocationonphoto.exif

import java.io.File

/**
 * Adds metadata to a JPEG in memory, so a photo is written to the gallery once.
 * EXIF tools can only rewrite a file: they get the small part before the image
 * data, and the untouched image data is put back behind the result.
 */
object JpegSplice {

    /** [jpeg] with whatever [write] adds to the metadata of [work], a scratch file that is deleted afterwards. */
    fun withMetadata(jpeg: ByteArray, work: File, write: (File) -> Unit): ByteArray {
        val scan = scanStart(jpeg)
        if (scan < 0) throw java.io.IOException("not a complete JPEG")
        try {
            work.writeBytes(jpeg.copyOf(scan) + EOI)
            write(work)
            val head = work.readBytes()
            val out = ByteArray(head.size - EOI.size + jpeg.size - scan)
            head.copyInto(out, 0, 0, head.size - EOI.size)
            jpeg.copyInto(out, head.size - EOI.size, scan)
            return out
        } finally {
            work.delete()
        }
    }

    /** Index of the start-of-scan marker, where the image data begins; -1 if there is none. */
    internal fun scanStart(jpeg: ByteArray): Int {
        fun u(i: Int) = jpeg[i].toInt() and 0xFF
        if (jpeg.size < 4 || u(0) != 0xFF || u(1) != 0xD8) return -1
        var i = 2
        while (i + 3 < jpeg.size && u(i) == 0xFF) {
            if (u(i + 1) == 0xDA) return i
            i += 2 + ((u(i + 2) shl 8) or u(i + 3))
        }
        return -1
    }

    private val EOI = byteArrayOf(0xFF.toByte(), 0xD9.toByte())
}
