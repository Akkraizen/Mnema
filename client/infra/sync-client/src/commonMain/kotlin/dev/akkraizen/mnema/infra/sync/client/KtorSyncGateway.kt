package dev.akkraizen.mnema.infra.sync.client

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.sync.HeaderReplacement
import dev.akkraizen.mnema.core.sync.RecordUpload
import dev.akkraizen.mnema.core.sync.RemoteDevice
import dev.akkraizen.mnema.core.sync.RemoteHeader
import dev.akkraizen.mnema.core.sync.RemotePrelogin
import dev.akkraizen.mnema.core.sync.RemotePull
import dev.akkraizen.mnema.core.sync.RemotePush
import dev.akkraizen.mnema.core.sync.RemoteRecord
import dev.akkraizen.mnema.core.sync.RemoteSecondFactor
import dev.akkraizen.mnema.core.sync.SignInResult
import dev.akkraizen.mnema.core.sync.SyncException
import dev.akkraizen.mnema.core.sync.SyncGateway
import dev.akkraizen.mnema.shared.protocol.AttachmentsResponse
import dev.akkraizen.mnema.shared.protocol.DeviceDto
import dev.akkraizen.mnema.shared.protocol.ErrorResponse
import dev.akkraizen.mnema.shared.protocol.HeaderDto
import dev.akkraizen.mnema.shared.protocol.HeaderUpdate
import dev.akkraizen.mnema.shared.protocol.PreloginResponse
import dev.akkraizen.mnema.shared.protocol.ProtocolLimits
import dev.akkraizen.mnema.shared.protocol.ProtocolPaths
import dev.akkraizen.mnema.shared.protocol.PullResponse
import dev.akkraizen.mnema.shared.protocol.PushRequest
import dev.akkraizen.mnema.shared.protocol.PushResponse
import dev.akkraizen.mnema.shared.protocol.RecordChange
import dev.akkraizen.mnema.shared.protocol.RecordDto
import dev.akkraizen.mnema.shared.protocol.ReminderRequest
import dev.akkraizen.mnema.shared.protocol.RemindersResponse
import dev.akkraizen.mnema.shared.protocol.SecondFactorCode
import dev.akkraizen.mnema.shared.protocol.SecondFactorEnrollmentDto
import dev.akkraizen.mnema.shared.protocol.SecondFactorStatus
import dev.akkraizen.mnema.shared.protocol.SetupRequest
import dev.akkraizen.mnema.shared.protocol.SignInRequest
import dev.akkraizen.mnema.shared.protocol.SignInResponse
import dev.akkraizen.mnema.shared.protocol.WireBytes
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

