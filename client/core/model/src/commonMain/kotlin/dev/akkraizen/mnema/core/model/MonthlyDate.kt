package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.CalendarDate
import kotlinx.serialization.Serializable

@Serializable
data class MonthlyDate(val day: Int) {
    init {
        require(day in 1..MAX_DAY) { "A day of the month is between 1 and 31" }
    }

    fun inMonth(year: Int, month: Int): CalendarDate {
        val first = CalendarDate(year, month, 1)
        val lastDay = first.plusMonths(1).plusDays(-1).day
        return CalendarDate(year, month, minOf(day, lastDay))
    }

    fun nextOnOrAfter(date: CalendarDate): CalendarDate {
        val thisMonth = inMonth(date.year, date.month)
        if (date.daysUntil(thisMonth) >= 0) return thisMonth
        val next = CalendarDate(date.year, date.month, 1).plusMonths(1)
        return inMonth(next.year, next.month)
    }

    fun formatDay(): String = day.toString()

    companion object {
        private const val MAX_DAY = 31
        private val DAY = Regex("(\\d{1,2})\\.?")

        fun parseDay(text: String): MonthlyDate? {
            val match = DAY.matchEntire(text.trim()) ?: return null
            return runCatching { MonthlyDate(match.groupValues[1].toInt()) }.getOrNull()
        }
    }
}
