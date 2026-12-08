package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Price

data class ExpiryEntry(
    val itemId: ItemId,
    val title: String,
    val kind: ExpiryKind,
    val date: CalendarDate,
    val daysLeft: Long,
    val renewalDays: Int? = null,
    val yearly: Boolean = false,
    val monthly: Boolean = false,
    val price: Price? = null,
)
