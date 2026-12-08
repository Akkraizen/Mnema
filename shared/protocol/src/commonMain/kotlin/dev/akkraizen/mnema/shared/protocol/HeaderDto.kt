package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class HeaderDto(val header: String, val revision: Long)
