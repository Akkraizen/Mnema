package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind

class RemoteRecord(
    val id: RecordId,
    val kind: RecordKind,
    val version: Long,
    val revision: Long,
    val deleted: Boolean,
    payload: ByteArray?,
) {
    private val bytes = payload?.copyOf()

    val payload: ByteArray?
        get() = bytes?.copyOf()

    fun toEncrypted(): EncryptedRecord = EncryptedRecord(kind, id, version, bytes ?: throw SyncException.Rejected())

    override fun toString(): String = "RemoteRecord(id=$id, kind=$kind, version=$version, revision=$revision, deleted=$deleted)"
}
