package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.graph.GraphEdge

data class GraphConnection(val edge: GraphEdge, val from: GraphNode, val to: GraphNode)
