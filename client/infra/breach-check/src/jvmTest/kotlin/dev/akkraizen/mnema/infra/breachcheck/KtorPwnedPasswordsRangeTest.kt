package dev.akkraizen.mnema.infra.breachcheck

import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KtorPwnedPasswordsRangeTest {
    @Test
    fun `only the prefix is sent and padding lines are dropped`() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            requests += request.url.toString()
            assertEquals("true", request.headers["Add-Padding"])
            respond("1E4C9B93F3F0682250B6CF8331B7EE68FD8:9659365\r\n0000000000000000000000000000000000A:0\r\nbroken line\r\n")
        }
        val range = KtorPwnedPasswordsRange(HttpClient(engine))
        val result = range.suffixes("5BAA6")
        assertEquals(mapOf("1E4C9B93F3F0682250B6CF8331B7EE68FD8" to 9_659_365), result)
        assertEquals(listOf("https://api.pwnedpasswords.com/range/5BAA6"), requests)
    }

    @Test
    fun `errors become a breach check failure without details`() = runTest {
        val range = KtorPwnedPasswordsRange(HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }))
        assertFailsWith<BreachCheckUnavailable> { range.suffixes("5BAA6") }
        assertFailsWith<IllegalArgumentException> { range.suffixes("5baa6") }
        assertFailsWith<IllegalArgumentException> { range.suffixes("5BAA61") }
    }
}
