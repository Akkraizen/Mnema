package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class VaultKeyringTest {
    private val keyring = VaultKeyring(testCrypto)
    private val password = "generated master password"

    @Test
    fun `a new vault unlocks with its password`() {
        val vault = keyring.create(passwordOf(password))
        val unlocked = keyring.unlockWithPassword(vault.header, passwordOf(password))
        assertContentEquals(vault.vaultKey.bytes(), unlocked.vaultKey.bytes())
        assertContentEquals(vault.authKey.bytes(), unlocked.authKey.bytes())
        assertEquals(1, vault.header.passwordVersion)
        assertEquals(1, vault.header.recoveryVersion)
    }

    @Test
    fun `a wrong master password fails authentication`() {
        val vault = keyring.create(passwordOf(password))
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithPassword(vault.header, passwordOf("$password!")) }
    }

    @Test
    fun `a new vault unlocks with its formatted recovery key after a round trip through the header encoding`() {
        val vault = keyring.create(passwordOf(password))
        val header = VaultHeader.decode(vault.header.encode())
        val typed = vault.recoveryKey.format().concatToString().lowercase()
        val vaultKey = keyring.unlockWithRecoveryKey(header, RecoveryKey.parse(typed.toCharArray()))
        assertContentEquals(vault.vaultKey.bytes(), vaultKey.bytes())
    }

    @Test
    fun `a wrong recovery key fails authentication`() {
        val vault = keyring.create(passwordOf(password))
        assertFailsWith<CryptoException.AuthenticationFailed> {
            keyring.unlockWithRecoveryKey(vault.header, RecoveryKey.generate(testCrypto))
        }
    }

    @Test
    fun `changing the password re-wraps the vault key only`() {
        val vault = keyring.create(passwordOf(password))
        val change = keyring.changePassword(vault.header, vault.vaultKey, passwordOf("new generated password"))
        val header = change.header
        assertEquals(2, header.passwordVersion)
        assertEquals(1, header.recoveryVersion)
        assertFalse(header.salt.contentEquals(vault.header.salt))
        assertContentEquals(vault.header.wrappedByRecovery, header.wrappedByRecovery)
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithPassword(header, passwordOf(password)) }
        val unlocked = keyring.unlockWithPassword(header, passwordOf("new generated password"))
        assertContentEquals(vault.vaultKey.bytes(), unlocked.vaultKey.bytes())
        assertContentEquals(change.authKey.bytes(), unlocked.authKey.bytes())
        assertFalse(change.authKey.bytes().contentEquals(vault.authKey.bytes()))
        assertContentEquals(vault.vaultKey.bytes(), keyring.unlockWithRecoveryKey(header, vault.recoveryKey).bytes())
    }

    @Test
    fun `replacing the recovery key invalidates the old one and keeps the password`() {
        val vault = keyring.create(passwordOf(password))
        val replacement = keyring.replaceRecoveryKey(vault.header, vault.vaultKey)
        val header = replacement.header
        assertEquals(1, header.passwordVersion)
        assertEquals(2, header.recoveryVersion)
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithRecoveryKey(header, vault.recoveryKey) }
        assertContentEquals(vault.vaultKey.bytes(), keyring.unlockWithRecoveryKey(header, replacement.recoveryKey).bytes())
        assertContentEquals(vault.vaultKey.bytes(), keyring.unlockWithPassword(header, passwordOf(password)).vaultKey.bytes())
    }

    @Test
    fun `an older header replayed after a password change is rejected`() {
        val vault = keyring.create(passwordOf(password))
        val changed = keyring.changePassword(vault.header, vault.vaultKey, passwordOf("new generated password")).header
        assertFailsWith<CryptoException.RollbackDetected> {
            keyring.unlockWithPassword(vault.header, passwordOf(password), highestSeenPasswordVersion = changed.passwordVersion)
        }
    }

    @Test
    fun `a password slot relabelled with a higher version fails authentication`() {
        val vault = keyring.create(passwordOf(password))
        val original = vault.header
        val relabelled = VaultHeader(
            formatVersion = original.formatVersion,
            vaultId = original.vaultId,
            passwordVersion = 2,
            recoveryVersion = original.recoveryVersion,
            passwordHashParameters = original.passwordHashParameters,
            salt = original.salt,
            wrappedByPassword = original.wrappedByPassword,
            wrappedByRecovery = original.wrappedByRecovery,
        )
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithPassword(relabelled, passwordOf(password)) }
    }

    @Test
    fun `swapped slots fail authentication`() {
        val vault = keyring.create(passwordOf(password))
        val original = vault.header
        val swapped = VaultHeader(
            formatVersion = original.formatVersion,
            vaultId = original.vaultId,
            passwordVersion = original.passwordVersion,
            recoveryVersion = original.recoveryVersion,
            passwordHashParameters = original.passwordHashParameters,
            salt = original.salt,
            wrappedByPassword = original.wrappedByRecovery,
            wrappedByRecovery = original.wrappedByPassword,
        )
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithPassword(swapped, passwordOf(password)) }
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithRecoveryKey(swapped, vault.recoveryKey) }
    }

    @Test
    fun `weak password hash parameters are refused when creating a vault`() {
        assertFailsWith<IllegalArgumentException> {
            keyring.create(passwordOf(password), PasswordHashParameters(opsLimit = 1, memLimitBytes = 8192))
        }
    }

    @Test
    fun `results never print secrets`() {
        val vault = keyring.create(passwordOf(password))
        assertFalse(vault.toString().contains(vault.recoveryKey.format().concatToString()))
        assertEquals("RecoveryKey(***)", vault.recoveryKey.toString())
        assertEquals("SymmetricKey(***)", vault.vaultKey.toString())
    }
}
