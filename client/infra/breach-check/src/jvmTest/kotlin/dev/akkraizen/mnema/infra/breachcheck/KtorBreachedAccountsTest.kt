package dev.akkraizen.mnema.infra.breachcheck

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.BreachKeyRejected
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KtorBreachedAccountsTest {
    private fun key() = SecretChars.copyOf("test-key".toCharArray())

    @Test
    fun `breaches are read with the key header and an encoded address`() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            requests += request.url.toString()
            assertEquals("test-key", request.headers["hibp-api-key"])
            assertEquals("Mnema", request.headers[HttpHeaders.UserAgent])
            respond("""[{"Name":"Adobe","Title":"Adobe","BreachDate":"2013-10-04","DataClasses":["Email addresses"]},{"Name":"NoTitle"},{"Title":"no name"}]""")
        }
        val result = KtorBreachedAccounts(HttpClient(engine)).breaches(key(), "owner+tag@example.test")
        assertEquals(listOf(AccountBreach("Adobe", "Adobe", "2013-10-04"), AccountBreach("NoTitle", "NoTitle", "")), result)
        assertEquals(listOf("https://haveibeenpwned.com/api/v3/breachedaccount/owner+tag@example.test?truncateResponse=false"), requests)
    }

    @Test
    fun `not found means no breaches and a rate limit is waited out`() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            if (calls == 1) respond("", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "2")) else respondError(HttpStatusCode.NotFound)
        }
        assertTrue(KtorBreachedAccounts(HttpClient(engine)).breaches(key(), "owner@example.test").isEmpty())
        assertEquals(2, calls)
    }

    @Test
    fun `a refused key, an endless rate limit and other errors are reported without details`() = runTest {
        val refused = KtorBreachedAccounts(HttpClient(MockEngine { respondError(HttpStatusCode.Unauthorized) }))
        assertFailsWith<BreachKeyRejected> { refused.verify(key()) }
        val limited = KtorBreachedAccounts(HttpClient(MockEngine { respond("", HttpStatusCode.TooManyRequests) }), maxRetryDelayMillis = 10)
        assertFailsWith<BreachCheckUnavailable> { limited.breaches(key(), "owner@example.test") }
        val broken = KtorBreachedAccounts(HttpClient(MockEngine { respond("not json") }))
        assertFailsWith<BreachCheckUnavailable> { broken.breaches(key(), "owner@example.test") }
        val down = KtorBreachedAccounts(HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }))
        assertFailsWith<BreachCheckUnavailable> { down.verify(key()) }
    }
}
