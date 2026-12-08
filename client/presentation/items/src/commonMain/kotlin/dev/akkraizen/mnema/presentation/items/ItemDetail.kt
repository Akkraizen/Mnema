package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.TwoFactorMethod

data class ItemDetail(
    val id: ItemId,
    val type: ItemType,
    val title: String,
    val fields: List<DetailField>,
    val totp: TotpDisplay?,
    val updatedAtMillis: Long,
    val twoFactor: List<TwoFactorMethod> = emptyList(),
    val favorite: Boolean = false,
    val tags: List<String> = emptyList(),
    val status: ItemStatus = ItemStatus.ACTIVE,
    val attachments: List<AttachmentEntry> = emptyList(),
    val passkeys: Int = 0,
    val passwordAgeDays: Long? = null,
)
