package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.GraphStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class InMemoryGraphStorage(initial: AccountGraph = AccountGraph.EMPTY) : GraphStorage {
    private val current = MutableStateFlow(initial)

    override val graph: StateFlow<AccountGraph> = current

    override suspend fun save(graph: AccountGraph) {
        current.value = graph
    }
}
