package dev.akkraizen.mnema.ui.window

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

class TrayMenuPlacementTest {
    private val screen = IntRect(0, 0, 1920, 1040)
    private val size = IntSize(272, 260)

    @Test
    fun `the menu opens above and to the left of a taskbar icon`() {
        assertEquals(IntOffset(1500 - 272, 1030 - 260), TrayMenuPlacement.place(IntOffset(1500, 1030), screen, size))
    }

    @Test
    fun `the menu flips when the taskbar is at the top or on the left`() {
        assertEquals(IntOffset(10, 20), TrayMenuPlacement.place(IntOffset(10, 20), screen, size))
    }

    @Test
    fun `the menu stays on the screen`() {
        assertEquals(IntOffset(1915 - 272, 1040 - 260), TrayMenuPlacement.place(IntOffset(1915, 1300), screen, size))
        assertEquals(IntOffset(0, 0), TrayMenuPlacement.place(IntOffset(0, 0), IntRect(0, 0, 100, 100), size))
    }
}
