package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.GraphAnalysis
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.graph.LinkDetector
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GraphViewModel(private val session: VaultSession, private val storage: GraphStorage) : ViewModel() {
    private val selected = MutableStateFlow<ItemId?>(null)
    private val failed = MutableStateFlow(false)
    private val query = MutableStateFlow("")
    private val graph = storage.graph.stateIn(viewModelScope, SharingStarted.Eagerly, AccountGraph.EMPTY)

    val state: StateFlow<GraphUiState> = combine(session.state, graph, selected, failed, query) { vault, current, selection, failure, text ->
        val items = (vault as? VaultState.Unlocked)?.items.orEmpty()
        val nodes = items.map { GraphNode(it.id, ItemType.of(it.payload), it.payload.title) }
        val byId = nodes.associateBy { it.id }
        val known = current.restrictedTo(byId.keys)
        val node = selection?.let(byId::get)
        GraphUiState(
            nodes = nodes,
            selected = node,
            outgoing = node?.let { known.outgoing(it.id).map { edge -> GraphLink(edge, edge.type, byId.getValue(edge.to)) } }.orEmpty(),
            incoming = node?.let { known.incoming(it.id).map { edge -> GraphLink(edge, edge.type, byId.getValue(edge.from)) } }.orEmpty(),
            blastRadius = node?.let { GraphAnalysis.blastRadius(known, it.id).mapNotNull(byId::get).sortedBy { other -> other.title } }.orEmpty(),
            cycles = GraphAnalysis.recoveryCycles(known).map { cycle -> cycle.mapNotNull(byId::get) },
            weakPoints = GraphAnalysis.singlePointsOfFailure(known).mapNotNull { (id, dependents) ->
                byId[id]?.let { WeakPoint(it, dependents.mapNotNull(byId::get).sortedBy { other -> other.title }) }
            },
            edgeCount = known.edges.size,
            connections = known.edges.map { GraphConnection(it, byId.getValue(it.from), byId.getValue(it.to)) }.sortedBy { it.from.title },
            suggestions = LinkDetector.suggest(items, known).map { GraphConnection(it, byId.getValue(it.from), byId.getValue(it.to)) },
            failed = failure,
            query = text,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GraphUiState())

    fun onIntent(intent: GraphIntent) {
        session.recordActivity()
        when (intent) {
            is GraphIntent.Select -> selected.value = intent.id
            is GraphIntent.Search -> query.value = intent.query
            is GraphIntent.Link -> {
                val from = selected.value ?: return
                if (from == intent.to) return
                update { it.with(GraphEdge(from, intent.to, intent.type)) }
            }
            is GraphIntent.Unlink -> update { it.without(intent.edge) }
            is GraphIntent.AcceptSuggestion -> update { it.with(intent.edge) }
            is GraphIntent.DismissSuggestion -> update { it.dismiss(intent.edge) }
            GraphIntent.AcceptAllSuggestions -> {
                val accepted = state.value.suggestions.map { it.edge }
                update { current -> accepted.fold(current) { next, edge -> next.with(edge) } }
            }
            GraphIntent.DismissFailure -> failed.value = false
        }
    }

    private fun update(change: (AccountGraph) -> AccountGraph) {
        viewModelScope.launch {
            attempt { storage.save(change(graph.value)) }.onFailure { failed.value = true }
        }
    }
}
