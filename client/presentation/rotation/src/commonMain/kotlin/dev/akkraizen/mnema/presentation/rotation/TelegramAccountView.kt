package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.TelegramSecurity

data class TelegramAccountView(
    val accountId: ItemId,
    val account: String,
    val phone: String? = null,
    val number: String? = null,
    val term: TelegramNumberTerm = TelegramNumberTerm.NOT_CHECKED,
    val expiresOn: CalendarDate? = null,
    val daysLeft: Long? = null,
    val checkedOn: CalendarDate? = null,
    val changedOn: CalendarDate? = null,
    val previousNumber: String? = null,
    val security: TelegramSecurity? = null,
)
