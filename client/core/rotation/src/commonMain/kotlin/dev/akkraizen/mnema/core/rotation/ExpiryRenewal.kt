package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Server

object ExpiryRenewal {
    fun periodOf(payload: ItemPayload): Int? = when (payload) {
        is PhoneNumber -> payload.renewalDays.takeIf { payload.yearly == null && payload.monthly == null }
        is Server -> payload.renewalDays.takeIf { payload.yearly == null && payload.monthly == null }
        is License -> payload.renewalDays.takeIf { payload.yearly == null && payload.monthly == null }
        else -> null
    }

    fun nextDate(current: CalendarDate?, renewalDays: Int, today: CalendarDate): CalendarDate {
        val base = if (current == null || current.daysUntil(today) > 0) today else current
        return base.plusDays(renewalDays.toLong())
    }

    fun renew(payload: ItemPayload, today: CalendarDate): ItemPayload? {
        val period = periodOf(payload) ?: return null
        return when (payload) {
            is PhoneNumber -> payload.copy(expiresAtMillis = next(payload.expiresAtMillis, period, today))
            is Server -> payload.copy(paidUntilMillis = next(payload.paidUntilMillis, period, today))
            is License -> payload.copy(expiresAtMillis = next(payload.expiresAtMillis, period, today))
            else -> null
        }
    }

    private fun next(currentMillis: Long?, period: Int, today: CalendarDate): Long =
        nextDate(currentMillis?.let(CalendarDate::fromEpochMillisUtc), period, today).toEpochMillisUtc()
}
