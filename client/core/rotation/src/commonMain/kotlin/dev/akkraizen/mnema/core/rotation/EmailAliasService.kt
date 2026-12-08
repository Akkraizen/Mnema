package dev.akkraizen.mnema.core.rotation

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class EmailAliasService(val needsDomain: Boolean) {
    @SerialName("simplelogin")
    SIMPLE_LOGIN(needsDomain = false),

    @SerialName("addy")
    ADDY(needsDomain = true),
}
