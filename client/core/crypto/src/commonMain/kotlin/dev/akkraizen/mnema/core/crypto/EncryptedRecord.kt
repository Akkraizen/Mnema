package dev.akkraizen.mnema.core.crypto

class EncryptedRecord(val kind: RecordKind, val id: RecordId, val version: Long, payload: ByteArray) {
    private val content = payload.copyOf()

    val payload: ByteArray
        get() = content.copyOf()

    val payloadSize: Int
        get() = content.size

    init {
        require(version >= 0) { "A record version must not be negative" }
        require(payload.size >= CryptoSizes.SEALED_OVERHEAD) { "A record payload holds at least a nonce and a tag" }
    }

    override fun toString(): String = "EncryptedRecord(kind=$kind, id=$id, version=$version, payloadSize=$payloadSize)"
}
