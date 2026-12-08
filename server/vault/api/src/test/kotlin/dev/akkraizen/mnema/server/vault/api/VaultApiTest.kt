package dev.akkraizen.mnema.server.vault.api

import dev.akkraizen.mnema.server.vault.data.ExposedAccountRepository
import dev.akkraizen.mnema.server.vault.data.ExposedDeviceRepository
import dev.akkraizen.mnema.server.vault.data.ExposedRecordRepository
import dev.akkraizen.mnema.server.vault.data.ExposedReminderRepository
import dev.akkraizen.mnema.server.vault.domain.ReminderService
import dev.akkraizen.mnema.server.vault.data.ExposedAttachmentRepository
import dev.akkraizen.mnema.server.vault.domain.AttachmentService
import dev.akkraizen.mnema.shared.protocol.AttachmentsResponse
import io.ktor.client.statement.readRawBytes
import dev.akkraizen.mnema.shared.protocol.ReminderRequest
import dev.akkraizen.mnema.shared.protocol.RemindersResponse
import dev.akkraizen.mnema.server.vault.data.SodiumSecrets
import dev.akkraizen.mnema.server.vault.data.VaultDatabase
import dev.akkraizen.mnema.server.vault.domain.AuthService
import dev.akkraizen.mnema.server.vault.domain.VaultService
import dev.akkraizen.mnema.shared.protocol.DeviceDto
import dev.akkraizen.mnema.shared.protocol.HeaderDto
import dev.akkraizen.mnema.shared.protocol.HeaderUpdate
import dev.akkraizen.mnema.shared.protocol.PreloginResponse
import dev.akkraizen.mnema.shared.protocol.ProtocolPaths
import dev.akkraizen.mnema.shared.protocol.PullResponse
import dev.akkraizen.mnema.shared.protocol.PushRequest
import dev.akkraizen.mnema.shared.protocol.PushResponse
import dev.akkraizen.mnema.shared.protocol.RecordChange
import dev.akkraizen.mnema.shared.protocol.SetupRequest
import dev.akkraizen.mnema.shared.protocol.SignInRequest
import dev.akkraizen.mnema.shared.protocol.SignInResponse
import dev.akkraizen.mnema.shared.protocol.WireBytes
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import java.util.UUID
import dev.akkraizen.mnema.server.vault.data.ExposedSecondFactorRepository
import dev.akkraizen.mnema.server.vault.domain.SecondFactorService
import dev.akkraizen.mnema.shared.protocol.ErrorResponse
import dev.akkraizen.mnema.shared.protocol.SecondFactorCode
import dev.akkraizen.mnema.shared.protocol.SecondFactorEnrollmentDto
import dev.akkraizen.mnema.shared.protocol.SecondFactorStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VaultApiTest {
    private val key = WireBytes.encode(ByteArray(32) { 9 })
    private val prelogin = PreloginResponse(WireBytes.encode(ByteArray(16) { 2 }), 3, 1024)

    private val codes = runBlocking { SodiumSecrets.initialize(opsLimit = 1UL, memLimitBytes = 8 * 1024 * 1024) }

    private fun ApplicationTestBuilder.vault(setupToken: String? = "setup-secret"): HttpClient {
        val database = VaultDatabase.connect("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "")
        val secrets = runBlocking { SodiumSecrets.initialize(opsLimit = 1UL, memLimitBytes = 8 * 1024 * 1024) }
        val accounts = ExposedAccountRepository(database)
        val devices = ExposedDeviceRepository(database)
        val clock = { System.currentTimeMillis() }
        val secondFactor = SecondFactorService(ExposedSecondFactorRepository(database), secrets, clock)
        application {
            vaultApi(
                AuthService(accounts, devices, devices, secrets, secrets, clock, secondFactor, setupToken),
                VaultService(accounts, ExposedRecordRepository(database), secrets, clock),
                ReminderService(ExposedReminderRepository(database), null, clock),
                secondFactor,
                AttachmentService(ExposedAttachmentRepository(database)),
                signInAttemptsPerMinute = 100,
            )
        }
        return createClient { install(ContentNegotiation) { json() } }
    }

    private suspend fun HttpClient.setup(): SignInResponse = post(ProtocolPaths.SETUP) {
        contentType(ContentType.Application.Json)
        setBody(SetupRequest("setup-secret", key, WireBytes.encode(byteArrayOf(1, 2)), prelogin, "Laptop"))
    }.body()

    @Test
    fun `setup, records and conflicts`() = testApplication {
        val client = vault()
        assertEquals(HttpStatusCode.PreconditionFailed, client.get(ProtocolPaths.PRELOGIN).status)
        val session = client.setup()
        val token = session.token!!
        assertEquals(prelogin, client.get(ProtocolPaths.PRELOGIN).body<PreloginResponse>())
        assertEquals(HttpStatusCode.Unauthorized, client.get(ProtocolPaths.HEADER).status)
        assertEquals(1, client.get(ProtocolPaths.HEADER) { bearerAuth(token) }.body<HeaderDto>().revision)

        val payload = WireBytes.encode(ByteArray(40) { 1 })
        val pushed = client.post(ProtocolPaths.RECORDS) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(PushRequest(listOf(RecordChange("r1", 1, 1, 0, false, payload))))
        }.body<PushResponse>()
        assertEquals(1, pushed.applied.single().revision)
        val stale = client.post(ProtocolPaths.RECORDS) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(PushRequest(listOf(RecordChange("r1", 1, 2, 0, false, payload))))
        }.body<PushResponse>()
        assertTrue(stale.applied.isEmpty())
        assertEquals("r1", stale.conflicts.single().id)
        val pulled = client.get(ProtocolPaths.RECORDS + "?since=0") { bearerAuth(token) }.body<PullResponse>()
        assertEquals(payload, pulled.records.single().payload)
        assertFalse(pulled.complete)
        assertEquals(HttpStatusCode.BadRequest, client.get(ProtocolPaths.RECORDS) { bearerAuth(token) }.status)
    }

    @Test
    fun `a second device needs approval and the header follows password changes`() = testApplication {
        val client = vault()
        val laptop = client.setup().token!!
        val signIn = SignInRequest(key, "Phone")
        val pending = client.post(ProtocolPaths.SESSIONS) {
            contentType(ContentType.Application.Json)
            setBody(signIn)
        }.body<SignInResponse>()
        assertFalse(pending.approved)
        val devices = client.get(ProtocolPaths.DEVICES) { bearerAuth(laptop) }.body<List<DeviceDto>>()
        assertEquals(listOf(true, false), devices.map { it.current })
        assertEquals(HttpStatusCode.NoContent, client.post(ProtocolPaths.deviceApproval(pending.deviceId)) { bearerAuth(laptop) }.status)
        val phone = client.post(ProtocolPaths.SESSIONS) {
            contentType(ContentType.Application.Json)
            setBody(signIn.copy(deviceId = pending.deviceId))
        }.body<SignInResponse>().token!!

        val newKey = WireBytes.encode(ByteArray(32) { 3 })
        val wrongKey = client.put(ProtocolPaths.HEADER) {
            bearerAuth(phone)
            contentType(ContentType.Application.Json)
            setBody(HeaderUpdate(WireBytes.encode(byteArrayOf(5)), 1, prelogin, currentAuthKey = newKey, newAuthKey = newKey))
        }
        assertEquals(HttpStatusCode.Unauthorized, wrongKey.status)
        val changed = client.put(ProtocolPaths.HEADER) {
            bearerAuth(phone)
            contentType(ContentType.Application.Json)
            setBody(HeaderUpdate(WireBytes.encode(byteArrayOf(5)), 1, prelogin, currentAuthKey = key, newAuthKey = newKey))
        }.body<HeaderDto>()
        assertEquals(2, changed.revision)
        val stale = client.put(ProtocolPaths.HEADER) {
            bearerAuth(laptop)
            contentType(ContentType.Application.Json)
            setBody(HeaderUpdate(WireBytes.encode(byteArrayOf(6)), 1, prelogin))
        }
        assertEquals(HttpStatusCode.Conflict, stale.status)
        assertEquals(HttpStatusCode.Unauthorized, client.post(ProtocolPaths.SESSIONS) {
            contentType(ContentType.Application.Json)
            setBody(signIn.copy(deviceId = pending.deviceId))
        }.status)

        assertEquals(HttpStatusCode.NoContent, client.delete(ProtocolPaths.device(pending.deviceId)) { bearerAuth(laptop) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get(ProtocolPaths.HEADER) { bearerAuth(phone) }.status)
        assertEquals(HttpStatusCode.NoContent, client.delete(ProtocolPaths.CURRENT_SESSION) { bearerAuth(laptop) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get(ProtocolPaths.HEADER) { bearerAuth(laptop) }.status)
    }

    @Test
    fun `attachments are opaque blobs behind the device token`() = testApplication {
        val client = vault()
        val token = client.setup().token!!
        val id = "cd".repeat(16)
        val blob = ByteArray(300_000) { (it % 251).toByte() }
        val stored = client.put(ProtocolPaths.attachment(id)) {
            bearerAuth(token)
            contentType(ContentType.Application.OctetStream)
            setBody(blob)
        }
        assertEquals(HttpStatusCode.NoContent, stored.status)
        assertEquals(listOf(id), client.get(ProtocolPaths.ATTACHMENTS) { bearerAuth(token) }.body<AttachmentsResponse>().ids)
        assertTrue(blob.contentEquals(client.get(ProtocolPaths.attachment(id)) { bearerAuth(token) }.readRawBytes()))
        val tooLarge = client.put(ProtocolPaths.attachment("ef".repeat(16))) {
            bearerAuth(token)
            contentType(ContentType.Application.OctetStream)
            setBody(ByteArray(AttachmentService.MAX_BYTES + 1))
        }
        assertEquals(HttpStatusCode.BadRequest, tooLarge.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get(ProtocolPaths.attachment(id)).status)
        assertEquals(HttpStatusCode.NoContent, client.delete(ProtocolPaths.attachment(id)) { bearerAuth(token) }.status)
        assertEquals(HttpStatusCode.NotFound, client.get(ProtocolPaths.attachment(id)) { bearerAuth(token) }.status)
    }

    @Test
    fun `reminders hold only an id and a time`() = testApplication {
        val client = vault()
        val token = client.setup().token!!
        val id = "ab".repeat(16)
        val due = System.currentTimeMillis() + 86_400_000
        val stored = client.put(ProtocolPaths.reminder(id)) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(ReminderRequest(due))
        }
        assertEquals(HttpStatusCode.NoContent, stored.status)
        assertEquals(listOf(id), client.get(ProtocolPaths.REMINDERS) { bearerAuth(token) }.body<RemindersResponse>().ids)
        assertEquals(HttpStatusCode.NoContent, client.delete(ProtocolPaths.reminder(id)) { bearerAuth(token) }.status)
        assertEquals(HttpStatusCode.NotFound, client.delete(ProtocolPaths.reminder(id)) { bearerAuth(token) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.get(ProtocolPaths.REMINDERS).status)
    }

    @Test
    fun `setup is closed without a token`() = testApplication {
        val client = vault(setupToken = null)
        val response = client.post(ProtocolPaths.SETUP) {
            contentType(ContentType.Application.Json)
            setBody(SetupRequest("", key, WireBytes.encode(byteArrayOf(1)), prelogin, "Laptop"))
        }
        assertEquals(HttpStatusCode.Forbidden, response.status)
    }

    @Test
    fun `an enabled second factor is required to sign in`() = testApplication {
        val client = vault()
        val token = client.setup().token!!
        val enrollment = client.post(ProtocolPaths.SECOND_FACTOR) { bearerAuth(token) }.body<SecondFactorEnrollmentDto>()
        assertEquals("SHA256", enrollment.algorithm)
        val secret = WireBytes.decode(enrollment.secret)
        val confirmed = client.post(ProtocolPaths.SECOND_FACTOR_CONFIRMATION) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(SecondFactorCode(codes.code(secret, System.currentTimeMillis() / 30_000 - 1)))
        }
        assertEquals(HttpStatusCode.NoContent, confirmed.status)
        assertTrue(client.get(ProtocolPaths.SECOND_FACTOR) { bearerAuth(token) }.body<SecondFactorStatus>().enabled)

        val withoutCode = client.post(ProtocolPaths.SESSIONS) {
            contentType(ContentType.Application.Json)
            setBody(SignInRequest(key, "Phone"))
        }
        assertEquals(HttpStatusCode.Unauthorized, withoutCode.status)
        assertEquals("second_factor_required", withoutCode.body<ErrorResponse>().code)

        val withCode = client.post(ProtocolPaths.SESSIONS) {
            contentType(ContentType.Application.Json)
            setBody(SignInRequest(key, "Phone", secondFactorCode = codes.code(secret, System.currentTimeMillis() / 30_000 + 1)))
        }
        assertEquals(HttpStatusCode.OK, withCode.status)
    }
}
