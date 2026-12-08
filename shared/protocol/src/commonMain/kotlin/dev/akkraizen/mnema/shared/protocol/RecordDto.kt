package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class RecordDto(
    val id: String,
    val kind: Int,
    val version: Long,
    val revision: Long,
    val deleted: Boolean,
    val payload: String? = null,
)
