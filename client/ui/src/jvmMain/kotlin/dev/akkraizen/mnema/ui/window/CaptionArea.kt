package dev.akkraizen.mnema.ui.window

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import java.util.concurrent.ConcurrentHashMap

class CaptionArea {
    @Volatile
    private var bottom = 0f
    private val controls = ConcurrentHashMap<String, Rect>()

    fun isCaption(x: Int, y: Int): Boolean {
        if (y < 0 || y >= bottom) return false
        val point = Offset(x.toFloat(), y.toFloat())
        return controls.values.none { it.contains(point) }
    }

    internal fun placeBar(bounds: Rect) {
        bottom = bounds.bottom
    }

    internal fun placeControl(key: String, bounds: Rect) {
        controls[key] = bounds
    }

    internal fun bar(): Modifier = Modifier.onGloballyPositioned { placeBar(it.boundsInWindow()) }

    internal fun control(key: String): Modifier = Modifier.onGloballyPositioned { placeControl(key, it.boundsInWindow()) }
}
