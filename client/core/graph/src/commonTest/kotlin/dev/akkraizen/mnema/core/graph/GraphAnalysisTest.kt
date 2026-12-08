package dev.akkraizen.mnema.core.graph

import dev.akkraizen.mnema.core.model.ItemId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GraphAnalysisTest {
    private fun id(n: Int) = ItemId.parse("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}")

    private val mail = id(1)
    private val phone = id(2)
    private val codes = id(3)
    private val bank = id(4)
    private val cloud = id(5)
    private val forum = id(6)

    private val graph = AccountGraph(
        listOf(
            GraphEdge(mail, phone, EdgeType.RECOVERS_WITH),
            GraphEdge(mail, codes, EdgeType.RECOVERS_WITH),
            GraphEdge(phone, mail, EdgeType.RECOVERS_WITH),
            GraphEdge(bank, phone, EdgeType.USES_NUMBER),
            GraphEdge(cloud, mail, EdgeType.SIGNS_IN_WITH),
            GraphEdge(forum, mail, EdgeType.USES_EMAIL),
        ),
    )

    @Test
    fun `losing the phone breaks the bank but the mail still has its codes`() {
        assertEquals(setOf(bank), GraphAnalysis.blastRadius(graph, phone))
    }

    @Test
    fun `losing the mail cascades through the phone that only recovers through it`() {
        assertEquals(setOf(phone, bank, cloud, forum), GraphAnalysis.blastRadius(graph, mail))
    }

    @Test
    fun `losing both recovery channels of the mail takes everything with it`() {
        assertEquals(setOf(mail, phone, codes, bank, cloud, forum), GraphAnalysis.blastRadius(graph, setOf(phone, codes)))
    }

    @Test
    fun `a recovery cycle between mail and phone is found`() {
        assertEquals(listOf(listOf(mail, phone)), GraphAnalysis.recoveryCycles(graph))
        assertTrue(GraphAnalysis.recoveryCycles(graph.without(GraphEdge(phone, mail, EdgeType.RECOVERS_WITH))).isEmpty())
    }

    @Test
    fun `single points of failure are ordered by damage`() {
        val points = GraphAnalysis.singlePointsOfFailure(graph, minimumDependents = 1)
        assertEquals(listOf(mail to setOf(phone, bank, cloud, forum), phone to setOf(bank)), points)
    }

    @Test
    fun `edges to missing items are dropped and self links are refused`() {
        assertEquals(setOf(GraphEdge(mail, phone, EdgeType.RECOVERS_WITH), GraphEdge(phone, mail, EdgeType.RECOVERS_WITH)), graph.restrictedTo(setOf(mail, phone)).edges)
        assertFailsWith<IllegalArgumentException> { GraphEdge(mail, mail, EdgeType.RECOVERS_WITH) }
    }

    @Test
    fun `the graph round trips through cbor`() {
        assertEquals(graph, GraphCodec.decode(GraphCodec.encode(graph)))
        assertEquals(AccountGraph.EMPTY, GraphCodec.decode(GraphCodec.encode(AccountGraph.EMPTY)))
        assertFailsWith<MalformedGraphException> { GraphCodec.decode(byteArrayOf(1, 2, 3)) }
    }
}
