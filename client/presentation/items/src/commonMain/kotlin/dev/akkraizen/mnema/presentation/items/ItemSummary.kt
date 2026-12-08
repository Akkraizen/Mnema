package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemType

data class ItemSummary(
    val id: ItemId,
    val type: ItemType,
    val title: String,
    val subtitle: String,
    val favorite: Boolean = false,
    val tags: List<String> = emptyList(),
    val status: ItemStatus = ItemStatus.ACTIVE,
    val domain: String? = null,
)
