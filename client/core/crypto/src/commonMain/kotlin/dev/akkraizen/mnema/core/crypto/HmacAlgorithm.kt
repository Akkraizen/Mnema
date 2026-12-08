package dev.akkraizen.mnema.core.crypto

enum class HmacAlgorithm(val outputBytes: Int) {
    SHA1(20),
    SHA256(32),
    SHA512(64),
}
