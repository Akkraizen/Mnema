package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.items.ItemSummary

internal enum class ItemRowAction {
    OPEN,
    COPY_USERNAME,
    COPY_PASSWORD,
    FAVORITE_ADD,
    FAVORITE_REMOVE,
    SELECT,
    DELETE,
    ;

    companion object {
        fun of(item: ItemSummary, selected: Boolean): List<ItemRowAction> = buildList {
            add(OPEN)
            if (item.type in CREDENTIAL_TYPES) {
                if (item.subtitle.isNotBlank()) add(COPY_USERNAME)
                add(COPY_PASSWORD)
            }
            add(if (item.favorite) FAVORITE_REMOVE else FAVORITE_ADD)
            if (!selected) add(SELECT)
            add(DELETE)
        }

        private val CREDENTIAL_TYPES = setOf(ItemType.LOGIN, ItemType.EMAIL)
    }
}
