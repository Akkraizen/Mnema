package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class VaultKeyRotationTest {
    private val keyring = VaultKeyring(testCrypto)
    private val password = "generated rotation password"

    @Test
    fun `rotation issues a new vault key and recovery key and bumps both slots`() {
        val vault = keyring.create(passwordOf(password))
        val rotation = keyring.rotateVaultKey(vault.header, passwordOf(password))
        assertContentEquals(vault.vaultKey.bytes(), rotation.previousVaultKey.bytes())
        assertFalse(rotation.vaultKey.bytes().contentEquals(vault.vaultKey.bytes()))
        assertEquals(2, rotation.header.passwordVersion)
        assertEquals(2, rotation.header.recoveryVersion)
        assertEquals(vault.header.vaultId, rotation.header.vaultId)
        assertContentEquals(vault.authKey.bytes(), rotation.authKey.bytes())
        val unlocked = keyring.unlockWithPassword(rotation.header, passwordOf(password))
        assertContentEquals(rotation.vaultKey.bytes(), unlocked.vaultKey.bytes())
        assertContentEquals(rotation.vaultKey.bytes(), keyring.unlockWithRecoveryKey(rotation.header, rotation.recoveryKey).bytes())
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithRecoveryKey(rotation.header, vault.recoveryKey) }
    }

    @Test
    fun `rotation requires the master password`() {
        val vault = keyring.create(passwordOf(password))
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.rotateVaultKey(vault.header, passwordOf("wrong")) }
    }
}
