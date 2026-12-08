package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretChars

class KeyHierarchy(private val crypto: Crypto) {
    fun deriveMasterKeys(password: SecretChars, salt: ByteArray, parameters: PasswordHashParameters): MasterKeys {
        require(salt.size == CryptoSizes.SALT) { "A salt must be ${CryptoSizes.SALT} bytes" }
        val masterKey = password.encodeToNfcUtf8().use { encoded ->
            SymmetricKey.takeOwnership(crypto.hashPassword(encoded, salt, parameters, CryptoSizes.KEY))
        }
        return masterKey.use { MasterKeys(wrapKey = derive(it, KeyPurpose.WRAP), authKey = derive(it, KeyPurpose.AUTH)) }
    }

    fun deriveVaultKeys(vaultKey: SymmetricKey): VaultKeys = VaultKeys(
        itemKey = derive(vaultKey, KeyPurpose.ITEM),
        graphKey = derive(vaultKey, KeyPurpose.GRAPH),
        workflowKey = derive(vaultKey, KeyPurpose.WORKFLOW),
    )

    private fun derive(key: SymmetricKey, purpose: KeyPurpose): SymmetricKey =
        SymmetricKey.takeOwnership(crypto.deriveSubkey(key, purpose.subkeyId, purpose.context, CryptoSizes.KEY))
}
