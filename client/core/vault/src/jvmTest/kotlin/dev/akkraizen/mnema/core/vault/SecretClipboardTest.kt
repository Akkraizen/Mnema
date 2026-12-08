package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.testing.FakeClipboard
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SecretClipboardTest {
    private val clipboard = FakeClipboard()

    @Test
    fun `a copied secret is cleared after 45 seconds`() = runTest {
        val guard = SecretClipboard(clipboard, backgroundScope)
        guard.copy("secret".toCharArray())
        assertEquals("secret", clipboard.content)
        assertEquals(1, clipboard.sensitiveCopies)
        advanceTimeBy(44_999)
        runCurrent()
        assertEquals("secret", clipboard.content)
        advanceTimeBy(2)
        runCurrent()
        assertNull(clipboard.content)
    }

    @Test
    fun `something the user copied afterwards is left alone`() = runTest {
        val guard = SecretClipboard(clipboard, backgroundScope)
        guard.copy("secret".toCharArray())
        clipboard.content = "user text"
        advanceTimeBy(45_001)
        runCurrent()
        assertEquals("user text", clipboard.content)
    }

    @Test
    fun `an unreadable clipboard is cleared to be safe`() = runTest {
        clipboard.readable = false
        val guard = SecretClipboard(clipboard, backgroundScope)
        guard.copy("secret".toCharArray())
        clipboard.content = "maybe ours"
        advanceTimeBy(45_001)
        runCurrent()
        assertNull(clipboard.content)
    }

    @Test
    fun `a second copy restarts the timer and clear now empties it at once`() = runTest {
        val guard = SecretClipboard(clipboard, backgroundScope)
        guard.copy("first".toCharArray())
        advanceTimeBy(30_000)
        guard.copy("second".toCharArray())
        advanceTimeBy(30_000)
        runCurrent()
        assertEquals("second", clipboard.content)
        guard.clearNow()
        assertNull(clipboard.content)
    }

    @Test
    fun `the hold is reported from the copy until it is cleared`() = runTest {
        val guard = SecretClipboard(clipboard, backgroundScope)
        assertNull(guard.held.value)
        guard.copy("one".toCharArray())
        assertEquals(1L, guard.held.value)
        guard.copy("two".toCharArray())
        assertEquals(2L, guard.held.value)
        advanceTimeBy(45_001)
        runCurrent()
        assertNull(guard.held.value)
        guard.copy("three".toCharArray())
        guard.clearNow()
        assertNull(guard.held.value)
    }
}
