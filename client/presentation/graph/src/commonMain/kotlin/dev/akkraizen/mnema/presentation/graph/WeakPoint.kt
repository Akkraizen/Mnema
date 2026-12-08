package dev.akkraizen.mnema.presentation.graph

data class WeakPoint(val node: GraphNode, val dependents: List<GraphNode>)
