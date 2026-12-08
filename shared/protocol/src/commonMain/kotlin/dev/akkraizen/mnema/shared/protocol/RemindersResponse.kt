package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class RemindersResponse(val ids: List<String>)
