package dev.akkraizen.mnema.infra.crypto.sodium

private const val CRYPTO_PWHASH_ALG_ARGON2ID13 = 2

internal fun sodiumPasswordHash(output: ByteArray, password: ByteArray, salt: ByteArray, opsLimit: Long, memLimitBytes: Long): Int =
    callSodiumInt(
        "crypto_pwhash",
        arrayOf(output, output.size.toLong(), password, password.size.toLong(), salt, opsLimit, sizeT(memLimitBytes), CRYPTO_PWHASH_ALG_ARGON2ID13),
    )
