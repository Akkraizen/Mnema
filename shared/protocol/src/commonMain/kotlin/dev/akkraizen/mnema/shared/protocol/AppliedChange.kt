package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class AppliedChange(val id: String, val revision: Long)
