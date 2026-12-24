package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import com.geotagcamera.geotagginglocationonphoto.data.PhotoQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GalleryQueryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 16)
    private fun ms(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun noFilter_readsEverythingNewestFirst() {
        assertEquals("SELECT * FROM photos ORDER BY capturedAtEpochMs DESC" to emptyList<Any>(), PhotoQuery().sqlAndArgs())
    }

    @Test
    fun everyWordIsMatched_andWildcardsAreLiteral() {
        val (sql, args) = PhotoQuery(projectId = 7, text = "  50%  pole_1 ").sqlAndArgs()
        assertEquals(listOf<Any>(7L, "%50\\%%", "%pole\\_1%"), args)
        assertEquals(args.size, sql.count { it == '?' })
    }

    @Test
    fun customDates_includeTheWholeLastDay() {
        val span = DateSpan(today.minusDays(3), today)
        assertEquals(ms(span.first) to ms(today.plusDays(1)), DatePreset.CUSTOM.range(span, today, zone))
        assertEquals(ms(today.minusDays(6)) to null, DatePreset.WEEK.range(null, today, zone))
    }

    @Test
    fun dateChoice_survivesSaving_andBadValuesMeanAnyDate() {
        val choice = DateChoice(DatePreset.CUSTOM, DateSpan(today.minusDays(1), today))
        assertEquals(choice, DateChoice.fromSaved(choice.toSaved()))
        assertEquals(DateChoice(), DateChoice.fromSaved("nonsense"))
        assertTrue(DateChoice.fromSaved(null).preset == DatePreset.ANY)
    }
}
