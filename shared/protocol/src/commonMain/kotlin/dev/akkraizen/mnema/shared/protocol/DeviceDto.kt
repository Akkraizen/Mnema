package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class DeviceDto(
    val id: String,
    val name: String,
    val approved: Boolean,
    val createdAtMillis: Long,
    val lastSeenAtMillis: Long,
    val current: Boolean,
)
