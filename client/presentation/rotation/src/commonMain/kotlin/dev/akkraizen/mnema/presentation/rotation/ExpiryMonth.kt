package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.rotation.ExpiryEntry

data class ExpiryMonth(val year: Int, val month: Int, val entries: List<ExpiryEntry>, val overdue: Boolean = false) {
    val key: String
        get() = if (overdue) OVERDUE_KEY else "$year-$month"

    val totals: List<Price>
        get() = entries.mapNotNull { it.price }.groupBy { it.currency }.map { (currency, prices) -> Price(prices.sumOf { it.amount }.coerceAtMost(Price.MAX_AMOUNT), currency) }

    companion object {
        const val OVERDUE_KEY = "overdue"

        fun of(entries: List<ExpiryEntry>): List<ExpiryMonth> {
            val (late, upcoming) = entries.sortedBy { it.daysLeft }.partition { it.daysLeft < 0 }
            val overdue = late.takeIf { it.isNotEmpty() }?.let { ExpiryMonth(0, 0, it, overdue = true) }
            val months = upcoming.groupBy { it.date.year to it.date.month }.map { (key, group) -> ExpiryMonth(key.first, key.second, group) }
            return listOfNotNull(overdue) + months.sortedWith(compareBy({ it.year }, { it.month }))
        }
    }
}
