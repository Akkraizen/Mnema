package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class SecondFactorStatus(val enabled: Boolean)
