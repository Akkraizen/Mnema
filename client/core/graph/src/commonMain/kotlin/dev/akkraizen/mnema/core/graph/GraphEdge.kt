package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId

data class GraphEdge(val from: ItemId, val to: ItemId, val type: EdgeType) {
    init {
        require(from != to) { "An item cannot depend on itself" }
    }
}
