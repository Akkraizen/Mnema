package dev.akkraizen.mnema.core.common

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextSearchTest {
    @Test
    fun `blank query matches everything`() {
        assertTrue(TextSearch.matches("", "anything"))
        assertTrue(TextSearch.matches("   ", listOf(null)))
    }

    @Test
    fun `every term must appear in some text ignoring case`() {
        assertTrue(TextSearch.matches("tele 7900", "Telegram main", "+79001234567"))
        assertFalse(TextSearch.matches("tele 7800", "Telegram main", "+79001234567"))
    }

    @Test
    fun `cyrillic is matched case insensitively`() {
        assertTrue(TextSearch.matches("ПОЧТА", "рабочая почта"))
    }

    @Test
    fun `missing texts are ignored`() {
        assertTrue(TextSearch.matches("bank", null, "Bank card"))
        assertFalse(TextSearch.matches("bank", null, null))
    }
}
