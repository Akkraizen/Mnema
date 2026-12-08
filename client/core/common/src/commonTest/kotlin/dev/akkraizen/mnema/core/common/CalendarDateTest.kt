package dev.akkraizen.mnema.core.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CalendarDateTest {
    @Test
    fun `known dates map to known epoch millis`() {
        assertEquals(0L, CalendarDate(1970, 1, 1).toEpochMillisUtc())
        assertEquals(951_782_400_000L, CalendarDate(2000, 2, 29).toEpochMillisUtc())
        assertEquals(-86_400_000L, CalendarDate(1969, 12, 31).toEpochMillisUtc())
        assertEquals(CalendarDate(2033, 5, 18), CalendarDate.fromEpochMillisUtc(2_000_000_000_000L))
    }

    @Test
    fun `every day of several years round trips`() {
        var millis = CalendarDate(1999, 1, 1).toEpochMillisUtc()
        repeat(3 * 366 + 400) {
            val date = CalendarDate.fromEpochMillisUtc(millis)
            assertEquals(millis, date.toEpochMillisUtc())
            millis += 86_400_000L
        }
    }

    @Test
    fun `day month year text parses and formats`() {
        assertEquals(CalendarDate(2026, 3, 7), CalendarDate.parseDayMonthYear(" 7.3.2026 "))
        assertEquals("07.03.2026", CalendarDate(2026, 3, 7).formatDayMonthYear())
        assertNull(CalendarDate.parseDayMonthYear("31.02.2026"))
        assertNull(CalendarDate.parseDayMonthYear("2026-03-07"))
    }

    @Test
    fun `days and months are added across month and year ends`() {
        assertEquals(CalendarDate(2027, 1, 30), CalendarDate(2026, 12, 31).plusDays(30))
        assertEquals(CalendarDate(2026, 2, 28), CalendarDate(2026, 1, 31).plusMonths(1))
        assertEquals(CalendarDate(2028, 2, 29), CalendarDate(2027, 2, 28).plusMonths(12).plusDays(1))
        assertEquals(CalendarDate(2025, 11, 30), CalendarDate(2026, 1, 30).plusMonths(-2))
        assertEquals(365L, CalendarDate(2026, 1, 1).daysUntil(CalendarDate(2027, 1, 1)))
        assertEquals(-1L, CalendarDate(2026, 1, 1).daysUntil(CalendarDate(2025, 12, 31)))
    }
}
