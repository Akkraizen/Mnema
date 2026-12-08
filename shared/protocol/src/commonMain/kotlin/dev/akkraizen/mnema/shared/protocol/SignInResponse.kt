package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class SignInResponse(val deviceId: String, val approved: Boolean, val token: String? = null) {
    override fun toString(): String = "SignInResponse(deviceId=$deviceId, approved=$approved)"
}
