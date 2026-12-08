package dev.akkraizen.mnema.ui.window

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

object TrayMenuPlacement {
    fun place(anchor: IntOffset, screen: IntRect, size: IntSize): IntOffset {
        var x = anchor.x - size.width
        var y = anchor.y - size.height
        if (x < screen.left) x = anchor.x
        if (y < screen.top) y = anchor.y
        x = x.coerceIn(screen.left, maxOf(screen.left, screen.right - size.width))
        y = y.coerceIn(screen.top, maxOf(screen.top, screen.bottom - size.height))
        return IntOffset(x, y)
    }
}
