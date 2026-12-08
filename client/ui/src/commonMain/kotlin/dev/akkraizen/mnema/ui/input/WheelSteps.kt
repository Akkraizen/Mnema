package dev.akkraizen.mnema.ui.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.sign

@Composable
internal fun Modifier.wheelSteps(canStep: (direction: Int) -> Boolean, onSteps: (steps: Int) -> Unit): Modifier {
    val allowed by rememberUpdatedState(canStep)
    val step by rememberUpdatedState(onSteps)
    return pointerInput(Unit) {
        val accumulator = WheelAccumulator()
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll) continue
                val delta = event.verticalWheelDelta()
                if (delta == 0f || !allowed(sign(delta).toInt())) {
                    accumulator.reset()
                    continue
                }
                event.changes.forEach { it.consume() }
                val steps = accumulator.add(delta)
                if (steps != 0) step(steps)
            }
        }
    }
}
