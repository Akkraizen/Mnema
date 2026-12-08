package dev.akkraizen.mnema.ui.graph

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GraphViewportTest {
    @Test
    fun `zooming around a point keeps that point under the cursor`() {
        val viewport = GraphViewport()
        viewport.panBy(Offset(30f, -20f))
        val anchor = Offset(120f, 80f)
        val content = contentAt(viewport, anchor)
        viewport.zoomAround(2f, anchor)
        assertClose(content, contentAt(viewport, anchor))
    }

    @Test
    fun `zoom stays within its limits and still keeps the anchor`() {
        val viewport = GraphViewport()
        val anchor = Offset(-50f, 40f)
        val content = contentAt(viewport, anchor)
        viewport.zoomAround(100f, anchor)
        assertEquals(3f, viewport.scale)
        assertClose(content, contentAt(viewport, anchor))
        viewport.zoomAround(0.001f, anchor)
        assertEquals(0.5f, viewport.scale)
    }

    @Test
    fun `only button zoom and reset are animated`() {
        val viewport = GraphViewport()
        viewport.zoomAround(1.5f, Offset.Zero)
        assertFalse(viewport.animated)
        viewport.zoomBy(1.25f)
        assertTrue(viewport.animated)
        viewport.panBy(Offset(1f, 1f))
        assertFalse(viewport.animated)
        viewport.reset()
        assertTrue(viewport.animated)
        assertEquals(Offset.Zero, viewport.pan)
    }

    private fun contentAt(viewport: GraphViewport, screen: Offset): Offset = (screen - viewport.pan) / viewport.scale

    private fun assertClose(expected: Offset, actual: Offset) {
        assertEquals(expected.x, actual.x, 0.001f)
        assertEquals(expected.y, actual.y, 0.001f)
    }
}
