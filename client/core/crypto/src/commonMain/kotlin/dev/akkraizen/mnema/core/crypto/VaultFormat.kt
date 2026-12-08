package dev.akkraizen.mnema.core.crypto

object VaultFormat {
    const val CURRENT_VERSION = 1
    val SUPPORTED_VERSIONS: Set<Int> = setOf(1)

    internal fun requireSupported(formatVersion: Int) {
        if (formatVersion !in SUPPORTED_VERSIONS) throw CryptoException.UnsupportedFormat(formatVersion)
    }
}
