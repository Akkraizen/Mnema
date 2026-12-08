package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId

internal object SelectionRange {
    fun extend(selected: Set<ItemId>, anchor: ItemId?, target: ItemId, order: List<ItemId>): Set<ItemId> {
        val end = order.indexOf(target)
        if (end < 0) return selected
        val start = anchor?.let(order::indexOf)?.takeIf { it >= 0 } ?: return selected + target
        return selected + order.subList(minOf(start, end), maxOf(start, end) + 1)
    }

    fun toggle(selected: Set<ItemId>, id: ItemId): Set<ItemId> = if (id in selected) selected - id else selected + id
}
