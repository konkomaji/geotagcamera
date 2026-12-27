package com.geotagcamera.geotagginglocationonphoto.export

import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.geotagcamera.geotagginglocationonphoto.R
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.security.OriginalBytes
import com.geotagcamera.geotagginglocationonphoto.ui.review.ReviewFilename
import com.geotagcamera.geotagginglocationonphoto.util.loadUprightBitmap
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date

/**
 * A copy of a photo with its later note printed in a strip below it, for
 * sharing. The signed original is only read. The copy is a new JPEG without
 * metadata, so it carries no proof and Verify reports it as having none.
 */
object NoteCopy {

    /** Call off the main thread. Throws when the photo can't be read or there is no memory for it. */
    fun create(context: Context, photo: PhotoEntity): File {
        val note = requireNotNull(photo.laterNote)
        val bytes = OriginalBytes.read(context, Uri.parse(photo.filePath)) ?: throw IOException("Photo not readable")
        val file = ExportFiles.newFile(context, ReviewFilename.generate(photo.placeName, photo.capturedAtEpochMs, suffix = "with_note").removeSuffix(".jpg"), "jpg")
        val source = File.createTempFile("note_copy", ".jpg", context.cacheDir)
        try {
            source.writeBytes(bytes)
            val image = try {
                render(context, source, 1, note, photo.laterNoteAtEpochMs)
            } catch (e: OutOfMemoryError) {
                render(context, source, 2, note, photo.laterNoteAtEpochMs)
            }
            try {
                file.outputStream().use { if (!image.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("Copy not written") }
            } finally {
                image.recycle()
            }
        } finally {
            source.delete()
        }
        return file
    }

    private fun render(context: Context, source: File, sampleSize: Int, note: String, addedAt: Long?): Bitmap {
        val photo = loadUprightBitmap(source, sampleSize) ?: throw IOException("Photo not decodable")
        try {
            // Sized by the shorter side, like the stamp, so a landscape photo doesn't get huge text.
            val unit = minOf(photo.width, photo.height) / 100f
            val pad = 4f * unit
            val width = (photo.width - 2 * pad).toInt().coerceAtLeast(1)
            val added = addedAt?.let { " · " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(it)) }.orEmpty()
            val lines = listOf(
                layout(tr("Added after capture") + added, paint(context, R.font.poppins_semibold, 2.4f * unit, MUTED), width),
                layout(note, paint(context, R.font.poppins_regular, 3.4f * unit, INK), width),
                layout(tr("Copy of a GeoTag Camera photo. Only the original file can be verified."), paint(context, R.font.poppins_regular, 2f * unit, MUTED), width)
            )
            val gap = 1.2f * unit
            val strip = 2 * pad + lines.sumOf { it.height } + gap * (lines.size - 1)
            val out = Bitmap.createBitmap(photo.width, photo.height + strip.toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(photo, 0f, 0f, null)
            canvas.translate(pad, photo.height + pad)
            lines.forEach { it.draw(canvas); canvas.translate(0f, it.height + gap) }
            return out
        } finally {
            photo.recycle()
        }
    }

    private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

    private fun paint(context: Context, font: Int, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = runCatching { ResourcesCompat.getFont(context, font) }.getOrNull() ?: Typeface.DEFAULT
        textSize = size
        this.color = color
    }

    private val INK = Color.rgb(0x16, 0x18, 0x1A)
    private val MUTED = Color.rgb(0x5A, 0x5F, 0x65)
}
