package dev.akkraizen.mnema.server.vault.api

import dev.akkraizen.mnema.server.vault.domain.AppError
import dev.akkraizen.mnema.server.vault.domain.AttachmentService
import dev.akkraizen.mnema.shared.protocol.AttachmentsResponse
import io.ktor.http.ContentType
import io.ktor.server.request.contentLength
import io.ktor.server.response.respondBytes
import dev.akkraizen.mnema.server.vault.domain.AuthService
import dev.akkraizen.mnema.server.vault.domain.ReminderService
import dev.akkraizen.mnema.server.vault.domain.SecondFactorService
import dev.akkraizen.mnema.shared.protocol.SecondFactorCode
import dev.akkraizen.mnema.shared.protocol.SecondFactorEnrollmentDto
import dev.akkraizen.mnema.shared.protocol.SecondFactorStatus
import dev.akkraizen.mnema.shared.protocol.ReminderRequest
import dev.akkraizen.mnema.shared.protocol.RemindersResponse
import dev.akkraizen.mnema.server.vault.domain.SignInOutcome
import dev.akkraizen.mnema.server.vault.domain.VaultService
import dev.akkraizen.mnema.shared.protocol.AppliedChange
import dev.akkraizen.mnema.shared.protocol.ErrorResponse
import dev.akkraizen.mnema.shared.protocol.HeaderDto
import dev.akkraizen.mnema.shared.protocol.HeaderUpdate
import dev.akkraizen.mnema.shared.protocol.ProtocolLimits
import dev.akkraizen.mnema.shared.protocol.ProtocolPaths
import dev.akkraizen.mnema.shared.protocol.PullResponse
import dev.akkraizen.mnema.shared.protocol.PushRequest
import dev.akkraizen.mnema.shared.protocol.PushResponse
import dev.akkraizen.mnema.shared.protocol.SetupRequest
import dev.akkraizen.mnema.shared.protocol.SignInRequest
import dev.akkraizen.mnema.shared.protocol.SignInResponse
import dev.akkraizen.mnema.shared.protocol.WireBytes
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.bearer
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.minutes

private const val DEVICE_AUTH = "device"
private const val SECOND_FACTOR_ALGORITHM = "SHA256"
private val SIGN_IN_LIMIT = RateLimitName("sign-in")

fun Application.vaultApi(
    auth: AuthService,
    vault: VaultService,
    reminders: ReminderService,
    secondFactor: SecondFactorService,
    attachments: AttachmentService,
    signInAttemptsPerMinute: Int = 10,
) {
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    install(StatusPages) {
        exception<AppError> { call, error -> call.respond(error.status(), ErrorResponse(error.code)) }
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, ErrorResponse("invalid")) }
    }
    install(RateLimit) {
        register(SIGN_IN_LIMIT) {
            rateLimiter(limit = signInAttemptsPerMinute, refillPeriod = 1.minutes)
            requestKey { call -> call.request.origin.remoteAddress }
        }
    }
    install(Authentication) {
        bearer(DEVICE_AUTH) {
            authenticate { credential ->
                try {
                    DevicePrincipal(auth.authenticate(credential.token), credential.token)
                } catch (error: AppError.Unauthorized) {
                    null
                }
            }
        }
    }
    routing {
        get(ProtocolPaths.PRELOGIN) { call.respond(vault.prelogin().toDto()) }
        rateLimit(SIGN_IN_LIMIT) {
            post(ProtocolPaths.SETUP) {
                val request = call.receive<SetupRequest>()
                val outcome = auth.setup(request.setupToken, bytes(request.authKey), bytes(request.header), request.prelogin.toDomain(), request.deviceName)
                call.respond(SignInResponse(outcome.deviceId, approved = true, token = outcome.token))
            }
            post(ProtocolPaths.SESSIONS) {
                val request = call.receive<SignInRequest>()
                val response = when (val outcome = auth.signIn(bytes(request.authKey), request.deviceName, request.deviceId, request.secondFactorCode)) {
                    is SignInOutcome.Approved -> SignInResponse(outcome.deviceId, approved = true, token = outcome.token)
                    is SignInOutcome.Pending -> SignInResponse(outcome.deviceId, approved = false)
                }
                call.respond(response)
            }
            authenticate(DEVICE_AUTH) {
                secondFactorRoutes(secondFactor)
            }
        }
        authenticate(DEVICE_AUTH) {
            deviceRoutes(auth, vault)
            reminderRoutes(reminders)
            attachmentRoutes(attachments)
            get(ProtocolPaths.SECOND_FACTOR) { call.respond(SecondFactorStatus(secondFactor.enabled())) }
        }
    }
}

