package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId
import kotlin.test.Test

class GraphCodecFuzzTest {
    private fun id(n: Int) = ItemId.parse("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}")

    @Test
    fun `a mutated graph is rejected only as a malformed graph`() {
        val graph = AccountGraph(
            listOf(GraphEdge(id(1), id(2), EdgeType.RECOVERS_WITH), GraphEdge(id(1), id(3), EdgeType.USES_EMAIL)),
            listOf(GraphEdge(id(4), id(2), EdgeType.USES_EMAIL)),
        )
        ByteMutations.rejectOnlyWith<MalformedGraphException>(GraphCodec.encode(graph)) { GraphCodec.decode(it) }
    }
}
