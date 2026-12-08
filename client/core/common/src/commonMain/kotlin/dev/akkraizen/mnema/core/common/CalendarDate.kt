package dev.akkraizen.mnema.core.common

data class CalendarDate(val year: Int, val month: Int, val day: Int) {
    init {
        require(month in 1..12) { "Month must be between 1 and 12" }
        require(day in 1..daysInMonth(year, month)) { "Day is outside the month" }
    }

    fun toEpochMillisUtc(): Long = epochDay() * MILLIS_PER_DAY

    fun plusDays(days: Long): CalendarDate = fromEpochMillisUtc(toEpochMillisUtc() + days * MILLIS_PER_DAY)

    fun plusMonths(months: Int): CalendarDate {
        val index = year * 12L + (month - 1) + months
        val newYear = index.floorDiv(12L).toInt()
        val newMonth = index.mod(12L).toInt() + 1
        return CalendarDate(newYear, newMonth, minOf(day, daysInMonth(newYear, newMonth)))
    }

    fun daysUntil(other: CalendarDate): Long = (other.toEpochMillisUtc() - toEpochMillisUtc()) / MILLIS_PER_DAY

    fun formatDayMonthYear(): String =
        "${day.toString().padStart(2, '0')}.${month.toString().padStart(2, '0')}.${year.toString().padStart(4, '0')}"

    private fun epochDay(): Long {
        val shiftedYear = if (month <= 2) year - 1L else year.toLong()
        val era = shiftedYear.floorDiv(400L)
        val yearOfEra = shiftedYear - era * 400
        val shiftedMonth = if (month > 2) month - 3 else month + 9
        val dayOfYear = (153 * shiftedMonth + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era * 146_097 + dayOfEra - 719_468
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
        private val DAY_MONTH_YEAR = Regex("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{4})")

        fun fromEpochMillisUtc(millis: Long): CalendarDate {
            val epochDay = millis.floorDiv(MILLIS_PER_DAY) + 719_468
            val era = epochDay.floorDiv(146_097L)
            val dayOfEra = epochDay - era * 146_097
            val yearOfEra = (dayOfEra - dayOfEra / 1_460 + dayOfEra / 36_524 - dayOfEra / 146_096) / 365
            val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
            val shiftedMonth = (5 * dayOfYear + 2) / 153
            val day = (dayOfYear - (153 * shiftedMonth + 2) / 5 + 1).toInt()
            val month = (if (shiftedMonth < 10) shiftedMonth + 3 else shiftedMonth - 9).toInt()
            val year = (yearOfEra + era * 400 + if (month <= 2) 1 else 0).toInt()
            return CalendarDate(year, month, day)
        }

        fun parseDayMonthYear(text: String): CalendarDate? {
            val match = DAY_MONTH_YEAR.matchEntire(text.trim()) ?: return null
            val (day, month, year) = match.destructured
            return runCatching { CalendarDate(year.toInt(), month.toInt(), day.toInt()) }.getOrNull()
        }

        private fun daysInMonth(year: Int, month: Int): Int = when (month) {
            2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}
