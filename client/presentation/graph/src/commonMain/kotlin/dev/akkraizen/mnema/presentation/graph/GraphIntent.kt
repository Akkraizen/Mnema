package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.ItemId

sealed interface GraphIntent {
    data class Search(val query: String) : GraphIntent

    data class Select(val id: ItemId?) : GraphIntent

    data class Link(val type: EdgeType, val to: ItemId) : GraphIntent

    data class Unlink(val edge: GraphEdge) : GraphIntent

    data class AcceptSuggestion(val edge: GraphEdge) : GraphIntent

    data class DismissSuggestion(val edge: GraphEdge) : GraphIntent

    data object AcceptAllSuggestions : GraphIntent

    data object DismissFailure : GraphIntent
}
