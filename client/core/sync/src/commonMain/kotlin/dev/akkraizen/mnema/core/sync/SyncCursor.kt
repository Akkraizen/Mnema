package dev.akkraizen.mnema.core.sync

data class SyncCursor(val revision: Long = 0, val headerRevision: Long = 0, val headerDirty: Boolean = false)
