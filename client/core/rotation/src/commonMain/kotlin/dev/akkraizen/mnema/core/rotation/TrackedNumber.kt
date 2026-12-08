package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.model.ItemId

class TrackedNumber(
    val accountId: ItemId,
    val phone: String,
    val numberId: ItemId?,
    val previousNumberId: ItemId?,
    val checkedAtMillis: Long,
    val changedAtMillis: Long?,
    val security: TelegramSecurity? = null,
) {
    override fun toString(): String = "TrackedNumber(***)"
}
