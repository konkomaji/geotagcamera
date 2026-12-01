package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore

/** What a cheap look at a photo's file says, without reading its bytes. */
sealed interface FileProbe {
    /** Definitely gone: deleted from the system gallery or another app. */
    data object Missing : FileProbe
    /** Present. [lastModified] is -1 when the provider doesn't report it. */
    data class Present(val size: Long, val lastModified: Long) : FileProbe
    /** Couldn't tell (no storage permission on Android 8/9, a busy provider). Treat as present. */
    data object Unknown : FileProbe
}

object PhotoFileProbe {
    /**
     * Missing only on FileNotFoundException or a null descriptor. Any other
     * error keeps the photo: deleting its index row, with its hash and
     * signature, on a transient error would be unrecoverable. Blocking I/O.
     */
    fun probe(context: Context, uri: Uri): FileProbe {
        val size = try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: return FileProbe.Missing
        } catch (e: java.io.FileNotFoundException) {
            return FileProbe.Missing
        } catch (e: Exception) {
            return FileProbe.Unknown
        }
        return FileProbe.Present(size, lastModified(context, uri))
    }

    private fun lastModified(context: Context, uri: Uri): Long {
        if (uri.scheme == ContentResolver.SCHEME_FILE) return uri.path?.let { java.io.File(it).lastModified() } ?: -1
        // Media store rows report seconds, documents milliseconds; either works as a fingerprint.
        for (column in arrayOf(MediaStore.MediaColumns.DATE_MODIFIED, DocumentsContract.Document.COLUMN_LAST_MODIFIED)) {
            val value = runCatching {
                context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
                }
            }.getOrNull()
            if (value != null) return value
        }
        return -1
    }
}
