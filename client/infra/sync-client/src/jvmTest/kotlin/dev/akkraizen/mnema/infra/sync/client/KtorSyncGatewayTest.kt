package dev.akkraizen.mnema.infra.sync.client

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.sync.RecordUpload
import dev.akkraizen.mnema.core.sync.SyncException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KtorSyncGatewayTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val id = "00112233-4455-6677-8899-aabbccddeeff"
    private val requests = mutableListOf<String>()

    private fun gateway(status: HttpStatusCode = HttpStatusCode.OK, body: String) = KtorSyncGateway(
        HttpClient(MockEngine { request ->
            requests += "${request.method.value} ${request.url.encodedPathAndQuery} ${request.headers[HttpHeaders.Authorization]} ${request.body.toByteArray().decodeToString()}"
            respond(body, status, json)
        }),
    )

    @Test
    fun `records are pulled with the cursor and the token`() = runTest {
        val body = "{\"records\":[{\"id\":\"$id\",\"kind\":1,\"version\":2,\"revision\":7,\"deleted\":false,\"payload\":\"AAEC\"}],\"revision\":7,\"complete\":false}"
        val pull = gateway(body = body).pull("https://vault.test", "token", 3)
        assertEquals("GET /v1/records?since=3 Bearer token ", requests.single())
        val record = pull.records.single()
        assertEquals(RecordKind.ITEM, record.kind)
        assertEquals(RecordId.parse(id), record.id)
        assertEquals(3, record.payload!!.size)
        assertEquals(false, pull.hasMore)
    }

    @Test
    fun `a push sends base revisions and reads conflicts`() = runTest {
        val body = "{\"applied\":[],\"conflicts\":[{\"id\":\"$id\",\"kind\":1,\"version\":4,\"revision\":9,\"deleted\":true}],\"revision\":9}"
        val upload = RecordUpload(RecordId.parse(id), RecordKind.ITEM, 3, 5, deleted = false, payload = byteArrayOf(1))
        val result = gateway(body = body).push("https://vault.test", "token", listOf(upload))
        assertTrue(requests.single().contains("\"baseRevision\":5"))
        assertTrue(result.applied.isEmpty())
        assertNull(result.conflicts.single().payload)
    }

    @Test
    fun `a pending sign in carries no token`() = runTest {
        val result = gateway(body = "{\"deviceId\":\"abc\",\"approved\":false}").signIn("https://vault.test", SecretBytes.copyOf(ByteArray(32)), "Phone", null, null)
        assertEquals("abc", result.deviceId)
        assertNull(result.token)
    }

    @Test
    fun `server errors become sync exceptions`() = runTest {
        assertFailsWith<SyncException.Unauthorized> { gateway(HttpStatusCode.Unauthorized, "{\"code\":\"unauthorized\"}").header("https://vault.test", "t") }
        assertFailsWith<SyncException.StaleHeader> {
            gateway(HttpStatusCode.Conflict, "{\"code\":\"stale_header\"}").devices("https://vault.test", "t")
        }
        assertFailsWith<SyncException.NotSetUp> { gateway(HttpStatusCode.PreconditionFailed, "{}").prelogin("https://vault.test") }
        assertFailsWith<SyncException.Rejected> { gateway(body = "not json").prelogin("https://vault.test") }
        assertFailsWith<SyncException.Rejected> { gateway(body = "{}").approve("https://vault.test", "t", "../admin") }
        val offline = KtorSyncGateway(HttpClient(MockEngine { throw IllegalStateException("offline") }))
        assertFailsWith<SyncException.Unreachable> { offline.prelogin("https://vault.test") }
    }

    @Test
    fun `second factor codes travel in the sign in and its errors are told apart`() = runTest {
        gateway(body = "{\"deviceId\":\"abc\",\"approved\":false}").signIn("https://vault.test", SecretBytes.copyOf(ByteArray(32)), "Phone", null, "123456")
        assertTrue(requests.single().contains("\"secondFactorCode\":\"123456\""))
        assertFailsWith<SyncException.SecondFactorRequired> {
            gateway(HttpStatusCode.Unauthorized, "{\"code\":\"second_factor_required\"}").signIn("https://vault.test", SecretBytes.copyOf(ByteArray(32)), "Phone", null, null)
        }
        assertFailsWith<SyncException.SecondFactorInvalid> {
            gateway(HttpStatusCode.Unauthorized, "{\"code\":\"second_factor_invalid\"}").confirmSecondFactor("https://vault.test", "t", "000000")
        }
        val enrollment = gateway(body = "{\"secret\":\"AAEC\",\"algorithm\":\"SHA256\",\"digits\":6,\"periodSeconds\":30}").beginSecondFactor("https://vault.test", "t")
        assertEquals(3, enrollment.secret.size)
        assertEquals("SHA256", enrollment.algorithm)
    }

    @Test
    fun `attachments travel as raw bytes under their id`() = runTest {
        val blobId = "0123456789abcdef0123456789abcdef"
        val seen = mutableListOf<String>()
        val gateway = KtorSyncGateway(
            HttpClient(MockEngine { request ->
                seen += "${request.method.value} ${request.url.encodedPath} ${request.body.contentType} ${request.body.toByteArray().size}"
                when (request.method.value) {
                    "GET" -> if (request.url.encodedPath.endsWith(blobId)) {
                        respond(byteArrayOf(7, 8, 9), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/octet-stream"))
                    } else {
                        respond("{\"ids\":[\"$blobId\"]}", HttpStatusCode.OK, json)
                    }
                    else -> respond("", HttpStatusCode.NoContent)
                }
            }),
        )
        assertEquals(setOf(blobId), gateway.attachments("https://vault.test", "t"))
        gateway.putAttachment("https://vault.test", "t", blobId, byteArrayOf(1, 2, 3, 4))
        assertEquals(listOf<Byte>(7, 8, 9), gateway.attachment("https://vault.test", "t", blobId).toList())
        gateway.deleteAttachment("https://vault.test", "t", blobId)
        assertEquals("PUT /v1/attachments/$blobId application/octet-stream 4", seen[1])
        assertTrue(seen[3].startsWith("DELETE /v1/attachments/$blobId "))
        assertFailsWith<SyncException.Rejected> { gateway.attachment("https://vault.test", "t", "../header") }
    }
}
