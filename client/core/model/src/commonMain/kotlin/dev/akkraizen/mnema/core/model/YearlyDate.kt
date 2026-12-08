package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.CalendarDate
import kotlinx.serialization.Serializable

@Serializable
data class YearlyDate(val month: Int, val day: Int) {
    init {
        require(month in 1..12) { "A month is between 1 and 12" }
        require(day in 1..maxDay(month)) { "The day is outside the month" }
    }

    fun inYear(year: Int): CalendarDate {
        val leapDayInCommonYear = month == FEBRUARY && day == LEAP_DAY && runCatching { CalendarDate(year, FEBRUARY, LEAP_DAY) }.isFailure
        return CalendarDate(year, month, if (leapDayInCommonYear) LEAP_DAY - 1 else day)
    }

    fun nextOnOrAfter(date: CalendarDate): CalendarDate {
        val thisYear = inYear(date.year)
        return if (date.daysUntil(thisYear) >= 0) thisYear else inYear(date.year + 1)
    }

    fun formatDayMonth(): String = "${day.toString().padStart(2, '0')}.${month.toString().padStart(2, '0')}"

    companion object {
        private const val FEBRUARY = 2
        private const val LEAP_DAY = 29
        private val DAY_MONTH = Regex("(\\d{1,2})\\.(\\d{1,2})\\.?")

        fun parseDayMonth(text: String): YearlyDate? {
            val match = DAY_MONTH.matchEntire(text.trim()) ?: return null
            val (day, month) = match.destructured
            return runCatching { YearlyDate(month.toInt(), day.toInt()) }.getOrNull()
        }

        private fun maxDay(month: Int): Int = when (month) {
            FEBRUARY -> LEAP_DAY
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}
