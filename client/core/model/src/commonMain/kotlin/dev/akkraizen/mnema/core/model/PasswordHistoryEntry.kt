package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
data class PasswordHistoryEntry(
    val password: Secret,
    val replacedAtMillis: Long,
)
