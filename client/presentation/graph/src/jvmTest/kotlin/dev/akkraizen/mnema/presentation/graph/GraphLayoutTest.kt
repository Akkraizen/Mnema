package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.model.ItemId
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GraphLayoutTest {
    private fun id(n: Int) = ItemId.parse("00000000-0000-4000-8000-${n.toString().padStart(12, '0')}")

    private val nodes = (1..8).map(::id)
    private val edges = listOf(id(1) to id(2), id(2) to id(3), id(3) to id(1), id(5) to id(6), id(6) to id(7))

    @Test
    fun `the layout is repeatable and fits the unit square`() {
        val first = GraphLayout.compute(nodes, edges)
        assertEquals(first, GraphLayout.compute(nodes, edges))
        assertEquals(nodes.toSet(), first.keys)
        assertTrue(first.values.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test
    fun `linked items end up closer than unlinked ones`() {
        val layout = GraphLayout.compute(nodes, edges)
        fun distance(a: Int, b: Int) = layout.getValue(id(a)).let { p -> layout.getValue(id(b)).let { q -> hypot(p.x - q.x, p.y - q.y) } }
        val linked = edges.map { (a, b) -> distance(nodes.indexOf(a) + 1, nodes.indexOf(b) + 1) }.average()
        val unlinked = listOf(distance(1, 5), distance(3, 7), distance(2, 8), distance(4, 6)).average()
        assertTrue(linked < unlinked, "linked $linked, unlinked $unlinked")
    }

    @Test
    fun `a single item sits in the middle`() {
        assertEquals(LayoutPoint(0.5f, 0.5f), GraphLayout.compute(listOf(id(1)), emptyList()).getValue(id(1)))
        assertTrue(GraphLayout.compute(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun `items never sit on top of each other`() {
        val tight = listOf(id(1) to id(2), id(2) to id(1), id(1) to id(3), id(1) to id(4), id(1) to id(5))
        val layout = GraphLayout.compute((1..5).map(::id), tight)
        val points = layout.values.toList()
        val closest = points.indices.flatMap { i -> (i + 1 until points.size).map { j -> hypot(points[i].x - points[j].x, points[i].y - points[j].y) } }.min()
        assertTrue(closest > 0.2f, "closest $closest")
    }

    @Test
    fun `the focused item sits in the middle of its neighbours`() {
        val layout = GraphLayout.around(id(1), listOf(id(2), id(3), id(4), id(1)))
        assertEquals(LayoutPoint(0.5f, 0.5f), layout.getValue(id(1)))
        assertEquals(4, layout.size)
        assertTrue(layout.filterKeys { it != id(1) }.values.all { kotlin.math.abs(hypot(it.x - 0.5f, it.y - 0.5f) - 0.5f) < 0.001f })
    }
}
