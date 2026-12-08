package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class SignInRequest(val authKey: String, val deviceName: String, val deviceId: String? = null, val secondFactorCode: String? = null) {
    override fun toString(): String = "SignInRequest(deviceName=$deviceName, deviceId=$deviceId)"
}
