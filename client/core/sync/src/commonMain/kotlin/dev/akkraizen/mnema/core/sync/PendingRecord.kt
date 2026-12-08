package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind

data class PendingRecord(val id: RecordId, val kind: RecordKind, val serverRevision: Long, val deleted: Boolean)
