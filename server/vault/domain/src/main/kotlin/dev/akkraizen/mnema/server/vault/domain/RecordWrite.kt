package dev.akkraizen.mnema.server.vault.domain

class RecordWrite(
    val id: String,
    val kind: Int,
    val version: Long,
    val baseRevision: Long,
    val deleted: Boolean,
    payload: ByteArray?,
) {
    private val bytes = payload?.copyOf()

    val payload: ByteArray?
        get() = bytes?.copyOf()

    fun conflictsWith(stored: StoredRecord?): Boolean = when (stored) {
        null -> baseRevision != 0L
        else -> stored.revision != baseRevision || stored.kind != kind || version < stored.version
    }

    fun isValid(): Boolean =
        id.isNotBlank() && id.length <= MAX_ID_LENGTH && version >= 0 && baseRevision >= 0 && deleted == (payload == null)

    override fun toString(): String = "RecordWrite(id=$id, kind=$kind, version=$version, baseRevision=$baseRevision, deleted=$deleted)"

    companion object {
        const val MAX_ID_LENGTH = 64
    }
}
