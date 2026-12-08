package dev.akkraizen.mnema.presentation.editor

enum class CardBrand(val groups: List<Int>) {
    MIR(listOf(4, 4, 4, 4, 3)),
    VISA(listOf(4, 4, 4, 4, 3)),
    MASTERCARD(listOf(4, 4, 4, 4)),
    AMEX(listOf(4, 6, 5)),
    UNIONPAY(listOf(4, 4, 4, 4, 3)),
    JCB(listOf(4, 4, 4, 4, 3)),
    MAESTRO(listOf(4, 4, 4, 4, 3)),
    ;

    companion object {
        private const val MIN_LUHN_LENGTH = 12
        private val DEFAULT_GROUPS = listOf(4, 4, 4, 4, 3)
        private val MAESTRO_PREFIXES = setOf(50, 56, 57, 58, 63, 67)

        fun detect(digits: String): CardBrand? {
            if (digits.length < 2 || digits.any { !it.isDigit() }) return null
            val two = prefix(digits, 2)
            val four = prefix(digits, 4)
            return when {
                four in 2200..2204 -> MIR
                digits.startsWith("4") -> VISA
                two in 51..55 || four in 2221..2720 -> MASTERCARD
                two == 34 || two == 37 -> AMEX
                digits.startsWith("62") -> UNIONPAY
                four in 3528..3589 -> JCB
                two in MAESTRO_PREFIXES -> MAESTRO
                else -> null
            }
        }

        fun format(digits: String): String {
            val groups = detect(digits)?.groups ?: DEFAULT_GROUPS
            val parts = mutableListOf<String>()
            var start = 0
            for (size in groups) {
                if (start >= digits.length) break
                val end = minOf(start + size, digits.length)
                parts += digits.substring(start, end)
                start = end
            }
            if (start < digits.length) parts += digits.substring(start)
            return parts.joinToString(" ")
        }

        fun passesLuhn(digits: String): Boolean {
            if (digits.length < MIN_LUHN_LENGTH || digits.any { !it.isDigit() }) return false
            val sum = digits.reversed().mapIndexed { index, char ->
                val value = char.digitToInt()
                if (index % 2 == 1) (value * 2).let { if (it > 9) it - 9 else it } else value
            }.sum()
            return sum % 10 == 0
        }

        private fun prefix(digits: String, length: Int): Int = digits.take(length).padEnd(length, '0').toInt()
    }
}
