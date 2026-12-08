package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemType

data class ItemTab(
    val type: ItemType,
    val items: List<ItemSummary>,
    val kind: ItemTabKind = ItemTabKind.TYPE,
) {
    val key: String
        get() = when (kind) {
            ItemTabKind.TYPE -> type.name
            ItemTabKind.FAVORITES -> FAVORITES_KEY
            ItemTabKind.FILTER -> FILTER_KEY
        }

    fun narrowedTo(filter: ItemFilter): ItemTab = ItemTab(type, items.filter { it.id in filter.ids }, ItemTabKind.FILTER)

    companion object {
        val DEFAULT_TYPE = ItemType.LOGIN
        val DEFAULT_KEY = DEFAULT_TYPE.name
        const val FAVORITES_KEY = "FAVORITES"
        const val FILTER_KEY = "FILTER"

        fun of(items: List<ItemSummary>): List<ItemTab> = typesOf(items) + collectionsOf(items)

        fun typesOf(items: List<ItemSummary>): List<ItemTab> {
            val byType = items.groupBy { it.type }
            return ItemType.entries.map { ItemTab(it, byType[it].orEmpty()) }
        }

        fun collectionsOf(items: List<ItemSummary>): List<ItemTab> {
            val favorites = items.filter { it.favorite }
            return listOfNotNull(favorites.takeIf { it.isNotEmpty() }?.let { ItemTab(DEFAULT_TYPE, it, ItemTabKind.FAVORITES) })
        }

        fun typeOf(key: String): ItemType = ItemType.entries.firstOrNull { it.name == key } ?: DEFAULT_TYPE

        fun normalizeKey(key: String): String =
            if (key == FAVORITES_KEY) key else typeOf(key).name
    }
}
