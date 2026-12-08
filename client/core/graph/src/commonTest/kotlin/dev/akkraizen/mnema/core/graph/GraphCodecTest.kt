package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.Cbor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GraphCodecTest {
    private fun id(n: Int) = ItemId.parse("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}")

    private val edge = GraphEdge(id(1), id(2), EdgeType.RECOVERS_WITH)
    private val hidden = GraphEdge(id(3), id(2), EdgeType.USES_EMAIL)

    @Serializable
    private class FirstVersion(val version: Int, val edges: List<FirstEdge>)

    @Serializable
    private class FirstEdge(val from: String, val to: String, val type: EdgeType)

    @Serializable
    private class FutureVersion(val version: Int)

    @Test
    fun `hidden suggestions survive encoding`() {
        val graph = AccountGraph(listOf(edge), listOf(hidden))
        assertEquals(graph, GraphCodec.decode(GraphCodec.encode(graph)))
        assertEquals(GraphCodec.encode(graph).toList(), GraphCodec.encode(AccountGraph(listOf(edge), listOf(hidden))).toList())
    }

    @Test
    fun `a first version graph still opens, without hidden suggestions`() {
        val bytes = Cbor {}.encodeToByteArray(FirstVersion.serializer(), FirstVersion(1, listOf(FirstEdge(edge.from.value, edge.to.value, edge.type))))
        val graph = GraphCodec.decode(bytes)
        assertEquals(setOf(edge), graph.edges)
        assertTrue(graph.dismissed.isEmpty())
    }

    @Test
    fun `an unknown version is refused`() {
        assertFailsWith<MalformedGraphException> { GraphCodec.decode(Cbor {}.encodeToByteArray(FutureVersion.serializer(), FutureVersion(3))) }
    }

    @Test
    fun `editing and merging keep hidden suggestions`() {
        val graph = AccountGraph(listOf(edge)).dismiss(hidden)
        assertEquals(setOf(hidden), graph.without(edge).dismissed)
        assertEquals(setOf(hidden), graph.withEdges(emptyList()).dismissed)
        val other = AccountGraph(listOf(GraphEdge(id(2), id(1), EdgeType.SIGNS_IN_WITH)), listOf(GraphEdge(id(4), id(1), EdgeType.USES_NUMBER)))
        val merged = graph.mergedWith(other)
        assertEquals(2, merged.edges.size)
        assertEquals(2, merged.dismissed.size)
        assertTrue(graph.restrictedTo(setOf(id(1), id(2))).dismissed.isEmpty())
    }
}
