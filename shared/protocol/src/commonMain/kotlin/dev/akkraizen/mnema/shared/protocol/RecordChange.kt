package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class RecordChange(
    val id: String,
    val kind: Int,
    val version: Long,
    val baseRevision: Long,
    val deleted: Boolean,
    val payload: String? = null,
)
