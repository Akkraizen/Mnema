package dev.akkraizen.mnema.ui.graph

import dev.akkraizen.mnema.presentation.graph.LayoutPoint
import kotlin.test.Test
import kotlin.test.assertEquals

class GraphSpreadTest {
    @Test
    fun `nodes already far apart keep the visible size`() {
        val points = listOf(LayoutPoint(0f, 0f), LayoutPoint(1f, 1f))
        assertEquals(1f, spreadFactor(points, spanX = 800f, spanY = 400f, needX = 140f, needY = 110f, limit = 5f))
    }

    @Test
    fun `crowded nodes stretch the canvas until their boxes no longer overlap`() {
        val points = listOf(LayoutPoint(0.5f, 0.5f), LayoutPoint(0.55f, 0.52f))
        val factor = spreadFactor(points, spanX = 800f, spanY = 400f, needX = 140f, needY = 110f, limit = 5f)
        assertEquals(3.5f, factor, 0.001f)
    }

    @Test
    fun `stretching never exceeds its limit`() {
        val points = listOf(LayoutPoint(0.5f, 0.5f), LayoutPoint(0.5f, 0.5f))
        assertEquals(5f, spreadFactor(points, spanX = 800f, spanY = 400f, needX = 140f, needY = 110f, limit = 5f))
    }
}
