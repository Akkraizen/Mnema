package dev.akkraizen.mnema.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonogramTest {
    @Test
    fun `the letter comes from the registrable name of the domain`() {
        assertEquals("G", Monogram.letters("mail.github.test"))
        assertEquals("B", Monogram.letters("bank.co.uk"))
        assertEquals("E", Monogram.letters("example.test"))
        assertEquals("L", Monogram.letters("localhost"))
        assertEquals("?", Monogram.letters(""))
    }

    @Test
    fun `subdomains of one site share a stable hue`() {
        assertEquals(Monogram.hue("github.test"), Monogram.hue("gist.github.test"))
        val hue = Monogram.hue("example.test")
        assertTrue(hue in 0f..359f)
        assertEquals(hue, Monogram.hue("example.test"))
    }
}
