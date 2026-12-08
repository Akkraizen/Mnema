package dev.akkraizen.mnema.core.sync

enum class SyncFailure {
    UNREACHABLE,
    UNAUTHORIZED,
    REJECTED,
    CORRUPTED,
}
