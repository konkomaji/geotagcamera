package com.geotagcamera.geotagginglocationonphoto.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Where exports are written and how they are handed to other apps. */
object ExportFiles {

    /** A fresh file in cache/exports. Old exports are cleared first: they are copies, never the only record. */
    fun newFile(context: Context, baseName: String, extension: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }?.forEach { it.delete() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return File(dir, "${safeName(baseName)}_$stamp.$extension")
    }

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.exports", file)

    fun share(context: Context, file: File, mimeType: String, title: String) {
        val uri = uriFor(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            // The chooser previews the file: it needs the grant too, which travels with ClipData.
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** File-system-safe, keeps letters in any script (Bengali, Hindi project names). */
    fun safeName(name: String): String =
        name.trim().replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_').take(MAX_NAME_CHARS).ifEmpty { "geotag" }

    /**
     * What an export is, in its name: "Bridge_14_photo-report_2026-03-01_to_2026-12-27_5-photos".
     * [newFile] adds when it was made. English words, so names sort and read the same everywhere.
     */
    fun describe(scope: String, kind: String, capturedAtEpochMs: List<Long>): String {
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val days = capturedAtEpochMs.takeIf { it.isNotEmpty() }?.let { listOf(day.format(Date(it.min())), day.format(Date(it.max()))).distinct() }.orEmpty()
        val count = capturedAtEpochMs.size.let { if (it == 1) "1-photo" else "$it-photos" }
        return listOf(safeName(scope).take(MAX_SCOPE_CHARS).trimEnd('_'), kind, days.joinToString("_to_"), count).filter { it.isNotEmpty() }.joinToString("_")
    }

    private const val MAX_SCOPE_CHARS = 40
    /** Long enough for [describe]; even in a three-byte script it stays under the 255 bytes a file name may have. */
    private const val MAX_NAME_CHARS = 110
}
