package com.geotagcamera.geotagginglocationonphoto.stamp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class StampDateTimePatternTest {
    // 2026-10-14 21:36:53 UTC
    private val t = 1_792_013_813_000L

    private fun format(locale: Locale): String =
        SimpleDateFormat(stampDateTimePattern(locale), locale)
            .apply { timeZone = TimeZone.getTimeZone("Europe/Vienna") }
            .format(t)

    @Test fun germanUsesDotsAnd24Hours() {
        val s = format(Locale.GERMANY)
        assertTrue(s, s.startsWith("Mittwoch, 14.10.2026"))
        assertTrue(s, s.contains("23:36"))
        assertFalse(s, s.contains("PM"))
    }

    @Test fun usUsesMonthFirstAnd12Hours() {
        val s = format(Locale.US)
        assertTrue(s, s.startsWith("Wednesday, 10/14/2026"))
        assertTrue(s, s.contains("11:36"))
    }

    @Test fun yearIsAlwaysFourDigits() {
        for (l in listOf(Locale.US, Locale.UK, Locale.GERMANY, Locale.FRANCE, Locale.JAPAN, Locale("hi", "IN"), Locale("en", "IN"))) {
            assertTrue("$l: ${format(l)}", format(l).contains("2026"))
        }
    }

    /** Taiwan and Hong Kong patterns can hold "B" (in the morning), which SimpleDateFormat refuses: every photo would fail. */
    @Test fun everyLocaleGivesAUsablePattern() {
        for (l in Locale.getAvailableLocales()) for (o in StampDateFormat.entries) SimpleDateFormat(stampDateTimePattern(l, o), l).format(t)
    }

    @Test fun weekdayComesFirst() {
        assertEquals("EEEE, ", stampDateTimePattern(Locale.US).take(6))
    }

    private fun format(locale: Locale, order: StampDateFormat): String =
        SimpleDateFormat(stampDateTimePattern(locale, order), locale)
            .apply { timeZone = TimeZone.getTimeZone("Europe/Vienna") }
            .format(t)

    @Test fun dayFirstOverridesUsLocaleButKeeps12Hours() {
        val s = format(Locale.US, StampDateFormat.DMY)
        assertTrue(s, s.startsWith("Wednesday, 14/10/2026, "))
        assertTrue(s, s.contains("11:36"))
    }

    @Test fun monthFirstAndIsoOrders() {
        assertTrue(format(Locale.UK, StampDateFormat.MDY).startsWith("Wednesday, 10/14/2026, "))
        assertTrue(format(Locale.GERMANY, StampDateFormat.YMD).startsWith("Mittwoch, 2026-10-14, 23:36"))
    }

    @Test fun secondsFollowTheMinutesInEveryLanguage() {
        for (l in Locale.getAvailableLocales()) for (o in StampDateFormat.entries) {
            val pattern = stampDateTimePattern(l, o, seconds = true)
            assertEquals("$l $pattern", 1, Regex("m[:.]ss").findAll(pattern).count())
            SimpleDateFormat(pattern, l).format(t)
        }
        assertTrue(stampDateTimePattern(Locale.GERMANY, seconds = true).endsWith("HH:mm:ss"))
    }

    @Test fun phoneOrderIsTheDefault() {
        assertEquals(stampDateTimePattern(Locale.US), stampDateTimePattern(Locale.US, StampDateFormat.PHONE))
    }
}
