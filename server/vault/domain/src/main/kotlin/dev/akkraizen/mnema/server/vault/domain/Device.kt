package dev.akkraizen.mnema.server.vault.domain

data class Device(
    val id: String,
    val name: String,
    val approved: Boolean,
    val createdAtMillis: Long,
    val lastSeenAtMillis: Long,
)
