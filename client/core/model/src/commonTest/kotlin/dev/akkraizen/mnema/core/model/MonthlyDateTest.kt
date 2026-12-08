package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.CalendarDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MonthlyDateTest {
    @Test
    fun `the next occurrence is this month until the day passes`() {
        val date = MonthlyDate(15)
        assertEquals(CalendarDate(2026, 11, 15), date.nextOnOrAfter(CalendarDate(2026, 11, 2)))
        assertEquals(CalendarDate(2026, 11, 15), date.nextOnOrAfter(CalendarDate(2026, 11, 15)))
        assertEquals(CalendarDate(2026, 12, 15), date.nextOnOrAfter(CalendarDate(2026, 11, 16)))
        assertEquals(CalendarDate(2027, 1, 15), date.nextOnOrAfter(CalendarDate(2026, 12, 20)))
    }

    @Test
    fun `a day missing from a month falls on its last day`() {
        val date = MonthlyDate(31)
        assertEquals(CalendarDate(2027, 2, 28), date.nextOnOrAfter(CalendarDate(2027, 2, 1)))
        assertEquals(CalendarDate(2028, 2, 29), date.nextOnOrAfter(CalendarDate(2028, 2, 10)))
        assertEquals(CalendarDate(2026, 4, 30), date.nextOnOrAfter(CalendarDate(2026, 4, 1)))
        assertEquals(CalendarDate(2026, 5, 31), date.nextOnOrAfter(CalendarDate(2026, 5, 1)))
    }

    @Test
    fun `a bare day parses and formats`() {
        assertEquals(MonthlyDate(5), MonthlyDate.parseDay(" 5 "))
        assertEquals(MonthlyDate(31), MonthlyDate.parseDay("31."))
        assertEquals("5", MonthlyDate(5).formatDay())
        assertNull(MonthlyDate.parseDay("0"))
        assertNull(MonthlyDate.parseDay("32"))
        assertNull(MonthlyDate.parseDay("15.03"))
        assertFailsWith<IllegalArgumentException> { MonthlyDate(40) }
    }

    @Test
    fun `a term holds only one kind of date`() {
        assertFailsWith<IllegalArgumentException> { License("Both", yearly = YearlyDate(3, 15), monthly = MonthlyDate(15)) }
        assertFailsWith<IllegalArgumentException> { Server("Both", paidUntilMillis = 0, monthly = MonthlyDate(15)) }
        assertFailsWith<IllegalArgumentException> { PhoneNumber("Forever", "+10000000001", noExpiry = true, monthly = MonthlyDate(15)) }
    }

    @Test
    fun `a monthly date survives encoding`() {
        val item = Item(ItemId.parse("00112233-4455-6677-8899-000000000001"), Server("VPS", monthly = MonthlyDate(7)), 1, 2)
        assertEquals(MonthlyDate(7), (ItemCodec.decode(item.id, ItemCodec.encode(item)).payload as Server).monthly)
    }
}
