package dev.akkraizen.mnema.infra.telegram

import dev.akkraizen.mnema.core.common.ignoring
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.rotation.ActiveTelegramSession
import dev.akkraizen.mnema.core.rotation.TelegramAuthState
import dev.akkraizen.mnema.core.rotation.TelegramConnection
import dev.akkraizen.mnema.core.rotation.TelegramException
import dev.akkraizen.mnema.core.rotation.TelegramSessionData
import dev.akkraizen.mnema.core.rotation.TelegramSecurity
import it.tdlight.ClientFactory
import it.tdlight.ExceptionHandler
import it.tdlight.ResultHandler
import it.tdlight.TelegramClient
import it.tdlight.jni.TdApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.file.Path

internal class TdlightConnection(
    private val directory: Path,
    private val databaseKey: ByteArray,
    private val apiId: Int,
    private var apiHash: String?,
    private val useTestDc: Boolean,
) : TelegramConnection {
    private val factory = ClientFactory.create()
    private val client: TelegramClient = factory.createClient()
    private val mutableState = MutableStateFlow(TelegramAuthState.STARTING)
    private val closed = CompletableDeferred<Unit>()

    override val state: StateFlow<TelegramAuthState> = mutableState.asStateFlow()

    fun start() {
        client.initialize(ResultHandler<TdApi.Update> { update -> (update as? TdApi.Update)?.let(::onUpdate) }, ExceptionHandler { }, ExceptionHandler { })
        client.execute(TdApi.SetLogVerbosityLevel(0))
    }

    override suspend fun submitPhone(e164: String) {
        call(TdApi.SetAuthenticationPhoneNumber(digits(e164), settings()))
    }

    override suspend fun submitCode(code: String) {
        call(TdApi.CheckAuthenticationCode(code.trim()))
    }

    override suspend fun submitPassword(password: SecretChars) {
        call(TdApi.CheckAuthenticationPassword(password.read { it.concatToString() }))
    }

    override suspend fun currentPhone(): String {
        awaitReady()
        return call(TdApi.GetMe()).phoneNumber
    }

    override suspend fun security(): TelegramSecurity {
        awaitReady()
        val state = call(TdApi.GetPasswordState())
        val ttl = call(TdApi.GetAccountTtl())
        return TelegramSecurity(
            hasPassword = state.hasPassword,
            hasRecoveryEmail = state.hasRecoveryEmailAddress,
            recoveryEmailPending = state.recoveryEmailAddressCodeInfo != null,
            selfDestructDays = ttl.days,
        )
    }

    override suspend fun activeSessions(): List<ActiveTelegramSession> {
        awaitReady()
        return call(TdApi.GetActiveSessions()).sessions.map { session ->
            ActiveTelegramSession(
                id = session.id,
                current = session.isCurrent,
                passwordPending = session.isPasswordPending,
                application = listOf(session.applicationName, session.applicationVersion).filter(String::isNotBlank).joinToString(" "),
                device = session.deviceModel,
                platform = listOf(session.platform, session.systemVersion).filter(String::isNotBlank).joinToString(" "),
                location = session.location,
                ipAddress = session.ipAddress,
                loggedInAtMillis = session.logInDate * 1000L,
                lastActiveAtMillis = session.lastActiveDate * 1000L,
            )
        }
    }

    override suspend fun terminateSession(id: Long) {
        awaitReady()
        call(TdApi.TerminateSession(id))
    }

    override suspend fun close(): TelegramSessionData = withContext(Dispatchers.IO) {
        try {
            if (mutableState.value != TelegramAuthState.CLOSED) {
                ignoring(TelegramException::class) { call(TdApi.Close()) }
                withTimeoutOrNull(CLOSE_TIMEOUT_MILLIS) { closed.await() }
            }
            factory.close()
            val files = SessionArchive.pack(directory.resolve(DATABASE))
            TelegramSessionData(SecretBytes.copyOf(databaseKey), SecretBytes.takeOwnership(files))
        } finally {
            apiHash = null
            databaseKey.fill(0)
            SessionArchive.wipe(directory)
        }
    }

    private fun onUpdate(update: TdApi.Update) {
        if (update !is TdApi.UpdateAuthorizationState) return
        mutableState.value = when (update.authorizationState) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                client.send(parameters(), ResultHandler<TdApi.Ok> { }, ExceptionHandler { })
                TelegramAuthState.STARTING
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> TelegramAuthState.WAIT_PHONE
            is TdApi.AuthorizationStateWaitCode -> TelegramAuthState.WAIT_CODE
            is TdApi.AuthorizationStateWaitPassword -> TelegramAuthState.WAIT_PASSWORD
            is TdApi.AuthorizationStateReady -> TelegramAuthState.READY
            is TdApi.AuthorizationStateClosed -> {
                closed.complete(Unit)
                TelegramAuthState.CLOSED
            }
            else -> mutableState.value
        }
    }

    private fun parameters() = TdApi.SetTdlibParameters().apply {
        useTestDc = this@TdlightConnection.useTestDc
        databaseDirectory = directory.resolve(DATABASE).toString()
        filesDirectory = directory.resolve(FILES).toString()
        databaseEncryptionKey = databaseKey.copyOf()
        useFileDatabase = false
        useChatInfoDatabase = false
        useMessageDatabase = false
        useSecretChats = false
        apiId = this@TdlightConnection.apiId
        apiHash = this@TdlightConnection.apiHash.orEmpty()
        systemLanguageCode = LANGUAGE
        deviceModel = DEVICE_MODEL
        systemVersion = ""
        applicationVersion = APPLICATION_VERSION
    }

    private fun settings() = TdApi.PhoneNumberAuthenticationSettings().apply { authenticationTokens = emptyArray() }

    private suspend fun awaitReady() {
        val reached = withTimeout(READY_TIMEOUT_MILLIS) { state.first { it == TelegramAuthState.READY || it == TelegramAuthState.CLOSED } }
        if (reached != TelegramAuthState.READY) throw TelegramException.Failed(0)
    }

    private suspend fun <R : TdApi.Object> call(function: TdApi.Function<R>): R {
        val result = try {
            client.sendAsync(function).await()
        } catch (error: Exception) {
            throw translate(error.message.orEmpty(), code = 0)
        }
        if (result is TdApi.Error) throw translate(result.message.orEmpty(), result.code)
        return result
    }

    private fun translate(message: String, code: Int): TelegramException = when {
        message.contains("CODE_INVALID") || message.contains("CODE_EMPTY") || message.contains("CODE_EXPIRED") -> TelegramException.InvalidCode()
        message.contains("PASSWORD_HASH_INVALID") -> TelegramException.InvalidPassword()
        else -> TelegramException.Failed(code)
    }

    private fun digits(phone: String): String = phone.filter { it.isDigit() }

    override fun toString(): String = "TdlightConnection(state=${mutableState.value})"

    private companion object {
        const val DATABASE = "db"
        const val FILES = "files"
        const val LANGUAGE = "ru"
        const val DEVICE_MODEL = "Mnema"
        const val APPLICATION_VERSION = "1.0"
        const val CLOSE_TIMEOUT_MILLIS = 30_000L
        const val READY_TIMEOUT_MILLIS = 60_000L
    }
}
