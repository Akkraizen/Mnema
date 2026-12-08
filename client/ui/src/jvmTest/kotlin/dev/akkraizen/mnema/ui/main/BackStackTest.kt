package dev.akkraizen.mnema.ui.main

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackStackTest {
    private val root = BackStack.of("list")

    @Test
    fun `back returns to the screen that opened the current one`() {
        val stack = root.navigate("audit").navigate("detail")

        assertEquals("audit", stack.back().current)
        assertEquals("list", stack.back().back().current)
    }

    @Test
    fun `back on the root stays on the root`() {
        assertFalse(root.canGoBack)
        assertEquals(root, root.back())
    }

    @Test
    fun `opening a screen already in the stack returns to it instead of growing`() {
        val stack = root.navigate("detail").navigate("graph").navigate("detail")

        assertEquals(listOf("list", "detail"), stack.entries)
    }

    @Test
    fun `reset keeps only the root`() {
        val stack = root.navigate("settings").navigate("sync").reset()

        assertEquals(listOf("list"), stack.entries)
    }

    @Test
    fun `left screens are the ones dropped by the transition`() {
        val stack = root.navigate("detail").navigate("editor")

        assertEquals(setOf("editor"), stack.leftBy(stack.back()))
        assertEquals(setOf("detail", "editor"), stack.leftBy(stack.reset()))
        assertEquals(emptySet(), stack.leftBy(stack.navigate("graph")))
    }

    @Test
    fun `direction follows the stack depth`() {
        val stack = root.navigate("detail")

        assertTrue(stack.isForwardTo(stack.navigate("editor")))
        assertFalse(stack.isForwardTo(stack.back()))
    }
}
