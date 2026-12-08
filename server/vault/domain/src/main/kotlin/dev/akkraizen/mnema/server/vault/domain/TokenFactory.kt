package dev.akkraizen.mnema.server.vault.domain

interface TokenFactory {
    fun newToken(): String

    fun newDeviceId(): String

    fun digest(token: String): String
}
