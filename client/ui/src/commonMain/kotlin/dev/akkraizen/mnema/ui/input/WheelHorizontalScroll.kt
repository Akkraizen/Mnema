package dev.akkraizen.mnema.ui.input

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

internal fun Modifier.wheelHorizontalScroll(state: ScrollState): Modifier = pointerInput(state) {
    val notch = WheelNotch.toPx()
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Scroll) continue
            val distance = event.verticalWheelDelta() * notch
            val movable = when {
                distance > 0f -> state.canScrollForward
                distance < 0f -> state.canScrollBackward
                else -> false
            }
            if (!movable) continue
            state.dispatchRawDelta(distance)
            event.changes.forEach { it.consume() }
        }
    }
}.horizontalScroll(state)

private val WheelNotch = 48.dp
