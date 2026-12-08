package dev.akkraizen.mnema.server.vault.api

class DevicePrincipal(val deviceId: String, val token: String) {
    override fun toString(): String = "DevicePrincipal(deviceId=$deviceId)"
}
