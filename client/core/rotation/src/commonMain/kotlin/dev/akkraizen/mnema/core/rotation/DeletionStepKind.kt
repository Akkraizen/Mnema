package dev.akkraizen.mnema.core.rotation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class DeletionStepKind {
    @SerialName("move_dependent")
    MOVE_DEPENDENT,

    @SerialName("detach_channel")
    DETACH_CHANNEL,

    @SerialName("delete_on_site")
    DELETE_ON_SITE,
}
