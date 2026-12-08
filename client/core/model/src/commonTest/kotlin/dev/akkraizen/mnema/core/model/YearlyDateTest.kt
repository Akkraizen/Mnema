package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.CalendarDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class YearlyDateTest {
    @Test
    fun `the next occurrence is this year until the day passes`() {
        val date = YearlyDate(3, 15)
        assertEquals(CalendarDate(2027, 3, 15), date.nextOnOrAfter(CalendarDate(2026, 11, 28)))
        assertEquals(CalendarDate(2027, 3, 15), date.nextOnOrAfter(CalendarDate(2027, 3, 15)))
        assertEquals(CalendarDate(2028, 3, 15), date.nextOnOrAfter(CalendarDate(2027, 3, 16)))
    }

    @Test
    fun `february 29 falls back to february 28 in common years`() {
        val leapDay = YearlyDate(2, 29)
        assertEquals(CalendarDate(2027, 2, 28), leapDay.nextOnOrAfter(CalendarDate(2027, 1, 1)))
        assertEquals(CalendarDate(2028, 2, 29), leapDay.nextOnOrAfter(CalendarDate(2027, 3, 1)))
    }

    @Test
    fun `day and month text parses and formats`() {
        assertEquals(YearlyDate(3, 5), YearlyDate.parseDayMonth(" 5.3 "))
        assertEquals(YearlyDate(12, 31), YearlyDate.parseDayMonth("31.12."))
        assertEquals("05.03", YearlyDate(3, 5).formatDayMonth())
        assertNull(YearlyDate.parseDayMonth("31.04"))
        assertNull(YearlyDate.parseDayMonth("15.03.2027"))
    }
}
