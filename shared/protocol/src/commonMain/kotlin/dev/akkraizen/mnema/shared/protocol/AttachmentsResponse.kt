package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class AttachmentsResponse(val ids: List<String>)
