package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge

data class GraphLink(val edge: GraphEdge, val type: EdgeType, val other: GraphNode)
