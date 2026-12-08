package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TotpAlgorithm {
    @SerialName("sha1")
    SHA1,

    @SerialName("sha256")
    SHA256,

    @SerialName("sha512")
    SHA512,
}
