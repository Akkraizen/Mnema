package dev.akkraizen.mnema.presentation.items

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommandMatchTest {
    @Test
    fun `prefixes beat word starts, which beat substrings and scattered letters`() {
        val prefix = CommandMatch.score("git", "GitHub")!!
        val word = CommandMatch.score("hub", "Git hub")!!
        val inside = CommandMatch.score("hub", "GitHub")!!
        val scattered = CommandMatch.score("gthb", "GitHub")!!
        assertTrue(prefix > word && word > inside && inside > scattered)
        assertNull(CommandMatch.score("xyz", "GitHub"))
        assertEquals(0, CommandMatch.score("  ", "anything"))
    }

    @Test
    fun `ranking keeps the original order for equal scores and drops misses`() {
        val entries = listOf("Почта", "Пароль от почты", "Банк", "Почтовый ящик")
        assertEquals(listOf("Почта", "Почтовый ящик", "Пароль от почты"), CommandMatch.rank("почт", entries) { listOf(it) })
        assertEquals(entries, CommandMatch.rank("", entries) { listOf(it) })
    }

    @Test
    fun `later texts of an entry count a little less than its title`() {
        val entries = listOf("a" to "mail.example.test", "mail" to "")
        assertEquals(listOf("mail" to "", "a" to "mail.example.test"), CommandMatch.rank("mail", entries) { listOf(it.first, it.second) })
    }
}
