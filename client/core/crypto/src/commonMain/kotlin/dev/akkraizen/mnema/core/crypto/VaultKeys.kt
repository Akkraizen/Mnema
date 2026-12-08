package dev.akkraizen.mnema.core.crypto

class VaultKeys(val itemKey: SymmetricKey, val graphKey: SymmetricKey, val workflowKey: SymmetricKey) : AutoCloseable {
    fun keyFor(kind: RecordKind): SymmetricKey = when (kind) {
        RecordKind.ITEM -> itemKey
        RecordKind.GRAPH -> graphKey
        RecordKind.WORKFLOW -> workflowKey
        RecordKind.HEADER -> throw IllegalArgumentException("Header slots are wrapped with the password or recovery key")
    }

    fun wipe() {
        itemKey.wipe()
        graphKey.wipe()
        workflowKey.wipe()
    }

    override fun close() = wipe()

    override fun toString(): String = "VaultKeys(***)"
}
