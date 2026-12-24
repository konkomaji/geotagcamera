package com.geotagcamera.geotagginglocationonphoto.data

import androidx.sqlite.db.SimpleSQLiteQuery

/**
 * The gallery's filters as one SQL query, so the database picks the photos
 * instead of the app reading every row and filtering on the main thread.
 * Every word of [text] must appear somewhere in the photo's place, address,
 * notes, organisation or project name.
 */
data class PhotoQuery(
    val projectId: Long? = null,
    val unfiledOnly: Boolean = false,
    val text: String = "",
    val fromMs: Long? = null,
    /** Exclusive. */
    val untilMs: Long? = null
) {
    internal fun sqlAndArgs(): Pair<String, List<Any>> {
        val where = mutableListOf<String>()
        val args = mutableListOf<Any>()
        if (unfiledOnly) where += "projectId IS NULL"
        projectId?.let { where += "projectId = ?"; args += it }
        fromMs?.let { where += "capturedAtEpochMs >= ?"; args += it }
        untilMs?.let { where += "capturedAtEpochMs < ?"; args += it }
        // shortcut: LIKE ignores case for A-Z only, add a folded search column if users of other alphabets miss results.
        text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(MAX_WORDS).forEach { word ->
            where += "($SEARCHED) LIKE ? ESCAPE '\\'"
            args += "%" + word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        }
        val sql = "SELECT * FROM photos" +
            (if (where.isEmpty()) "" else where.joinToString(" AND ", prefix = " WHERE ")) +
            " ORDER BY capturedAtEpochMs DESC"
        return sql to args
    }

    fun toSql(): SimpleSQLiteQuery = sqlAndArgs().let { (sql, args) -> SimpleSQLiteQuery(sql, args.toTypedArray()) }

    private companion object {
        const val MAX_WORDS = 8
        const val SEARCHED = "ifnull(placeName,'') || ' ' || ifnull(address,'') || ' ' || ifnull(note,'') || ' ' || " +
            "ifnull(laterNote,'') || ' ' || ifnull(orgLabel,'') || ' ' || " +
            "ifnull((SELECT name FROM projects WHERE projects.id = photos.projectId),'')"
    }
}
