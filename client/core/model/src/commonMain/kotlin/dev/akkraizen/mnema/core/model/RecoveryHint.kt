package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
data class RecoveryHint(
    val kind: RecoveryHintKind,
    val text: Secret,
)
