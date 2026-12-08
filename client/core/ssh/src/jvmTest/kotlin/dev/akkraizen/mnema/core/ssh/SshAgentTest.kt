package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.ECGenParameterSpec
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SshAgentTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val seed = ByteArray(32) { (it * 7 + 1).toByte() }

    private fun armor(privateSection: ByteArray, publicBlob: ByteArray, cipher: String = "none"): String {
        val body = SshWriter().text(cipher).text(if (cipher == "none") "none" else "bcrypt").string(ByteArray(0)).uint32(1).string(publicBlob).string(privateSection).toByteArray()
        val bytes = "openssh-key-v1".encodeToByteArray() + byteArrayOf(0) + body
        return "-----BEGIN OPENSSH PRIVATE KEY-----\n" + Base64.Default.encode(bytes).chunked(70).joinToString("\n") + "\n-----END OPENSSH PRIVATE KEY-----\n"
    }

    private fun ed25519Key(): Pair<String, ByteArray> {
        val publicKey = crypto.ed25519PublicKey(dev.akkraizen.mnema.core.common.SecretBytes.copyOf(seed))
        val blob = SshWriter().text("ssh-ed25519").string(publicKey).toByteArray()
        val private = SshWriter().uint32(7).uint32(7).text("ssh-ed25519").string(publicKey).string(seed + publicKey).text("owner@laptop").byte(1).byte(2).toByteArray()
        return armor(private, blob) to blob
    }

    private fun signRequest(blob: ByteArray, data: ByteArray, flags: Long) = SshWriter().byte(13).string(blob).string(data).uint32(flags).toByteArray()

    private fun userauth(user: String) = SshWriter().string(ByteArray(32) { 3 }).byte(50).text(user).text("ssh-connection").text("publickey").toByteArray()

    private fun signatureOf(response: ByteArray): Pair<String, ByteArray> {
        assertEquals(14, response[0].toInt())
        val outer = SshReader(SshReader(response, 1).string())
        return outer.text() to outer.string()
    }

    private suspend fun session(scope: kotlinx.coroutines.CoroutineScope, key: String): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), scope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(Server("Прод", host = "prod.example.test", privateKey = Secret.fromText(key)))
        session.addItem(Server("Без ключа", host = "plain.example.test"))
        return session
    }

    @Test
    fun `identities list the keys of server items and signing waits for approval`() = runTest(dispatcher) {
        val (text, blob) = ed25519Key()
        val approvals = SshApprovals()
        val agent = SshAgent(session(backgroundScope, text), crypto, approvals)

        val answer = SshReader(agent.handle(byteArrayOf(11)), 1)
        assertEquals(1L, answer.uint32())
        assertContentEquals(blob, answer.string())
        assertEquals("Прод", answer.text())
        assertTrue(agent.identities().single().fingerprint.startsWith("SHA256:"))

        val data = userauth("deploy")
        val pending = async { agent.handle(signRequest(blob, data, 0)) }
        assertEquals(SshSignApproval("Прод", agent.identities().single().fingerprint, "deploy"), approvals.pending.value)
        approvals.respond(true)
        val (type, signature) = signatureOf(pending.await())
        assertEquals("ssh-ed25519", type)
        assertContentEquals(crypto.ed25519Sign(dev.akkraizen.mnema.core.common.SecretBytes.copyOf(seed), data), signature)

        val refused = async { agent.handle(signRequest(blob, data, 0)) }
        approvals.respond(false)
        assertContentEquals(SshAgent.FAILURE, refused.await())
        assertContentEquals(SshAgent.FAILURE, agent.handle(signRequest(byteArrayOf(1, 2, 3), data, 0)))
        assertContentEquals(SshAgent.FAILURE, agent.handle(byteArrayOf(17)))
        assertContentEquals(SshAgent.FAILURE, agent.handle(byteArrayOf(13, 0, 0)))
    }

    @Test
    fun `ecdsa and rsa keys sign in the formats ssh expects`() = runTest(dispatcher) {
        val ec = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val point = (ec.public as ECPublicKey).w
        val q = byteArrayOf(4) + fixed(point.affineX) + fixed(point.affineY)
        val ecBlob = SshWriter().text("ecdsa-sha2-nistp256").text("nistp256").string(q).toByteArray()
        val ecPrivate = SshWriter().uint32(1).uint32(1).text("ecdsa-sha2-nistp256").text("nistp256").string(q).mpint((ec.private as ECPrivateKey).s.toByteArray()).text("ec").byte(1).toByteArray()
        val ecKey = OpenSshKeyParser.parse(armor(ecPrivate, ecBlob).toCharArray())
        assertContentEquals(ecBlob, ecKey.publicBlob)
        val data = "challenge".encodeToByteArray()
        val ecSignature = SshReader(SshReader(ecKey.sign(crypto, data, 0)!!).let { it.text(); it.string() })
        val raw = fixed(BigInteger(1, ecSignature.mpint())) + fixed(BigInteger(1, ecSignature.mpint()))
        assertTrue(Signature.getInstance("SHA256withECDSAinP1363Format").apply { initVerify(ec.public); update(data) }.verify(raw))

        val rsa = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val crt = rsa.private as RSAPrivateCrtKey
        val rsaBlob = SshWriter().text("ssh-rsa").mpint(crt.publicExponent.toByteArray()).mpint(crt.modulus.toByteArray()).toByteArray()
        val rsaPrivate = SshWriter().uint32(2).uint32(2).text("ssh-rsa").mpint(crt.modulus.toByteArray()).mpint(crt.publicExponent.toByteArray())
            .mpint(crt.privateExponent.toByteArray()).mpint(crt.crtCoefficient.toByteArray()).mpint(crt.primeP.toByteArray()).mpint(crt.primeQ.toByteArray())
            .text("rsa").byte(1).toByteArray()
        val rsaKey = OpenSshKeyParser.parse(armor(rsaPrivate, rsaBlob).toCharArray())
        assertContentEquals(rsaBlob, rsaKey.publicBlob)
        assertEquals(null, rsaKey.sign(crypto, data, 0))
        val reader = SshReader(rsaKey.sign(crypto, data, 4)!!)
        assertEquals("rsa-sha2-512", reader.text())
        assertTrue(Signature.getInstance("SHA512withRSA").apply { initVerify(rsa.public); update(data) }.verify(reader.string()))
    }

    @Test
    fun `encrypted, broken and foreign keys are refused`() {
        val (text, blob) = ed25519Key()
        val private = SshWriter().uint32(1).uint32(1).toByteArray()
        assertFailsWith<SshKeyException.Encrypted> { OpenSshKeyParser.parse(armor(private, blob, cipher = "aes256-ctr").toCharArray()) }
        assertFailsWith<SshKeyException.Malformed> { OpenSshKeyParser.parse("-----BEGIN RSA PRIVATE KEY-----\nAAAA\n-----END RSA PRIVATE KEY-----".toCharArray()) }
        assertFailsWith<SshKeyException.Malformed> { OpenSshKeyParser.parse(text.replace("A", "B").toCharArray()) }
        val unknown = SshWriter().uint32(1).uint32(1).text("ssh-dss").toByteArray()
        assertFailsWith<SshKeyException.Unsupported> { OpenSshKeyParser.parse(armor(unknown, blob).toCharArray()) }
    }

    private fun fixed(value: BigInteger): ByteArray {
        val bytes = value.toByteArray()
        val trimmed = if (bytes.size > 32) bytes.copyOfRange(bytes.size - 32, bytes.size) else bytes
        return ByteArray(32 - trimmed.size) + trimmed
    }
}
