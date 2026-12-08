package dev.akkraizen.mnema.infra.crypto.sodium

import dev.akkraizen.mnema.core.crypto.CryptoException

internal fun sodiumHmac(prefix: String, outputBytes: Int, key: ByteArray, message: ByteArray): ByteArray {
    val state = ByteArray(callSodiumSizeT("${prefix}_statebytes").toInt())
    try {
        requireSuccess(callSodiumInt("${prefix}_init", arrayOf(state, key, sizeT(key.size.toLong()))), "init")
        requireSuccess(callSodiumInt("${prefix}_update", arrayOf(state, message, message.size.toLong())), "update")
        val output = ByteArray(outputBytes)
        requireSuccess(callSodiumInt("${prefix}_final", arrayOf(state, output)), "final")
        return output
    } finally {
        state.fill(0)
    }
}

private fun requireSuccess(result: Int, step: String) {
    if (result != 0) throw CryptoException.OperationFailed("hmac $step")
}
