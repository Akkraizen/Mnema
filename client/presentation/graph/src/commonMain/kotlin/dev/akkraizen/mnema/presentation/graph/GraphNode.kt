package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.common.TextSearch
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType

data class GraphNode(val id: ItemId, val type: ItemType, val title: String) {
    fun matches(query: String): Boolean = TextSearch.matches(query, title)
}
