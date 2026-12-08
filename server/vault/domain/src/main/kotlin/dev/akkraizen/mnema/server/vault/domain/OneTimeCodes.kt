package dev.akkraizen.mnema.server.vault.domain

interface OneTimeCodes {
    fun newSecret(): ByteArray

    fun code(secret: ByteArray, step: Long): String
}
