package com.geotagcamera.geotagginglocationonphoto.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlin.math.roundToInt

/** Decodes mutable (so the stamp draws in place) and applies the EXIF orientation. */
fun loadUprightBitmap(file: File, sampleSize: Int = 1): Bitmap? {
    val orientation = ExifInterface(file.absolutePath)
        .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    val opts = BitmapFactory.Options().apply {
        inMutable = true
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inSampleSize = sampleSize
    }
    val bitmap = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
    }
    return bitmap.redraw(Rect(0, 0, bitmap.width, bitmap.height), matrix)
}

/**
 * The camera's own JPEG as the person framed it: cropped to [crop] (in the file's pixels), turned
 * by [rotationDegrees] and, for the front camera, mirrored. One decode and one pixel-exact draw,
 * so nothing is compressed on the way.
 */
fun loadFramedBitmap(file: File, crop: Rect, rotationDegrees: Int, mirror: Boolean, sampleSize: Int = 1): Bitmap? {
    val opts = BitmapFactory.Options().apply {
        inMutable = true
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inSampleSize = sampleSize
    }
    val bitmap = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
    val whole = Rect(0, 0, bitmap.width, bitmap.height)
    val part = Rect(crop.left / sampleSize, crop.top / sampleSize, crop.right / sampleSize, crop.bottom / sampleSize)
    if (!part.intersect(whole)) part.set(whole)
    val matrix = Matrix()
    if (rotationDegrees != 0) matrix.postRotate(rotationDegrees.toFloat())
    if (mirror) matrix.postScale(-1f, 1f)
    return bitmap.redraw(part, matrix)
}

private fun Bitmap.redraw(part: Rect, matrix: Matrix): Bitmap {
    val bitmap = this
    if (matrix.isIdentity && part.width() == width && part.height() == height) return bitmap

    // Rotate into a new MUTABLE bitmap (Bitmap.createBitmap(src, matrix)
    // returns an immutable one, which would force a third full-size copy
    // when the stamp is drawn).
    val bounds = RectF(part)
    matrix.mapRect(bounds)
    matrix.postTranslate(-bounds.left, -bounds.top)
    val out = Bitmap.createBitmap(bounds.width().roundToInt(), bounds.height().roundToInt(), Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(bitmap, matrix, null)
    bitmap.recycle()
    return out
}
