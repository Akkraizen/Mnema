package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.YearlyDate

object ExpiryTracker {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun entries(items: List<Item>, nowMillis: Long): List<ExpiryEntry> {
        val today = CalendarDate.fromEpochMillisUtc(nowMillis)
        return items.mapNotNull { item -> entryFor(item, today) }.sortedWith(compareBy({ it.daysLeft }, { it.title }))
    }

    private fun entryFor(item: Item, today: CalendarDate): ExpiryEntry? {
        val (kind, term) = when (val payload = item.payload) {
            is PhoneNumber -> {
                if (payload.kind != NumberKind.RENTED || payload.status == NumberStatus.RELEASED) return null
                ExpiryKind.NUMBER_RENTAL to Term(payload.noExpiry, payload.expiresAtMillis, payload.yearly, payload.monthly)
            }
            is Card -> ExpiryKind.CARD to Term(false, lastDayOfMonth(payload.expiryYear ?: return null, payload.expiryMonth ?: return null).toEpochMillisUtc(), null)
            is Server -> ExpiryKind.SERVER to Term(payload.noExpiry, payload.paidUntilMillis, payload.yearly, payload.monthly)
            is License -> ExpiryKind.LICENSE to Term(payload.noExpiry, payload.expiresAtMillis, payload.yearly, payload.monthly)
            is IdentityDocument -> ExpiryKind.DOCUMENT to Term(payload.noExpiry, payload.expiresAtMillis, null)
            else -> return null
        }
        if (term.noExpiry) return null
        val date = term.yearly?.nextOnOrAfter(today) ?: term.monthly?.nextOnOrAfter(today) ?: CalendarDate.fromEpochMillisUtc(term.dateMillis ?: return null)
        return ExpiryEntry(
            itemId = item.id,
            title = item.payload.title,
            kind = kind,
            date = date,
            daysLeft = today.daysUntil(date),
            renewalDays = ExpiryRenewal.periodOf(item.payload),
            yearly = term.yearly != null,
            monthly = term.monthly != null,
            price = SpendingSummary.priceOf(item.payload),
        )
    }

    private fun lastDayOfMonth(year: Int, month: Int): CalendarDate {
        if (month !in 1..12) return CalendarDate(year, 12, 31)
        val next = if (month == 12) CalendarDate(year + 1, 1, 1) else CalendarDate(year, month + 1, 1)
        return CalendarDate.fromEpochMillisUtc(next.toEpochMillisUtc() - MILLIS_PER_DAY)
    }

    private class Term(val noExpiry: Boolean, val dateMillis: Long?, val yearly: YearlyDate?, val monthly: MonthlyDate? = null)
}
