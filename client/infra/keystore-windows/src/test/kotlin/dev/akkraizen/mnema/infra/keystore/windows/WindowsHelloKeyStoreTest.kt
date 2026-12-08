package dev.akkraizen.mnema.infra.keystore.windows

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class WindowsHelloKeyStoreTest {
    private val crypto: Crypto = runBlocking { SodiumCrypto.initialize() }
    private val hello = FakeWindowsHello(crypto)
    private val store = WindowsHelloKeyStore(crypto, hello)
    private val vaultKey = ByteArray(32) { (it * 7).toByte() }

    @Test
    fun `a sealed key opens with the same credential`() = runTest {
        val sealed = store.seal(SecretBytes.copyOf(vaultKey))
        assertEquals(1, hello.creations)
        assertEquals(1 + 32 + 24 + 32 + 16, sealed.size)
        assertFalse(sealed.toList().windowed(vaultKey.size).any { it == vaultKey.toList() })
        assertContentEquals(vaultKey, store.open(sealed).read { it.copyOf() })
        assertEquals(2, hello.signatures)
    }

    @Test
    fun `a replaced credential invalidates the sealed key`() = runTest {
        val sealed = store.seal(SecretBytes.copyOf(vaultKey))
        hello.createCredential()
        assertFailsWith<DeviceKeyException.Invalidated> { store.open(sealed) }
    }

    @Test
    fun `a tampered or foreign blob is invalid`() = runTest {
        val sealed = store.seal(SecretBytes.copyOf(vaultKey))
        val tampered = sealed.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        assertFailsWith<DeviceKeyException.Invalidated> { store.open(tampered) }
        val wrongVersion = sealed.copyOf().also { it[0] = 2 }
        assertFailsWith<DeviceKeyException.Invalidated> { store.open(wrongVersion) }
        assertFailsWith<DeviceKeyException.Invalidated> { store.open(sealed.copyOf(40)) }
    }

    @Test
    fun `a cancelled prompt is passed on`() = runTest {
        val sealed = store.seal(SecretBytes.copyOf(vaultKey))
        hello.nextSignFailure = DeviceKeyException.Cancelled()
        assertFailsWith<DeviceKeyException.Cancelled> { store.open(sealed) }
    }

    @Test
    fun `deleting removes the credential`() = runTest {
        store.seal(SecretBytes.copyOf(vaultKey))
        store.delete()
        assertEquals(1, hello.deletions)
        assertFailsWith<DeviceKeyException.Invalidated> { hello.sign(ByteArray(32)) }
    }

    private class FakeWindowsHello(private val crypto: Crypto) : WindowsHello {
        private var credentialSecret: ByteArray? = null
        var creations = 0
        var signatures = 0
        var deletions = 0
        var nextSignFailure: DeviceKeyException? = null

        override suspend fun isAvailable(): Boolean = true

        override suspend fun createCredential() {
            creations++
            credentialSecret = crypto.randomBytes(256)
        }

        override suspend fun sign(challenge: ByteArray): SecretBytes {
            nextSignFailure?.let {
                nextSignFailure = null
                throw it
            }
            val secret = credentialSecret ?: throw DeviceKeyException.Invalidated()
            signatures++
            return SecretBytes.takeOwnership(ByteArray(secret.size) { (secret[it].toInt() xor challenge[it % challenge.size].toInt()).toByte() })
        }

        override suspend fun deleteCredential() {
            deletions++
            credentialSecret = null
        }
    }
}
