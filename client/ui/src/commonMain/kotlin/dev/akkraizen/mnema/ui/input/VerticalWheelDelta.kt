package dev.akkraizen.mnema.ui.input

import androidx.compose.ui.input.pointer.PointerEvent
import kotlin.math.abs

internal fun PointerEvent.verticalWheelDelta(): Float {
    val x = changes.sumOf { it.scrollDelta.x.toDouble() }.toFloat()
    val y = changes.sumOf { it.scrollDelta.y.toDouble() }.toFloat()
    return if (abs(y) > abs(x)) y else 0f
}
