package dev.akkraizen.mnema.core.graph

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class EdgeType(val recoveryChannel: Boolean) {
    @SerialName("recovers_with")
    RECOVERS_WITH(recoveryChannel = true),

    @SerialName("signs_in_with")
    SIGNS_IN_WITH(recoveryChannel = false),

    @SerialName("uses_number")
    USES_NUMBER(recoveryChannel = true),

    @SerialName("uses_email")
    USES_EMAIL(recoveryChannel = true),

    @SerialName("forwards_to")
    FORWARDS_TO(recoveryChannel = true),
}
