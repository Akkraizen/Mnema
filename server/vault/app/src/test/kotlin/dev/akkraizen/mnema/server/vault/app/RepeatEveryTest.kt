package dev.akkraizen.mnema.server.vault.app

import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

class RepeatEveryTest {
    @Test
    fun `a failed run is reported and the next runs still happen`() = runTest {
        var runs = 0
        val failures = mutableListOf<String>()
        backgroundScope.repeatEvery(24.hours, { failures += it.javaClass.simpleName }) {
            runs++
            if (runs == 1) error("database unavailable")
        }

        runCurrent()
        advanceTimeBy(48.hours)
        runCurrent()

        assertEquals(3, runs)
        assertEquals(listOf("IllegalStateException"), failures)
    }

    @Test
    fun `runs wait for the period between them`() = runTest {
        var runs = 0
        backgroundScope.repeatEvery(24.hours, {}) { runs++ }

        runCurrent()
        advanceTimeBy(23.hours)
        runCurrent()

        assertEquals(1, runs)
    }
}
