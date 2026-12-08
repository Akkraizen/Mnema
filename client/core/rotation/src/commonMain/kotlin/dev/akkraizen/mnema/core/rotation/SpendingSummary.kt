package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.YearlyDate

object SpendingSummary {
    const val UPCOMING_DAYS = 30L
    private const val DAYS_PER_YEAR = 365L
    private const val MONTHS_PER_YEAR = 12L

    fun of(items: List<Item>, nowMillis: Long): List<CurrencySpending> {
        val active = items.filter { it.status == ItemStatus.ACTIVE && !released(it.payload) }
        val yearly = active.mapNotNull { item -> priceOf(item.payload)?.let { price -> yearlyCost(item.payload, price)?.let { price.currency to it } } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, costs) -> costs.sum() }
        val upcoming = ExpiryTracker.entries(active, nowMillis)
            .filter { it.daysLeft in 0..UPCOMING_DAYS }
            .mapNotNull { it.price }
            .groupBy({ it.currency }, { it.amount })
            .mapValues { (_, amounts) -> amounts.sum() }
        return (yearly.keys + upcoming.keys).map { currency ->
            val perYear = yearly[currency] ?: 0
            CurrencySpending(currency, (perYear + MONTHS_PER_YEAR / 2) / MONTHS_PER_YEAR, perYear, upcoming[currency] ?: 0)
        }.sortedWith(compareByDescending<CurrencySpending> { it.yearly }.thenByDescending { it.upcoming }.thenBy { it.currency })
    }

    fun priceOf(payload: ItemPayload): Price? = when (payload) {
        is PhoneNumber -> payload.price
        is Server -> payload.price
        is License -> payload.price
        else -> null
    }

    fun yearlyCost(payload: ItemPayload, price: Price): Long? {
        val term = when (payload) {
            is PhoneNumber -> Term(payload.noExpiry, payload.yearly, payload.monthly, payload.renewalDays)
            is Server -> Term(payload.noExpiry, payload.yearly, payload.monthly, payload.renewalDays)
            is License -> Term(payload.noExpiry, payload.yearly, payload.monthly, payload.renewalDays)
            else -> return null
        }
        return when {
            term.noExpiry -> null
            term.monthly != null -> price.amount * MONTHS_PER_YEAR
            term.yearly != null -> price.amount
            term.renewalDays != null -> (price.amount * DAYS_PER_YEAR + term.renewalDays / 2) / term.renewalDays
            else -> null
        }
    }

    private fun released(payload: ItemPayload): Boolean = payload is PhoneNumber && payload.status == NumberStatus.RELEASED

    private class Term(val noExpiry: Boolean, val yearly: YearlyDate?, val monthly: MonthlyDate?, val renewalDays: Int?)
}
