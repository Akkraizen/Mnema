package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

class RecordCipher(private val crypto: Crypto, private val formatVersion: Int = VaultFormat.CURRENT_VERSION) {
    init {
        VaultFormat.requireSupported(formatVersion)
    }

    fun seal(key: SymmetricKey, kind: RecordKind, id: RecordId, version: Long, plaintext: SecretBytes): EncryptedRecord =
        EncryptedRecord(kind, id, version, crypto.encrypt(key, plaintext, RecordAad.build(formatVersion, kind, id, version)))

    fun open(key: SymmetricKey, record: EncryptedRecord, highestSeenVersion: Long? = null): SecretBytes {
        if (highestSeenVersion != null && record.version < highestSeenVersion) {
            throw CryptoException.RollbackDetected(record.version, highestSeenVersion)
        }
        return crypto.decrypt(key, record.payload, RecordAad.build(formatVersion, record.kind, record.id, record.version))
    }
}
