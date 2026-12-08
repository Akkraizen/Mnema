package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class RecoveryHintKind {
    @SerialName("security_question")
    SECURITY_QUESTION,

    @SerialName("trusted_contact")
    TRUSTED_CONTACT,

    @SerialName("other")
    OTHER,
}
