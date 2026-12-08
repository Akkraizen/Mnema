package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.common.attempt
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.vault.AutofillFields
import dev.akkraizen.mnema.core.vault.LoginMatcher
import dev.akkraizen.mnema.core.vault.LookalikeDomains
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.io.encoding.Base64

class BrowserService(
    private val session: VaultSession,
    private val store: BrowserClientStore,
    private val crypto: Crypto,
    private val totp: TotpGenerator,
    private val time: TimeProvider,
    val passkeyApprovals: PasskeyApprovals = PasskeyApprovals(),
    private val themes: BrowserThemeSource = BrowserThemeSource.NONE,
) {
    private val mutex = Mutex()
    private val passkeys = PasskeyService(session, crypto, passkeyApprovals, time)
    private val mutablePending = MutableStateFlow<PairingRequest?>(null)
    private val mutableClients = MutableStateFlow<List<BrowserClient>>(emptyList())
    private val mutableShowRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val decisions = mutableMapOf<String, BrowserResponse>()
    private var loaded = false

    val pendingPairing: StateFlow<PairingRequest?> = mutablePending.asStateFlow()

    val clients: StateFlow<List<BrowserClient>> = mutableClients.asStateFlow()

    val showRequests: SharedFlow<Unit> = mutableShowRequests.asSharedFlow()

    suspend fun handle(request: BrowserRequest): BrowserResponse = when (request) {
        is BrowserRequest.PasskeyCreate -> outsideLock(request.token) { passkeys.create(request) }
        is BrowserRequest.PasskeyGet -> outsideLock(request.token) { passkeys.get(request) }
        else -> locked(request)
    }

    private suspend fun outsideLock(token: String, action: suspend () -> BrowserResponse): BrowserResponse {
        val refusal = mutex.withLock {
            ensureLoaded()
            authorized(token) { BrowserResponse.Done } as? BrowserResponse.Failure
        }
        return refusal ?: action()
    }

    private suspend fun locked(request: BrowserRequest): BrowserResponse = mutex.withLock {
        ensureLoaded()
        when (request) {
            is BrowserRequest.PasskeyCreate, is BrowserRequest.PasskeyGet -> BrowserResponse.Failure(BrowserError.INVALID)
            is BrowserRequest.Pair -> pair(request.name)
            is BrowserRequest.PairStatus -> pairStatus(request.requestId)
            is BrowserRequest.Status -> status(request)
            is BrowserRequest.Logins -> authorized(request.token) { items -> logins(items, request.url) }
            is BrowserRequest.Credentials -> authorized(request.token) { items -> credentials(items, request.url, request.itemId) }
            is BrowserRequest.TotpCode -> authorized(request.token) { items -> totpCode(items, request.url, request.itemId) }
            is BrowserRequest.Save -> request.password.use { authorized(request.token) { items -> save(items, request.url, request.username, request.password) } }
            is BrowserRequest.ShowApp -> {
                if (client(request.token) == null) return@withLock BrowserResponse.Failure(BrowserError.NOT_PAIRED)
                mutableShowRequests.tryEmit(Unit)
                BrowserResponse.Done
            }
            is BrowserRequest.Theme -> {
                if (client(request.token) == null) return@withLock BrowserResponse.Failure(BrowserError.NOT_PAIRED)
                themes.current()?.let { BrowserResponse.Theme(it) } ?: BrowserResponse.Failure(BrowserError.NOT_FOUND)
            }
        }
    }

    suspend fun approve(requestId: String) = mutex.withLock {
        ensureLoaded()
        val pending = mutablePending.value?.takeIf { it.id == requestId } ?: return@withLock
        val token = Base64.UrlSafe.encode(crypto.randomBytes(TOKEN_BYTES)).trimEnd('=')
        val now = time.nowMillis()
        val client = BrowserClient(newId(), pending.name, digest(token), now, now)
        persist(mutableClients.value + client)
        decisions[requestId] = BrowserResponse.PairApproved(client.id, token)
        mutablePending.value = null
    }

    suspend fun deny(requestId: String) = mutex.withLock {
        if (mutablePending.value?.id != requestId) return@withLock
        decisions[requestId] = BrowserResponse.PairDenied
        mutablePending.value = null
    }

    suspend fun revoke(clientId: String) = mutex.withLock {
        ensureLoaded()
        persist(mutableClients.value.filter { it.id != clientId })
    }

    suspend fun load() = mutex.withLock { ensureLoaded() }

    private suspend fun pair(name: String): BrowserResponse {
        if (unlocked() == null) return BrowserResponse.Failure(BrowserError.LOCKED)
        val trimmed = name.trim().filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '.' }.take(MAX_NAME_LENGTH)
        if (trimmed.isEmpty()) return BrowserResponse.Failure(BrowserError.INVALID)
        val current = mutablePending.value
        val now = time.nowMillis()
        if (current != null && now - current.createdAtMillis < PAIRING_TIMEOUT_MILLIS) return BrowserResponse.Failure(BrowserError.BUSY)
        val code = (1..CODE_DIGITS).joinToString("") { crypto.randomUniform(10).toString() }
        val request = PairingRequest(newId(), trimmed, code, now)
        mutablePending.value = request
        mutableShowRequests.tryEmit(Unit)
        return BrowserResponse.PairPending(request.id, code)
    }

    private suspend fun status(request: BrowserRequest.Status): BrowserResponse {
        val client = request.token?.let(::client)
        val version = request.version?.takeIf(ExtensionVersion::isValid)
        if (client != null && version != null && client.extensionVersion != version) {
            persist(mutableClients.value.map { if (it.id == client.id) it.copy(extensionVersion = version) else it })
        }
        return BrowserResponse.Status(paired = client != null, locked = unlocked() == null)
    }

    private fun pairStatus(requestId: String): BrowserResponse {
        decisions.remove(requestId)?.let { return it }
        val pending = mutablePending.value
        if (pending?.id == requestId) {
            if (time.nowMillis() - pending.createdAtMillis < PAIRING_TIMEOUT_MILLIS) return BrowserResponse.PairPending(pending.id, pending.code)
            mutablePending.value = null
        }
        return BrowserResponse.PairDenied
    }

    private suspend fun authorized(token: String, action: suspend (List<Item>) -> BrowserResponse): BrowserResponse {
        val client = client(token) ?: return BrowserResponse.Failure(BrowserError.NOT_PAIRED)
        val items = unlocked() ?: return BrowserResponse.Failure(BrowserError.LOCKED)
        val now = time.nowMillis()
        if (now - client.lastSeenAtMillis > SEEN_GRANULARITY_MILLIS) {
            persist(mutableClients.value.map { if (it.id == client.id) it.copy(lastSeenAtMillis = now) else it })
        }
        session.recordActivity()
        return action(items)
    }

    private fun logins(items: List<Item>, url: String): BrowserResponse {
        val host = PageAddress.host(url) ?: return BrowserResponse.Failure(BrowserError.INVALID)
        val matching = LoginMatcher.matching(items, host, null)
        val lookalike = if (matching.isEmpty()) LookalikeDomains.imitated(items, host) else null
        return BrowserResponse.Logins(matching.map { item ->
            val payload = item.payload
            LoginSummary(item.id.value, payload.title, AutofillFields.username(payload), AutofillFields.totp(payload) != null)
        }, lookalike)
    }

    private suspend fun credentials(items: List<Item>, url: String, itemId: String): BrowserResponse {
        val item = matchingItem(items, url, itemId) ?: return BrowserResponse.Failure(BrowserError.NOT_FOUND)
        val payload = item.payload
        markUsed(item)
        return BrowserResponse.Credentials(AutofillFields.username(payload), AutofillFields.password(payload)?.read { dev.akkraizen.mnema.core.common.SecretChars.copyOf(it) })
    }

    private suspend fun totpCode(items: List<Item>, url: String, itemId: String): BrowserResponse {
        val item = matchingItem(items, url, itemId) ?: return BrowserResponse.Failure(BrowserError.NOT_FOUND)
        val generator = AutofillFields.totp(item.payload) ?: return BrowserResponse.Failure(BrowserError.NOT_FOUND)
        markUsed(item)
        val seconds = time.nowMillis() / 1000
        return BrowserResponse.Totp(totp.code(generator, seconds), totp.secondsRemaining(generator, seconds))
    }

    private suspend fun save(items: List<Item>, url: String, username: String, password: dev.akkraizen.mnema.core.common.SecretChars): BrowserResponse {
        val host = PageAddress.host(url) ?: return BrowserResponse.Failure(BrowserError.INVALID)
        val origin = PageAddress.origin(url) ?: return BrowserResponse.Failure(BrowserError.INVALID)
        if (LookalikeDomains.imitated(items, host) != null) return BrowserResponse.Failure(BrowserError.LOOKALIKE)
        val name = username.trim().take(MAX_FIELD_LENGTH)
        val valid = password.read { chars -> chars.isNotEmpty() && chars.size <= MAX_FIELD_LENGTH }
        if (!valid) return BrowserResponse.Failure(BrowserError.INVALID)
        val secret = password.read { chars -> Secret.copyOf(chars) }
        val existing = LoginMatcher.matching(items, host, null).firstOrNull { AutofillFields.username(it.payload).equals(name, ignoreCase = it.payload !is Login) }
        val now = time.nowMillis()
        if (existing == null) {
            session.addItem(Login(title = host.removePrefix("www."), username = name, password = secret, urls = listOf(origin), passwordChangedAtMillis = now))
            return BrowserResponse.Saved(created = true, updated = false)
        }
        if (AutofillFields.password(existing.payload) == secret) {
            secret.wipe()
            return BrowserResponse.Saved(created = false, updated = false)
        }
        val updated = AutofillFields.withPassword(existing.payload, secret, now) ?: return BrowserResponse.Failure(BrowserError.INVALID)
        session.updateItem(existing.id, updated)
        return BrowserResponse.Saved(created = false, updated = true)
    }

    private fun matchingItem(items: List<Item>, url: String, itemId: String): Item? {
        val host = PageAddress.host(url) ?: return null
        return LoginMatcher.matching(items, host, null).firstOrNull { it.id.value == itemId }
    }

    private suspend fun markUsed(item: Item) {
        attempt { session.markUsed(item.id) }
    }

    private fun unlocked(): List<Item>? = (session.state.value as? VaultState.Unlocked)?.items

    private fun client(token: String): BrowserClient? {
        if (token.isEmpty() || token.length > MAX_TOKEN_LENGTH) return null
        val expected = digest(token)
        return mutableClients.value.firstOrNull { it.tokenDigest == expected }
    }

    private fun digest(token: String): String =
        SecretBytes.copyOf(token.encodeToByteArray()).use { bytes -> crypto.hash(bytes, DIGEST_BYTES).use { hash -> hash.read { it.toHex() } } }

    private fun newId(): String = crypto.randomBytes(ID_BYTES).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutableClients.value = store.load()
        loaded = true
    }

    private suspend fun persist(clients: List<BrowserClient>) {
        store.save(clients)
        mutableClients.value = clients
    }

    companion object {
        const val PAIRING_TIMEOUT_MILLIS = 120_000L
        const val CODE_DIGITS = 6
        private const val TOKEN_BYTES = 32
        private const val DIGEST_BYTES = 32
        private const val ID_BYTES = 8
        private const val MAX_NAME_LENGTH = 60
        private const val MAX_TOKEN_LENGTH = 128
        private const val MAX_FIELD_LENGTH = 1024
        private const val SEEN_GRANULARITY_MILLIS = 60_000L
    }
}
