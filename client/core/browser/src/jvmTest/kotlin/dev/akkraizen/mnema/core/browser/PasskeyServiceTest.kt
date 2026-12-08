package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PasskeyServiceTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val base64Url = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
    private val challenge = WebAuthnEncoding.encode(ByteArray(32) { it.toByte() })

    private class Setup(val session: VaultSession, val service: BrowserService, val token: String, val approvals: PasskeyApprovals)

    private suspend fun TestScope.setup(answer: () -> Int?): Setup {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val approvals = PasskeyApprovals()
        val service = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), time, approvals)
        val pending = assertIs<BrowserResponse.PairPending>(service.handle(BrowserRequest.Pair("Firefox")))
        service.approve(pending.requestId)
        val token = assertIs<BrowserResponse.PairApproved>(service.handle(BrowserRequest.PairStatus(pending.requestId))).token
        backgroundScope.launch { approvals.pending.filterNotNull().collect { approvals.respond(answer()) } }
        return Setup(session, service, token, approvals)
    }

    private fun create(token: String, url: String = "https://login.example.test/signup", rpId: String? = "example.test", exclude: List<String> = emptyList()) =
        BrowserRequest.PasskeyCreate(token, url, rpId, WebAuthnEncoding.encode(byteArrayOf(1, 2, 3)), "owner@example.test", challenge, listOf(-8, -7), exclude)

    private fun decode(text: String) = base64Url.decode(text)

    @Test
    fun `a created passkey is stored on the login and its signature verifies with the published key`() = runTest(dispatcher) {
        val setup = setup { 0 }
        val existing = setup.session.addItem(Login("Example", username = "owner@example.test", password = Secret.fromText("p"), urls = listOf("https://example.test")))

        val created = assertIs<BrowserResponse.PasskeyCreated>(setup.service.handle(create(setup.token)))
        assertEquals(-7, created.algorithm)
        val clientData = decode(created.clientDataJson).decodeToString()
        assertTrue(clientData.contains("\"type\":\"webauthn.create\""))
        assertTrue(clientData.contains("\"origin\":\"https://login.example.test\""))
        val authenticatorData = decode(created.authenticatorData)
        assertContentEquals(MessageDigest.getInstance("SHA-256").digest("example.test".encodeToByteArray()), authenticatorData.copyOfRange(0, 32))
        assertEquals(0x5D, authenticatorData[32].toInt())
        assertContentEquals(decode(created.credentialId), authenticatorData.copyOfRange(55, 55 + 16))
        assertTrue(decode(created.attestationObject).decodeToString(throwOnInvalidSequence = false).contains("none"))

        val items = (setup.session.state.value as VaultState.Unlocked).items
        assertEquals(1, items.size)
        val passkey = (items.single { it.id == existing.id }.payload as Login).passkeys.single()
        assertEquals(created.credentialId, passkey.credentialId)
        assertEquals("example.test", passkey.rpId)

        val assertion = assertIs<BrowserResponse.PasskeyAssertion>(
            setup.service.handle(BrowserRequest.PasskeyGet(setup.token, "https://example.test/login", null, challenge, listOf(created.credentialId))),
        )
        assertEquals(WebAuthnEncoding.encode(byteArrayOf(1, 2, 3)), assertion.userHandle)
        val signedData = decode(assertion.authenticatorData) + MessageDigest.getInstance("SHA-256").digest(decode(assertion.clientDataJson))
        val publicKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(decode(created.publicKey)))
        val verifier = Signature.getInstance("SHA256withECDSA").apply { initVerify(publicKey) }
        verifier.update(signedData)
        assertTrue(verifier.verify(decode(assertion.signature)))
        verifier.initVerify(publicKey)
        verifier.update(signedData.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() })
        assertFalse(verifier.verify(decode(assertion.signature)))
    }

    @Test
    fun `foreign origins, excluded credentials, declines and unknown sites are refused`() = runTest(dispatcher) {
        var choice: Int? = 0
        val setup = setup { choice }
        assertEquals(BrowserResponse.Failure(BrowserError.INVALID), setup.service.handle(create(setup.token, url = "https://evil.test/", rpId = "example.test")))
        assertEquals(BrowserResponse.Failure(BrowserError.INVALID), setup.service.handle(create(setup.token, url = "http://example.test/", rpId = null)))
        assertEquals(BrowserResponse.Failure(BrowserError.INVALID), setup.service.handle(create(setup.token, url = "https://example.test/", rpId = "test")))
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_PAIRED), setup.service.handle(create("forged")))
        val created = assertIs<BrowserResponse.PasskeyCreated>(setup.service.handle(create(setup.token, rpId = null)))
        val items = (setup.session.state.value as VaultState.Unlocked).items
        assertEquals("login.example.test", (items.single().payload as Login).passkeys.single().rpId)
        assertEquals(BrowserResponse.Failure(BrowserError.EXCLUDED), setup.service.handle(create(setup.token, rpId = null, exclude = listOf(created.credentialId))))
        assertEquals(BrowserResponse.Failure(BrowserError.NOT_FOUND), setup.service.handle(BrowserRequest.PasskeyGet(setup.token, "https://other.test/", null, challenge, emptyList())))
        choice = null
        assertEquals(BrowserResponse.Failure(BrowserError.DECLINED), setup.service.handle(BrowserRequest.PasskeyGet(setup.token, "https://login.example.test/", null, challenge, emptyList())))
        assertNull(setup.approvals.pending.value)
        setup.session.lock()
        assertEquals(BrowserResponse.Failure(BrowserError.LOCKED), setup.service.handle(BrowserRequest.PasskeyGet(setup.token, "https://login.example.test/", null, challenge, emptyList())))
    }

    @Test
    fun `origins keep their port and only secure or local pages qualify`() {
        assertEquals("https://example.test:8443", PasskeyOrigin.parse("https://Example.test:8443/path")?.origin)
        assertEquals("https://example.test", PasskeyOrigin.parse("https://example.test:443/")?.origin)
        assertEquals("http://localhost:3000", PasskeyOrigin.parse("http://localhost:3000/")?.origin)
        assertNull(PasskeyOrigin.parse("http://example.test/"))
        assertNull(PasskeyOrigin.parse("https://user@example.test/"))
        assertNull(PasskeyOrigin.parse("file:///etc/passwd"))
        val origin = PasskeyOrigin.parse("https://a.b.example.test")!!
        assertTrue(origin.allows("example.test"))
        assertTrue(origin.allows("b.example.test"))
        assertFalse(origin.allows("ample.test"))
        assertFalse(origin.allows("test"))
    }

    @Test
    fun `signatures are DER encoded integers without sign problems`() {
        val raw = ByteArray(64).also { it[0] = 0x80.toByte(); it[33] = 0x01 }
        val der = WebAuthnEncoding.derSignature(raw)
        assertEquals(0x30, der[0].toInt())
        assertEquals(0x02, der[2].toInt())
        assertEquals(33, der[3].toInt())
        assertEquals(0, der[4].toInt())
        assertEquals(31, der[3 + 33 + 2].toInt())
    }
}
