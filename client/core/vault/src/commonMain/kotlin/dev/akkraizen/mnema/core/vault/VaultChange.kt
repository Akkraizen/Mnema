package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.VaultHeader

class VaultChange(
    val header: VaultHeader? = null,
    val upserts: List<EncryptedRecord> = emptyList(),
    val deletions: List<RecordId> = emptyList(),
    val remote: Boolean = false,
) {
    override fun toString(): String = "VaultChange(header=$header, upserts=${upserts.size}, deletions=${deletions.size}, remote=$remote)"
}
