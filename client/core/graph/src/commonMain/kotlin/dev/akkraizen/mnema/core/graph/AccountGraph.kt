package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId

class AccountGraph(edges: Collection<GraphEdge> = emptyList(), dismissed: Collection<GraphEdge> = emptyList()) {
    val edges: Set<GraphEdge> = edges.toSet()

    val dismissed: Set<GraphEdge> = dismissed.toSet()

    fun with(edge: GraphEdge): AccountGraph = AccountGraph(edges + edge, dismissed)

    fun without(edge: GraphEdge): AccountGraph = AccountGraph(edges - edge, dismissed)

    fun withEdges(replacement: Collection<GraphEdge>): AccountGraph = AccountGraph(replacement, dismissed)

    fun dismiss(edge: GraphEdge): AccountGraph = AccountGraph(edges, dismissed + edge)

    fun mergedWith(other: AccountGraph): AccountGraph = AccountGraph(edges + other.edges, dismissed + other.dismissed)

    fun outgoing(id: ItemId): List<GraphEdge> = edges.filter { it.from == id }

    fun incoming(id: ItemId): List<GraphEdge> = edges.filter { it.to == id }

    fun restrictedTo(existing: Set<ItemId>): AccountGraph =
        AccountGraph(edges.filter { it.from in existing && it.to in existing }, dismissed.filter { it.from in existing && it.to in existing })

    fun nodes(): Set<ItemId> = edges.flatMap { listOf(it.from, it.to) }.toSet()

    override fun equals(other: Any?): Boolean = other is AccountGraph && edges == other.edges && dismissed == other.dismissed

    override fun hashCode(): Int = 31 * edges.hashCode() + dismissed.hashCode()

    override fun toString(): String = "AccountGraph(edges=${edges.size}, dismissed=${dismissed.size})"

    companion object {
        val EMPTY = AccountGraph()
    }
}
