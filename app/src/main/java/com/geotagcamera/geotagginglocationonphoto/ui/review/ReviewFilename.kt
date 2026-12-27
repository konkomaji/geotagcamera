package com.geotagcamera.geotagginglocationonphoto.ui.review

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds the human-quotable capture filename shown on the review screen and
 * used as the MediaStore display name, e.g. `IMG_20260731_014052_Champadanga.jpg`.
 * Address-derived so field staff can read it aloud on site (design section 04).
 * Seconds are included so two shots in the same minute never share a name.
 * Pure; no Android dependency.
 */
object ReviewFilename {
    /** "IMG_20261227_222412_Champadanga_Bridge14.jpg": when, where, the project, and what kind of copy it is. */
    fun generate(place: String?, epochMs: Long, project: String? = null, suffix: String? = null): String {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(epochMs))
        return listOfNotNull("IMG", ts, slug(place?.substringBefore(",")), slug(project), suffix).joinToString("_") + ".jpg"
    }

    private fun slug(text: String?): String? = text?.filter { it.isLetterOrDigit() }?.take(MAX_PART_CHARS)?.ifEmpty { null }

    private const val MAX_PART_CHARS = 30

    /** "3.2 MB" / "812 KB" — for the size caption under the filename. */
    fun formatSize(bytes: Long): String = when {
        bytes >= 1_000_000 -> "%.1f MB".format(Locale.US, bytes / 1_000_000.0)
        bytes >= 1_000 -> "%d KB".format(Locale.US, bytes / 1_000)
        else -> "$bytes B"
    }
}
