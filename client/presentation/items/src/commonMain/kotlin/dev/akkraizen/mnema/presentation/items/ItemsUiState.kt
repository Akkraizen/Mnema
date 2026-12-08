package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId

data class ItemsUiState(
    val query: String = "",
    val items: List<ItemSummary> = emptyList(),
    val totalCount: Int = 0,
    val tab: String = ItemTab.DEFAULT_KEY,
    val detail: ItemDetail? = null,
    val busy: Boolean = false,
    val message: ItemsMessage? = null,
    val filter: ItemFilter? = null,
    val selected: Set<ItemId> = emptySet(),
    val selectedTags: List<String> = emptyList(),
    val selectedFavorite: Boolean = false,
    val deletedCount: Int = 0,
    val clipboard: ClipboardHold? = null,
) {
    val selecting: Boolean
        get() = selected.isNotEmpty()
}
