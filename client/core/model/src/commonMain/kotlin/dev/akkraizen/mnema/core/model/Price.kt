package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Price(val amount: Long, val currency: String) {
    init {
        require(amount in 0..MAX_AMOUNT) { "A price is between 0 and $MAX_AMOUNT hundredths" }
        require(CODE.matches(currency)) { "A currency is a three-letter code" }
    }

    fun formatAmount(): String {
        val units = amount / HUNDRED
        val hundredths = amount % HUNDRED
        return if (hundredths == 0L) units.toString() else "$units.${hundredths.toString().padStart(2, '0')}"
    }

    fun format(): String = "${formatAmount()} $currency"

    companion object {
        const val MAX_AMOUNT = 99_999_999_999L
        private const val HUNDRED = 100L
        private val CODE = Regex("[A-Z]{3}")
        private val AMOUNT = Regex("([0-9]{1,9})(?:[.,]([0-9]{1,2}))?")
        private val SYMBOLS = mapOf(
            "$" to "USD",
            "€" to "EUR",
            "₽" to "RUB",
            "руб" to "RUB",
            "р" to "RUB",
            "£" to "GBP",
            "¥" to "JPY",
            "₴" to "UAH",
            "₸" to "KZT",
            "₺" to "TRY",
            "₹" to "INR",
        )

        fun parseAmount(text: String): Long? {
            val compact = text.filterNot { it.isWhitespace() || it == ' ' }
            val match = AMOUNT.matchEntire(compact) ?: return null
            val units = match.groupValues[1].toLong()
            val hundredths = match.groupValues[2].padEnd(2, '0').ifEmpty { "00" }.toLong()
            return units * HUNDRED + hundredths
        }

        fun parseCurrency(text: String): String? {
            val trimmed = text.trim().trimEnd('.')
            if (trimmed.isEmpty()) return null
            SYMBOLS[trimmed.lowercase()]?.let { return it }
            val code = trimmed.uppercase()
            return code.takeIf { CODE.matches(it) }
        }
    }
}
