package dev.akkraizen.mnema.core.crypto

object CryptoSizes {
    const val KEY = 32
    const val NONCE = 24
    const val TAG = 16
    const val SALT = 16
    const val KDF_CONTEXT = 8
    const val SEALED_OVERHEAD = NONCE + TAG
    const val WRAPPED_KEY = KEY + SEALED_OVERHEAD
}
