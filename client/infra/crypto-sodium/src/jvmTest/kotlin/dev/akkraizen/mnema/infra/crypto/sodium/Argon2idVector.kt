package dev.akkraizen.mnema.infra.crypto.sodium

internal data class Argon2idVector(
    val name: String,
    val passwordHex: String,
    val saltHex: String,
    val opsLimit: Long,
    val memLimitBytes: Long,
    val outputHex: String,
)
