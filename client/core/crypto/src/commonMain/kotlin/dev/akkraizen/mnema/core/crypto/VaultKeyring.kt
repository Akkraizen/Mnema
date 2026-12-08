package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretChars

class VaultKeyring(private val crypto: Crypto) {
    private val keyHierarchy = KeyHierarchy(crypto)

    fun create(password: SecretChars, parameters: PasswordHashParameters = PasswordHashParameters.DEFAULT): NewVault {
        requireAcceptable(parameters)
        val formatVersion = VaultFormat.CURRENT_VERSION
        val vaultId = RecordId.random(crypto)
        val salt = crypto.randomBytes(CryptoSizes.SALT)
        val vaultKey = crypto.generateKey()
        val recoveryKey = RecoveryKey.generate(crypto)
        val masterKeys = keyHierarchy.deriveMasterKeys(password, salt, parameters)
        val header = masterKeys.wrapKey.use { wrapKey ->
            VaultHeader(
                formatVersion = formatVersion,
                vaultId = vaultId,
                passwordVersion = FIRST_SLOT_VERSION,
                recoveryVersion = FIRST_SLOT_VERSION,
                passwordHashParameters = parameters,
                salt = salt,
                wrappedByPassword = wrap(wrapKey, vaultKey, formatVersion, vaultId, FIRST_SLOT_VERSION),
                wrappedByRecovery = wrap(recoveryKey.key, vaultKey, formatVersion, vaultId, FIRST_SLOT_VERSION),
            )
        }
        return NewVault(header, vaultKey, recoveryKey, masterKeys.authKey)
    }

    fun unlockWithPassword(header: VaultHeader, password: SecretChars, highestSeenPasswordVersion: Long? = null): UnlockedVault {
        rejectRollback(header.passwordVersion, highestSeenPasswordVersion)
        val masterKeys = keyHierarchy.deriveMasterKeys(password, header.salt, header.passwordHashParameters)
        val vaultKey = try {
            masterKeys.wrapKey.use { unwrap(it, header.wrappedByPassword, header, header.passwordVersion) }
        } catch (error: Throwable) {
            masterKeys.wipe()
            throw error
        }
        return UnlockedVault(vaultKey, masterKeys.authKey)
    }

    fun unlockWithRecoveryKey(header: VaultHeader, recoveryKey: RecoveryKey, highestSeenRecoveryVersion: Long? = null): SymmetricKey {
        rejectRollback(header.recoveryVersion, highestSeenRecoveryVersion)
        return unwrap(recoveryKey.key, header.wrappedByRecovery, header, header.recoveryVersion)
    }

    fun changePassword(
        header: VaultHeader,
        vaultKey: SymmetricKey,
        newPassword: SecretChars,
        parameters: PasswordHashParameters = header.passwordHashParameters,
    ): PasswordChange {
        requireAcceptable(parameters)
        val salt = crypto.randomBytes(CryptoSizes.SALT)
        val passwordVersion = header.passwordVersion + 1
        val masterKeys = keyHierarchy.deriveMasterKeys(newPassword, salt, parameters)
        val updated = masterKeys.wrapKey.use { wrapKey ->
            VaultHeader(
                formatVersion = header.formatVersion,
                vaultId = header.vaultId,
                passwordVersion = passwordVersion,
                recoveryVersion = header.recoveryVersion,
                passwordHashParameters = parameters,
                salt = salt,
                wrappedByPassword = wrap(wrapKey, vaultKey, header.formatVersion, header.vaultId, passwordVersion),
                wrappedByRecovery = header.wrappedByRecovery,
            )
        }
        return PasswordChange(updated, masterKeys.authKey)
    }

    fun rotateVaultKey(header: VaultHeader, password: SecretChars): KeyRotation {
        val masterKeys = keyHierarchy.deriveMasterKeys(password, header.salt, header.passwordHashParameters)
        try {
            val previousVaultKey = unwrap(masterKeys.wrapKey, header.wrappedByPassword, header, header.passwordVersion)
            val vaultKey = crypto.generateKey()
            val recoveryKey = RecoveryKey.generate(crypto)
            val passwordVersion = header.passwordVersion + 1
            val recoveryVersion = header.recoveryVersion + 1
            val rotated = VaultHeader(
                formatVersion = header.formatVersion,
                vaultId = header.vaultId,
                passwordVersion = passwordVersion,
                recoveryVersion = recoveryVersion,
                passwordHashParameters = header.passwordHashParameters,
                salt = header.salt,
                wrappedByPassword = wrap(masterKeys.wrapKey, vaultKey, header.formatVersion, header.vaultId, passwordVersion),
                wrappedByRecovery = wrap(recoveryKey.key, vaultKey, header.formatVersion, header.vaultId, recoveryVersion),
            )
            masterKeys.wrapKey.wipe()
            return KeyRotation(rotated, previousVaultKey, vaultKey, recoveryKey, masterKeys.authKey)
        } catch (error: Throwable) {
            masterKeys.wipe()
            throw error
        }
    }

    fun replaceRecoveryKey(header: VaultHeader, vaultKey: SymmetricKey): RecoveryKeyReplacement {
        val recoveryKey = RecoveryKey.generate(crypto)
        val recoveryVersion = header.recoveryVersion + 1
        val updated = VaultHeader(
            formatVersion = header.formatVersion,
            vaultId = header.vaultId,
            passwordVersion = header.passwordVersion,
            recoveryVersion = recoveryVersion,
            passwordHashParameters = header.passwordHashParameters,
            salt = header.salt,
            wrappedByPassword = header.wrappedByPassword,
            wrappedByRecovery = wrap(recoveryKey.key, vaultKey, header.formatVersion, header.vaultId, recoveryVersion),
        )
        return RecoveryKeyReplacement(updated, recoveryKey)
    }

    private fun wrap(wrappingKey: SymmetricKey, vaultKey: SymmetricKey, formatVersion: Int, vaultId: RecordId, slotVersion: Long): ByteArray =
        crypto.encrypt(wrappingKey, vaultKey.material, RecordAad.build(formatVersion, RecordKind.HEADER, vaultId, slotVersion))

    private fun unwrap(wrappingKey: SymmetricKey, wrapped: ByteArray, header: VaultHeader, slotVersion: Long): SymmetricKey {
        val aad = RecordAad.build(header.formatVersion, RecordKind.HEADER, header.vaultId, slotVersion)
        val material = crypto.decrypt(wrappingKey, wrapped, aad)
        if (material.size != CryptoSizes.KEY) {
            material.wipe()
            throw CryptoException.MalformedData("a wrapped key has the wrong size")
        }
        return SymmetricKey.takeOwnership(material)
    }

    private fun rejectRollback(version: Long, highestSeenVersion: Long?) {
        if (highestSeenVersion != null && version < highestSeenVersion) {
            throw CryptoException.RollbackDetected(version, highestSeenVersion)
        }
    }

    private fun requireAcceptable(parameters: PasswordHashParameters) {
        require(parameters.isAcceptableForVault) { "Password hash parameters are below the minimum or above the maximum" }
    }

    private companion object {
        const val FIRST_SLOT_VERSION = 1L
    }
}