private fun Route.deviceRoutes(auth: AuthService, vault: VaultService) {
    delete(ProtocolPaths.CURRENT_SESSION) {
        auth.signOut(call.device().token)
        call.respond(HttpStatusCode.NoContent)
    }
    get(ProtocolPaths.DEVICES) {
        val current = call.device().deviceId
        call.respond(auth.devices().map { it.toDto(current) })
    }
    post(ProtocolPaths.DEVICES + "/{id}/approval") {
        auth.approve(call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    delete(ProtocolPaths.DEVICES + "/{id}") {
        auth.revoke(call.device().deviceId, call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    get(ProtocolPaths.HEADER) {
        val header = vault.header()
        call.respond(HeaderDto(WireBytes.encode(header.content), header.revision))
    }
    put(ProtocolPaths.HEADER) {
        val update = call.receive<HeaderUpdate>()
        val revision = vault.replaceHeader(
            header = bytes(update.header),
            baseRevision = update.baseRevision,
            prelogin = update.prelogin.toDomain(),
            currentAuthKey = update.currentAuthKey?.let(::bytes),
            newAuthKey = update.newAuthKey?.let(::bytes),
        )
        call.respond(HeaderDto(update.header, revision))
    }
    get(ProtocolPaths.RECORDS) {
        val since = call.request.queryParameters[ProtocolPaths.SINCE]?.toLongOrNull() ?: throw AppError.Invalid()
        val result = vault.pull(since, ProtocolLimits.MAX_PULL_RECORDS)
        call.respond(PullResponse(result.records.map { it.toDto() }, result.revision, result.complete))
    }
    post(ProtocolPaths.RECORDS) {
        val request = call.receive<PushRequest>()
        val result = vault.push(request.changes.map { it.toDomain() }, ProtocolLimits.MAX_CHANGES_PER_PUSH)
        call.respond(PushResponse(result.applied.map { (id, revision) -> AppliedChange(id, revision) }, result.conflicts.map { it.toDto() }, result.revision))
    }
}

private fun Route.secondFactorRoutes(secondFactor: SecondFactorService) {
    post(ProtocolPaths.SECOND_FACTOR) {
        val enrollment = secondFactor.begin()
        call.respond(SecondFactorEnrollmentDto(WireBytes.encode(enrollment.secret), SECOND_FACTOR_ALGORITHM, enrollment.digits, enrollment.periodSeconds))
        enrollment.secret.fill(0)
    }
    post(ProtocolPaths.SECOND_FACTOR_CONFIRMATION) {
        secondFactor.confirm(call.receive<SecondFactorCode>().code)
        call.respond(HttpStatusCode.NoContent)
    }
    post(ProtocolPaths.SECOND_FACTOR_REMOVAL) {
        secondFactor.disable(call.receive<SecondFactorCode>().code)
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun Route.reminderRoutes(reminders: ReminderService) {
    get(ProtocolPaths.REMINDERS) { call.respond(RemindersResponse(reminders.ids())) }
    put(ProtocolPaths.REMINDERS + "/{id}") {
        reminders.put(call.pathId(), call.receive<ReminderRequest>().dueAtMillis)
        call.respond(HttpStatusCode.NoContent)
    }
    delete(ProtocolPaths.REMINDERS + "/{id}") {
        reminders.delete(call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun Route.attachmentRoutes(attachments: AttachmentService) {
    get(ProtocolPaths.ATTACHMENTS) { call.respond(AttachmentsResponse(attachments.ids())) }
    get(ProtocolPaths.ATTACHMENTS + "/{id}") {
        call.respondBytes(attachments.read(call.pathId()), ContentType.Application.OctetStream)
    }
    put(ProtocolPaths.ATTACHMENTS + "/{id}") {
        val id = call.pathId()
        val length = call.request.contentLength()
        if (length != null && length > ProtocolLimits.MAX_ATTACHMENT_BYTES) throw AppError.Invalid()
        attachments.put(id, call.receive<ByteArray>())
        call.respond(HttpStatusCode.NoContent)
    }
    delete(ProtocolPaths.ATTACHMENTS + "/{id}") {
        attachments.delete(call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun ApplicationCall.device(): DevicePrincipal = principal<DevicePrincipal>() ?: throw AppError.Unauthorized()

private fun ApplicationCall.pathId(): String = parameters["id"] ?: throw AppError.Invalid()

private fun AppError.status(): HttpStatusCode = when (this) {
    is AppError.Unauthorized, is AppError.SecondFactorRequired, is AppError.SecondFactorInvalid -> HttpStatusCode.Unauthorized
    is AppError.Forbidden -> HttpStatusCode.Forbidden
    is AppError.NotFound -> HttpStatusCode.NotFound
    is AppError.AlreadySetUp, is AppError.StaleHeader -> HttpStatusCode.Conflict
    is AppError.NotSetUp -> HttpStatusCode.PreconditionFailed
    is AppError.Invalid -> HttpStatusCode.BadRequest
}
