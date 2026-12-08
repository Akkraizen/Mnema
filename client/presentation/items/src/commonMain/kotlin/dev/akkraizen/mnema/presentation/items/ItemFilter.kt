package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId

data class ItemFilter(val kind: ItemFilterKind, val ids: Set<ItemId>) {
    fun within(tab: ItemTab): ItemFilter {
        val inTab = tab.items.mapTo(mutableSetOf()) { it.id }
        return copy(ids = ids.filterTo(mutableSetOf()) { it in inTab })
    }

    companion object {
        fun scoped(filters: List<ItemFilter>, tab: ItemTab): List<ItemFilter> =
            filters.map { it.within(tab) }.filter { it.ids.isNotEmpty() }
    }
}
