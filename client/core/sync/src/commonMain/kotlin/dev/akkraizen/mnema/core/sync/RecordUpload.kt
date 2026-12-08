package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind

class RecordUpload(
    val id: RecordId,
    val kind: RecordKind,
    val version: Long,
    val baseRevision: Long,
    val deleted: Boolean,
    payload: ByteArray?,
) {
    private val bytes = payload?.copyOf()

    val payload: ByteArray?
        get() = bytes?.copyOf()

    override fun toString(): String = "RecordUpload(id=$id, kind=$kind, version=$version, baseRevision=$baseRevision, deleted=$deleted)"
}
