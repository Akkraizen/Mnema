package dev.akkraizen.mnema.server.vault.domain

class StoredRecord(
    val id: String,
    val kind: Int,
    val version: Long,
    val revision: Long,
    val deleted: Boolean,
    payload: ByteArray?,
) {
    private val bytes = payload?.copyOf()

    val payload: ByteArray?
        get() = bytes?.copyOf()

    override fun toString(): String = "StoredRecord(id=$id, kind=$kind, version=$version, revision=$revision, deleted=$deleted)"
}
