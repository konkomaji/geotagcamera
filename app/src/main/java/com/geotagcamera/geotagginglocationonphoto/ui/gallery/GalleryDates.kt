package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.i18n.trKey
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The gallery's date filter. [label] is shown through tr(). */
enum class DatePreset(val label: String) {
    ANY(trKey("Any date")), TODAY(trKey("Today")), WEEK(trKey("Last 7 days")), MONTH(trKey("Last 30 days")), CUSTOM(trKey("Choose dates"))
}

/** First and last day for [DatePreset.CUSTOM], both included. */
data class DateSpan(val first: LocalDate, val last: LocalDate)

/** A date filter as chosen; [span] is set for [DatePreset.CUSTOM] only. Saved as "WEEK" or "CUSTOM:first:last". */
data class DateChoice(val preset: DatePreset = DatePreset.ANY, val span: DateSpan? = null) {
    fun toSaved(): String = if (span == null) preset.name else "${preset.name}:${span.first}:${span.last}"

    companion object {
        fun fromSaved(saved: String?): DateChoice = runCatching {
            val parts = saved.orEmpty().split(":")
            DateChoice(DatePreset.valueOf(parts[0]), if (parts.size == 3) DateSpan(LocalDate.parse(parts[1]), LocalDate.parse(parts[2])) else null)
        }.getOrDefault(DateChoice())
    }
}

/** The preset as a half-open range of capture times; null ends are open. */
internal fun DatePreset.range(span: DateSpan?, today: LocalDate, zone: ZoneId): Pair<Long?, Long?> {
    fun start(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
    return when (this) {
        DatePreset.ANY -> null to null
        DatePreset.TODAY -> start(today) to null
        DatePreset.WEEK -> start(today.minusDays(6)) to null
        DatePreset.MONTH -> start(today.minusDays(29)) to null
        DatePreset.CUSTOM -> span?.let { start(it.first) to start(it.last.plusDays(1)) } ?: (null to null)
    }
}

/** What the gallery shows: the photos in order, and the same photos by day for the grid. */
data class ShownPhotos(val photos: List<PhotoEntity>, val days: List<Pair<LocalDate, List<PhotoEntity>>>) {
    companion object {
        /** [newest] comes from the database, newest first. */
        fun of(newest: List<PhotoEntity>, newestFirst: Boolean, zone: ZoneId = ZoneId.systemDefault()): ShownPhotos {
            val ordered = if (newestFirst) newest else newest.asReversed()
            return ShownPhotos(ordered, ordered.groupBy { Instant.ofEpochMilli(it.capturedAtEpochMs).atZone(zone).toLocalDate() }.toList())
        }
    }
}
