package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class PreloginResponse(val salt: String, val opsLimit: Long, val memLimitBytes: Long)
