package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.CalendarDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmergencyKitTest {
    private val text = EmergencyKitText(
        title = "Kit <1>",
        introduction = "Keep it safe",
        createdLabel = "Created",
        recoveryKeyLabel = "Recovery key",
        serverLabel = "Server",
        serverMissing = "No server",
        passwordLabel = "Master password",
        stepsTitle = "Steps",
        steps = listOf("Install", "Restore & sync"),
        warning = "Do not photograph",
    )

    @Test
    fun `the kit holds the key, the server and the steps, escaped and without external resources`() {
        val key = "AAAA-BBBB-CCCC-DDDD-EEEE-FFFF"
        val html = EmergencyKit.render(text, key, "https://vault.example.test\"><script>", CalendarDate(2026, 12, 5))
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue("<div>AAAA-BBBB-CCCC-DDDD</div><div>EEEE-FFFF</div>" in html)
        assertTrue("Kit &lt;1&gt;" in html)
        assertTrue("https://vault.example.test&quot;&gt;&lt;script&gt;" in html)
        assertTrue("<li>Restore &amp; sync</li>" in html)
        assertTrue("05.12.2026" in html)
        assertFalse("<script" in html)
        assertFalse("src=" in html || "href=" in html || "url(" in html)
    }

    @Test
    fun `a kit without a server leaves a line to fill in`() {
        val html = EmergencyKit.render(text, "AAAA", null, CalendarDate(2026, 12, 5))
        assertTrue("<div class=\"blank\">No server</div>" in html)
        assertEquals("&amp;&lt;&gt;&quot;&#39;", EmergencyKit.escape("&<>\"'"))
    }
}
