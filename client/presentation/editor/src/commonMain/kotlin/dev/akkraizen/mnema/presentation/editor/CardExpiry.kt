package dev.akkraizen.mnema.presentation.editor

object CardExpiry {
    private const val CENTURY = 2000
    const val MAX_DIGITS = 6

    fun digitsOf(month: Int?, year: Int?): String {
        if (month == null || year == null) return ""
        val shortYear = if (year in CENTURY..CENTURY + 99) (year - CENTURY).toString().padStart(2, '0') else year.toString()
        return month.toString().padStart(2, '0') + shortYear
    }

    fun format(digits: String): String = if (digits.length <= 2) digits else digits.take(2) + "/" + digits.drop(2)

    fun parse(digits: String): Pair<Int, Int>? {
        if (digits.length != 4 && digits.length != MAX_DIGITS) return null
        val month = digits.take(2).toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val rest = digits.drop(2).toIntOrNull() ?: return null
        val year = if (digits.length == 4) CENTURY + rest else rest
        return if (year in 1900..2200) month to year else null
    }
}
