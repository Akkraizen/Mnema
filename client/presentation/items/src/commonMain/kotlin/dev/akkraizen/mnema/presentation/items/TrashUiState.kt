package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType

data class TrashUiState(
    val entries: List<TrashEntry> = emptyList(),
    val total: Int = 0,
    val query: String = "",
    val busy: Boolean = false,
    val failed: Boolean = false,
    val selected: Set<ItemId> = emptySet(),
) {
    val selecting: Boolean
        get() = selected.isNotEmpty()
}

data class TrashEntry(
    val id: ItemId,
    val title: String,
    val type: ItemType,
    val deletedAtMillis: Long,
    val purgedAtMillis: Long,
)
