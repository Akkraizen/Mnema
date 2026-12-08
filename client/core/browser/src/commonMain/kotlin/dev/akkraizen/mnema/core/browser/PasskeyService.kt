package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Passkey
import dev.akkraizen.mnema.core.vault.LoginMatcher
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState

internal class PasskeyService(
    private val session: VaultSession,
    crypto: Crypto,
    private val approvals: PasskeyApprovals,
    private val time: TimeProvider,
) {
    private val authenticator = PasskeyAuthenticator(crypto)

    suspend fun create(request: BrowserRequest.PasskeyCreate): BrowserResponse {
        val origin = PasskeyOrigin.parse(request.url) ?: return invalid()
        val rpId = rpId(origin, request.rpId) ?: return invalid()
        val challenge = challenge(request.challenge) ?: return invalid()
        val userHandle = WebAuthnEncoding.decode(request.userHandle)?.takeIf { it.size in 1..MAX_USER_HANDLE_BYTES } ?: return invalid()
        val userName = request.userName.trim().take(MAX_NAME_LENGTH)
        if (WebAuthnEncoding.ES256 !in request.algorithms) return BrowserResponse.Failure(BrowserError.NOT_FOUND)
        val excluded = request.excludeIds.toSet()
        if (passkeys(items(), rpId).any { (_, passkey) -> passkey.credentialId in excluded }) return BrowserResponse.Failure(BrowserError.EXCLUDED)
        approvals.ask(PasskeyApproval(PasskeyApproval.Kind.CREATE, rpId, listOf(userName))) ?: return BrowserResponse.Failure(BrowserError.DECLINED)
        val registration = authenticator.register(origin, rpId, userHandle, userName, challenge, time.nowMillis())
        store(rpId, userName, registration.passkey)
        return registration.response
    }

    suspend fun get(request: BrowserRequest.PasskeyGet): BrowserResponse {
        val origin = PasskeyOrigin.parse(request.url) ?: return invalid()
        val rpId = rpId(origin, request.rpId) ?: return invalid()
        val challenge = challenge(request.challenge) ?: return invalid()
        val allowed = request.allowIds.toSet()
        val candidates = passkeys(items(), rpId).filter { (_, passkey) -> allowed.isEmpty() || passkey.credentialId in allowed }
        if (candidates.isEmpty()) return BrowserResponse.Failure(BrowserError.NOT_FOUND)
        val accounts = candidates.map { (item, passkey) -> passkey.userName.ifBlank { item.payload.title } }
        val chosen = approvals.ask(PasskeyApproval(PasskeyApproval.Kind.SIGN_IN, rpId, accounts)) ?: return BrowserResponse.Failure(BrowserError.DECLINED)
        val credentialId = candidates[chosen].second.credentialId
        val passkey = passkeys(items(), rpId).firstOrNull { (_, current) -> current.credentialId == credentialId }?.second
            ?: return BrowserResponse.Failure(BrowserError.NOT_FOUND)
        session.recordActivity()
        return authenticator.assert(passkey, origin, challenge)
    }

    private suspend fun store(rpId: String, userName: String, passkey: Passkey) {
        val items = items()
        val existing = LoginMatcher.matching(items, rpId, null).firstOrNull { item ->
            val login = item.payload as? Login
            login != null && (login.username.equals(userName, ignoreCase = true) || login.passkeys.any { it.rpId == rpId && it.userHandle == passkey.userHandle })
        }
        val login = existing?.payload as? Login
        if (existing == null || login == null) {
            session.addItem(Login(title = rpId.removePrefix("www."), username = userName, urls = listOf("https://$rpId"), passkeys = listOf(passkey)))
            return
        }
        val kept = login.passkeys.filterNot { it.rpId == rpId && it.userHandle == passkey.userHandle }
        session.updateItem(existing.id, login.copy(passkeys = kept + passkey))
    }

    private fun passkeys(items: List<Item>, rpId: String): List<Pair<Item, Passkey>> = items.flatMap { item ->
        (item.payload as? Login)?.passkeys.orEmpty().filter { it.rpId == rpId }.map { item to it }
    }

    private fun items(): List<Item> = (session.state.value as? VaultState.Unlocked)?.items.orEmpty().filterNot { it.inTrash }

    private fun rpId(origin: PasskeyOrigin, requested: String?): String? {
        val rpId = requested?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: origin.host
        return rpId.takeIf(origin::allows)
    }

    private fun challenge(text: String): ByteArray? = WebAuthnEncoding.decode(text)?.takeIf { it.size in MIN_CHALLENGE_BYTES..MAX_CHALLENGE_BYTES }

    private fun invalid() = BrowserResponse.Failure(BrowserError.INVALID)

    private companion object {
        const val MAX_USER_HANDLE_BYTES = 64
        const val MAX_NAME_LENGTH = 256
        const val MIN_CHALLENGE_BYTES = 16
        const val MAX_CHALLENGE_BYTES = 1024
    }
}
