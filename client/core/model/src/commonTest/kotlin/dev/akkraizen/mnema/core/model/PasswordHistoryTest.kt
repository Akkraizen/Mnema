package dev.akkraizen.mnema.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PasswordHistoryTest {
    private fun texts(history: List<PasswordHistoryEntry>) = history.map { it.password.read { chars -> chars.concatToString() } }

    @Test
    fun `a changed password moves to the front of the history`() {
        val first = PasswordHistory.after(emptyList(), Secret.fromText("one"), Secret.fromText("two"), 10)
        assertEquals(listOf("one"), texts(first))
        assertEquals(10, first.single().replacedAtMillis)
        val second = PasswordHistory.after(first, Secret.fromText("two"), Secret.fromText("three"), 20)
        assertEquals(listOf("two", "one"), texts(second))
    }

    @Test
    fun `an unchanged, empty or missing password adds nothing`() {
        val start = listOf(PasswordHistoryEntry(Secret.fromText("old"), 1))
        assertEquals(listOf("old"), texts(PasswordHistory.after(start, Secret.fromText("same"), Secret.fromText("same"), 5)))
        assertEquals(listOf("old"), texts(PasswordHistory.after(start, null, Secret.fromText("new"), 5)))
        assertEquals(listOf("old"), texts(PasswordHistory.after(start, Secret.fromText(""), Secret.fromText("new"), 5)))
    }

    @Test
    fun `the history keeps the latest ten and copies its secrets`() {
        var history = emptyList<PasswordHistoryEntry>()
        for (n in 1..12) history = PasswordHistory.after(history, Secret.fromText("p$n"), Secret.fromText("p${n + 1}"), n.toLong())
        assertEquals(PasswordHistory.LIMIT, history.size)
        assertEquals("p12", texts(history).first())
        assertEquals("p3", texts(history).last())
        val source = Secret.fromText("kept")
        val copied = PasswordHistory.after(emptyList(), source, null, 1)
        source.wipe()
        assertTrue(!copied.single().password.isWiped)
    }

    @Test
    fun `a password used again is not listed twice`() {
        val start = listOf(PasswordHistoryEntry(Secret.fromText("a"), 1), PasswordHistoryEntry(Secret.fromText("b"), 2))
        assertEquals(listOf("a", "b"), texts(PasswordHistory.after(start, Secret.fromText("a"), Secret.fromText("c"), 3)))
    }
}
