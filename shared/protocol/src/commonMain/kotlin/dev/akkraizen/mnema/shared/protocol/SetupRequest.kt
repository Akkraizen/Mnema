package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class SetupRequest(
    val setupToken: String,
    val authKey: String,
    val header: String,
    val prelogin: PreloginResponse,
    val deviceName: String,
) {
    override fun toString(): String = "SetupRequest(deviceName=$deviceName)"
}
