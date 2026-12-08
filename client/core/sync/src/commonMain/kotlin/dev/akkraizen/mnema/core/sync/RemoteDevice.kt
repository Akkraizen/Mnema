package dev.akkraizen.mnema.core.sync

data class RemoteDevice(
    val id: String,
    val name: String,
    val approved: Boolean,
    val createdAtMillis: Long,
    val lastSeenAtMillis: Long,
    val current: Boolean,
)
