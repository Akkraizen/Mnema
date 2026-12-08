package dev.akkraizen.mnema.ui.window

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CaptionAreaTest {
    @Test
    fun `only the empty part of the title bar drags the window`() {
        val caption = CaptionArea()
        assertFalse(caption.isCaption(10, 10))
        caption.placeBar(Rect(0f, 0f, 960f, 41f))
        caption.placeControl("close", Rect(914f, 0f, 960f, 40f))
        assertTrue(caption.isCaption(10, 10))
        assertTrue(caption.isCaption(500, 40))
        assertFalse(caption.isCaption(930, 20))
        assertFalse(caption.isCaption(500, 41))
        assertFalse(caption.isCaption(500, -1))
    }
}
