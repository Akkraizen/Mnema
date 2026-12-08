package dev.akkraizen.mnema.ui.input

import kotlin.math.sign

internal class WheelAccumulator(private val notch: Float = 1f) {
    private var pending = 0f

    fun add(delta: Float): Int {
        if (delta == 0f) return 0
        if (pending != 0f && sign(delta) != sign(pending)) pending = 0f
        pending += delta
        val steps = (pending / notch).toInt()
        pending -= steps * notch
        return steps
    }

    fun reset() {
        pending = 0f
    }
}
