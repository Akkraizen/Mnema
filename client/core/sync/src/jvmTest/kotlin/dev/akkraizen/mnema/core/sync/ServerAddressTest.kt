package dev.akkraizen.mnema.core.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerAddressTest {
    @Test
    fun `only https is accepted outside the local machine`() {
        assertEquals("https://vault.example.test", ServerAddress.normalize(" https://vault.example.test/ "))
        assertEquals("https://example.test/mnema", ServerAddress.normalize("https://example.test/mnema"))
        assertEquals("http://localhost:8080", ServerAddress.normalize("http://localhost:8080"))
        assertNull(ServerAddress.normalize("http://vault.example.test"))
        assertNull(ServerAddress.normalize("vault.example.test"))
        assertNull(ServerAddress.normalize("https://"))
        assertNull(ServerAddress.normalize("https://user@example.test"))
    }
}