class KtorSyncGateway(client: HttpClient) : SyncGateway {
    private val http = client.config {
        expectSuccess = false
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    override suspend fun prelogin(server: String): RemotePrelogin = call(server, HttpMethod.Get, ProtocolPaths.PRELOGIN) {
        it.body<PreloginResponse>().toRemote()
    }

    override suspend fun setup(
        server: String,
        setupToken: String,
        authKey: SecretBytes,
        header: ByteArray,
        prelogin: RemotePrelogin,
        deviceName: String,
    ): SignInResult {
        val request = SetupRequest(setupToken, authKey.read(WireBytes::encode), WireBytes.encode(header), prelogin.toDto(), deviceName)
        return call(server, HttpMethod.Post, ProtocolPaths.SETUP, body = request) { it.body<SignInResponse>().toResult() }
    }

    override suspend fun signIn(server: String, authKey: SecretBytes, deviceName: String, deviceId: String?, secondFactorCode: String?): SignInResult {
        val request = SignInRequest(authKey.read(WireBytes::encode), deviceName, deviceId, secondFactorCode)
        return call(server, HttpMethod.Post, ProtocolPaths.SESSIONS, body = request) { it.body<SignInResponse>().toResult() }
    }

    override suspend fun secondFactorEnabled(server: String, token: String): Boolean =
        call(server, HttpMethod.Get, ProtocolPaths.SECOND_FACTOR, token) { it.body<SecondFactorStatus>().enabled }

    override suspend fun beginSecondFactor(server: String, token: String): RemoteSecondFactor =
        call(server, HttpMethod.Post, ProtocolPaths.SECOND_FACTOR, token) { response ->
            val dto = response.body<SecondFactorEnrollmentDto>()
            RemoteSecondFactor(SecretBytes.takeOwnership(decode(dto.secret)), dto.algorithm, dto.digits, dto.periodSeconds)
        }

    override suspend fun confirmSecondFactor(server: String, token: String, code: String) =
        call(server, HttpMethod.Post, ProtocolPaths.SECOND_FACTOR_CONFIRMATION, token, SecondFactorCode(code)) { }

    override suspend fun disableSecondFactor(server: String, token: String, code: String) =
        call(server, HttpMethod.Post, ProtocolPaths.SECOND_FACTOR_REMOVAL, token, SecondFactorCode(code)) { }

    override suspend fun signOut(server: String, token: String) =
        call(server, HttpMethod.Delete, ProtocolPaths.CURRENT_SESSION, token) { }

    override suspend fun devices(server: String, token: String): List<RemoteDevice> =
        call(server, HttpMethod.Get, ProtocolPaths.DEVICES, token) { response ->
            response.body<List<DeviceDto>>().map { RemoteDevice(it.id, it.name, it.approved, it.createdAtMillis, it.lastSeenAtMillis, it.current) }
        }

    override suspend fun approve(server: String, token: String, deviceId: String) =
        call(server, HttpMethod.Post, ProtocolPaths.deviceApproval(deviceId.pathSafe()), token) { }

    override suspend fun revoke(server: String, token: String, deviceId: String) =
        call(server, HttpMethod.Delete, ProtocolPaths.device(deviceId.pathSafe()), token) { }

    override suspend fun header(server: String, token: String): RemoteHeader =
        call(server, HttpMethod.Get, ProtocolPaths.HEADER, token) { response ->
            val dto = response.body<HeaderDto>()
            RemoteHeader(decode(dto.header), dto.revision)
        }

    override suspend fun replaceHeader(server: String, token: String, replacement: HeaderReplacement): Long {
        val update = HeaderUpdate(
            header = WireBytes.encode(replacement.content),
            baseRevision = replacement.baseRevision,
            prelogin = replacement.prelogin.toDto(),
            currentAuthKey = replacement.currentAuthKey?.read(WireBytes::encode),
            newAuthKey = replacement.newAuthKey?.read(WireBytes::encode),
        )
        return call(server, HttpMethod.Put, ProtocolPaths.HEADER, token, update) { it.body<HeaderDto>().revision }
    }

    override suspend fun pull(server: String, token: String, since: Long): RemotePull =
        call(server, HttpMethod.Get, "${ProtocolPaths.RECORDS}?${ProtocolPaths.SINCE}=$since", token) { response ->
            val dto = response.body<PullResponse>()
            RemotePull(dto.records.map { it.toRemote() }, dto.revision, dto.complete, hasMore = dto.records.size >= ProtocolLimits.MAX_PULL_RECORDS)
        }

    override suspend fun push(server: String, token: String, uploads: List<RecordUpload>): RemotePush {
        val request = PushRequest(uploads.map { RecordChange(it.id.toString(), it.kind.code, it.version, it.baseRevision, it.deleted, it.payload?.let(WireBytes::encode)) })
        return call(server, HttpMethod.Post, ProtocolPaths.RECORDS, token, request) { response ->
            val dto = response.body<PushResponse>()
            RemotePush(dto.applied.associate { recordId(it.id) to it.revision }, dto.conflicts.map { it.toRemote() })
        }
    }

    override suspend fun reminders(server: String, token: String): Set<String> =
        call(server, HttpMethod.Get, ProtocolPaths.REMINDERS, token) { it.body<RemindersResponse>().ids.toSet() }

    override suspend fun putReminder(server: String, token: String, id: String, dueAtMillis: Long) =
        call(server, HttpMethod.Put, ProtocolPaths.reminder(id.pathSafe()), token, ReminderRequest(dueAtMillis)) { }

    override suspend fun deleteReminder(server: String, token: String, id: String) =
        call(server, HttpMethod.Delete, ProtocolPaths.reminder(id.pathSafe()), token) { }

    override suspend fun attachments(server: String, token: String): Set<String> =
        call(server, HttpMethod.Get, ProtocolPaths.ATTACHMENTS, token) { it.body<AttachmentsResponse>().ids.toSet() }

    override suspend fun putAttachment(server: String, token: String, id: String, blob: ByteArray) =
        call(server, HttpMethod.Put, ProtocolPaths.attachment(id.pathSafe()), token, blob) { }

    override suspend fun attachment(server: String, token: String, id: String): ByteArray =
        call(server, HttpMethod.Get, ProtocolPaths.attachment(id.pathSafe()), token) { response ->
            response.body<ByteArray>().also { if (it.size > ProtocolLimits.MAX_ATTACHMENT_BYTES) throw SyncException.Rejected() }
        }

    override suspend fun deleteAttachment(server: String, token: String, id: String) =
        call(server, HttpMethod.Delete, ProtocolPaths.attachment(id.pathSafe()), token) { }

    private suspend fun <T> call(
        server: String,
        method: HttpMethod,
        path: String,
        token: String? = null,
        body: Any? = null,
        read: suspend (HttpResponse) -> T,
    ): T {
        val response = try {
            http.request(server + path) {
                this.method = method
                token?.let { bearerAuth(it) }
                body?.let { attach(it) }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw SyncException.Unreachable()
        }
        if (!response.status.isSuccess()) throw failure(response)
        return try {
            read(response)
        } catch (error: CancellationException) {
            throw error
        } catch (error: SyncException) {
            throw error
        } catch (error: Exception) {
            throw SyncException.Rejected()
        }
    }

    private fun HttpRequestBuilder.attach(body: Any) {
        contentType(if (body is ByteArray) ContentType.Application.OctetStream else ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun failure(response: HttpResponse): SyncException {
        val code = try {
            response.body<ErrorResponse>().code
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            null
        }
        return when (response.status) {
            HttpStatusCode.Unauthorized -> when (code) {
                SECOND_FACTOR_REQUIRED -> SyncException.SecondFactorRequired()
                SECOND_FACTOR_INVALID -> SyncException.SecondFactorInvalid()
                else -> SyncException.Unauthorized()
            }
            HttpStatusCode.Forbidden -> SyncException.Forbidden()
            HttpStatusCode.PreconditionFailed -> SyncException.NotSetUp()
            HttpStatusCode.Conflict -> if (code == STALE_HEADER) SyncException.StaleHeader() else SyncException.AlreadySetUp()
            HttpStatusCode.TooManyRequests, HttpStatusCode.BadGateway, HttpStatusCode.ServiceUnavailable, HttpStatusCode.GatewayTimeout -> SyncException.Unreachable()
            else -> SyncException.Rejected()
        }
    }

    private fun RecordDto.toRemote() = RemoteRecord(
        id = recordId(id),
        kind = try {
            RecordKind.fromCode(kind)
        } catch (error: IllegalArgumentException) {
            throw SyncException.Rejected()
        },
        version = version,
        revision = revision,
        deleted = deleted,
        payload = payload?.let(::decode),
    )

    private fun recordId(text: String): RecordId = try {
        RecordId.parse(text)
    } catch (error: IllegalArgumentException) {
        throw SyncException.Rejected()
    }

    private fun decode(text: String): ByteArray = try {
        WireBytes.decode(text)
    } catch (error: IllegalArgumentException) {
        throw SyncException.Rejected()
    }

    private fun PreloginResponse.toRemote() = RemotePrelogin(decode(salt), opsLimit, memLimitBytes)

    private fun RemotePrelogin.toDto() = PreloginResponse(WireBytes.encode(salt), opsLimit, memLimitBytes)

    private fun SignInResponse.toResult() = SignInResult(deviceId, if (approved) token ?: throw SyncException.Rejected() else null)

    private fun String.pathSafe(): String {
        if (isEmpty() || any { !it.isLetterOrDigit() && it != '-' }) throw SyncException.Rejected()
        return this
    }

    private companion object {
        const val STALE_HEADER = "stale_header"
        const val SECOND_FACTOR_REQUIRED = "second_factor_required"
        const val SECOND_FACTOR_INVALID = "second_factor_invalid"
    }
}
