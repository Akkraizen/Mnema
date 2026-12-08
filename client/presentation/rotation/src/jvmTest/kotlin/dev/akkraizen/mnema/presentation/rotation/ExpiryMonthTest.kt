package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.ExpiryEntry
import dev.akkraizen.mnema.core.rotation.ExpiryKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpiryMonthTest {
    private fun entry(suffix: Char, date: CalendarDate, daysLeft: Long) =
        ExpiryEntry(ItemId.parse("00000000-0000-4000-8000-00000000000$suffix"), "Item $suffix", ExpiryKind.SERVER, date, daysLeft)

    @Test
    fun `overdue entries come first and the rest are grouped by calendar month in order`() {
        val months = ExpiryMonth.of(
            listOf(
                entry('a', CalendarDate(2027, 2, 3), 59),
                entry('b', CalendarDate(2026, 12, 1), -5),
                entry('c', CalendarDate(2026, 12, 30), 24),
                entry('d', CalendarDate(2027, 2, 1), 57),
            ),
        )
        assertEquals(listOf(ExpiryMonth.OVERDUE_KEY, "2026-12", "2027-2"), months.map { it.key })
        assertTrue(months.first().overdue)
        assertEquals(listOf(57L, 59L), months.last().entries.map { it.daysLeft })
    }
}
