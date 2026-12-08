package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class MasterPasswordNormalizationTest {
    private val keyring = VaultKeyring(testCrypto)

    @Test
    fun `a password typed in decomposed form unlocks a vault created with the composed form`() {
        val vault = keyring.create(passwordOf("Café ñandú Ångström"))
        val unlocked = keyring.unlockWithPassword(vault.header, passwordOf("Café ñandú Ångström"))
        assertContentEquals(vault.vaultKey.bytes(), unlocked.vaultKey.bytes())
    }

    @Test
    fun `a composed password unlocks a vault created with the decomposed form`() {
        val vault = keyring.create(passwordOf("йод"))
        val unlocked = keyring.unlockWithPassword(vault.header, passwordOf("йод"))
        assertContentEquals(vault.vaultKey.bytes(), unlocked.vaultKey.bytes())
    }

    @Test
    fun `normalization does not merge different letters`() {
        val vault = keyring.create(passwordOf("été"))
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithPassword(vault.header, passwordOf("èté")) }
        assertFailsWith<CryptoException.AuthenticationFailed> { keyring.unlockWithPassword(vault.header, passwordOf("ete")) }
    }

    @Test
    fun `the derived keys equal those of the nfc utf8 bytes`() {
        val salt = ByteArray(CryptoSizes.SALT) { 9 }
        val parameters = PasswordHashParameters.DEFAULT
        val fromDecomposed = KeyHierarchy(testCrypto).deriveMasterKeys(passwordOf("é"), salt, parameters)
        val masterFromBytes = SymmetricKey.takeOwnership(testCrypto.hashPassword(secretOf("é"), salt, parameters, CryptoSizes.KEY))
        val expectedWrapKey = testCrypto.deriveSubkey(masterFromBytes, 1, "mnemaenc", CryptoSizes.KEY).read { it.copyOf() }
        assertContentEquals(expectedWrapKey, fromDecomposed.wrapKey.bytes())
    }
}
