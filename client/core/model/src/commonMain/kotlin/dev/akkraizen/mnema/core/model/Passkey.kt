package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Passkey(
    val credentialId: String,
    val rpId: String,
    val userHandle: String,
    val userName: String = "",
    val privateKey: Secret,
    val createdAtMillis: Long,
)
