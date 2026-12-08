package dev.akkraizen.mnema.ui.input

import kotlin.test.Test
import kotlin.test.assertEquals

class WheelAccumulatorTest {
    @Test
    fun `each mouse wheel notch is one step`() {
        val accumulator = WheelAccumulator()
        assertEquals(1, accumulator.add(1f))
        assertEquals(-1, accumulator.add(-1f))
        assertEquals(3, accumulator.add(3f))
    }

    @Test
    fun `small touchpad deltas add up to a step`() {
        val accumulator = WheelAccumulator()
        assertEquals(0, accumulator.add(0.4f))
        assertEquals(0, accumulator.add(0.4f))
        assertEquals(1, accumulator.add(0.4f))
        assertEquals(0, accumulator.add(0.4f))
    }

    @Test
    fun `turning the other way drops what was pending`() {
        val accumulator = WheelAccumulator()
        assertEquals(0, accumulator.add(0.9f))
        assertEquals(0, accumulator.add(-0.5f))
        assertEquals(-1, accumulator.add(-0.5f))
    }

    @Test
    fun `reset forgets a partial step`() {
        val accumulator = WheelAccumulator()
        accumulator.add(0.9f)
        accumulator.reset()
        assertEquals(0, accumulator.add(0.5f))
    }
}
