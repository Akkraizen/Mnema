package dev.akkraizen.mnema.infra.emailaliases

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.rotation.EmailAliasException
import dev.akkraizen.mnema.core.rotation.EmailAliasService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KtorEmailAliasGatewayTest {
    private fun key() = SecretChars.copyOf("generated-api-key".toCharArray())

    @Test
    fun `simplelogin gets the key in its own header and returns the new address`() = runTest {
        val seen = mutableListOf<String>()
        val engine = MockEngine { request ->
            seen += "${request.method.value} ${request.url}"
            assertEquals("generated-api-key", request.headers["Authentication"])
            assertEquals(null, request.headers["Authorization"])
            if (request.url.encodedPath.endsWith("user_info")) respond("{\"name\":\"owner\"}")
            else respond("{\"id\":1,\"email\":\"random.word@simplelogin.test\",\"note\":null}", HttpStatusCode.Created)
        }
        val gateway = KtorEmailAliasGateway(HttpClient(engine), simpleLoginUrl = "https://sl.example.test")
        gateway.verify(EmailAliasService.SIMPLE_LOGIN, key())
        assertEquals("random.word@simplelogin.test", gateway.create(EmailAliasService.SIMPLE_LOGIN, key(), ""))
        assertEquals(listOf("GET https://sl.example.test/api/user_info", "POST https://sl.example.test/api/alias/random/new"), seen)
    }

    @Test
    fun `addy gets a bearer token and the chosen domain`() = runTest {
        val engine = MockEngine { request ->
            assertEquals("Bearer generated-api-key", request.headers["Authorization"])
            assertEquals("XMLHttpRequest", request.headers["X-Requested-With"])
            assertEquals("{\"domain\":\"anonaddy.me\",\"format\":\"random_characters\"}", (request.body as TextContent).text)
            respond("{\"data\":{\"id\":\"x\",\"email\":\"abc123@anonaddy.me\"}}", HttpStatusCode.Created)
        }
        val gateway = KtorEmailAliasGateway(HttpClient(engine), addyUrl = "https://addy.example.test")
        assertEquals("abc123@anonaddy.me", gateway.create(EmailAliasService.ADDY, key(), "anonaddy.me"))
    }

    @Test
    fun `failures are reported without the provider's text`() = runTest {
        var status = HttpStatusCode.Unauthorized
        val gateway = KtorEmailAliasGateway(HttpClient(MockEngine { respondError(status, "{\"error\":\"secret detail\"}") }))
        assertFailsWith<EmailAliasException.InvalidKey> { gateway.verify(EmailAliasService.ADDY, key()) }
        status = HttpStatusCode.Forbidden
        assertFailsWith<EmailAliasException.Refused> { gateway.create(EmailAliasService.SIMPLE_LOGIN, key(), "") }
        status = HttpStatusCode.BadGateway
        assertFailsWith<EmailAliasException.Unavailable> { gateway.create(EmailAliasService.SIMPLE_LOGIN, key(), "") }
        val broken = KtorEmailAliasGateway(HttpClient(MockEngine { respond("{\"data\":{}}", HttpStatusCode.Created) }))
        assertFailsWith<EmailAliasException.Refused> { broken.create(EmailAliasService.ADDY, key(), "anonaddy.me") }
        val offline = KtorEmailAliasGateway(HttpClient(MockEngine { throw java.io.IOException("offline") }))
        assertFailsWith<EmailAliasException.Unavailable> { offline.verify(EmailAliasService.SIMPLE_LOGIN, key()) }
    }
}
