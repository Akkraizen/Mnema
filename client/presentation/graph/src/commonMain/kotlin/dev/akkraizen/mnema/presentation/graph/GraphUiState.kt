package dev.akkraizen.mnema.presentation.graph

data class GraphUiState(
    val nodes: List<GraphNode> = emptyList(),
    val selected: GraphNode? = null,
    val outgoing: List<GraphLink> = emptyList(),
    val incoming: List<GraphLink> = emptyList(),
    val blastRadius: List<GraphNode> = emptyList(),
    val cycles: List<List<GraphNode>> = emptyList(),
    val weakPoints: List<WeakPoint> = emptyList(),
    val edgeCount: Int = 0,
    val connections: List<GraphConnection> = emptyList(),
    val suggestions: List<GraphConnection> = emptyList(),
    val failed: Boolean = false,
    val query: String = "",
) {
    val shownNodes: List<GraphNode>
        get() = nodes.filter { it.matches(query) }
}
