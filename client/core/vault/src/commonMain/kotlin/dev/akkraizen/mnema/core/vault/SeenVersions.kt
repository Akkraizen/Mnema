package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.crypto.RecordId

data class SeenVersions(
    val records: Map<RecordId, Long>,
    val passwordVersion: Long,
    val recoveryVersion: Long,
) {
    companion object {
        val NONE = SeenVersions(records = emptyMap(), passwordVersion = 0, recoveryVersion = 0)
    }
}
