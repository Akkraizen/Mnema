package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.MnemaException

sealed class CryptoException(message: String) : MnemaException(message) {
    class AuthenticationFailed : CryptoException("Authentication failed: wrong key or tampered data")

    class RollbackDetected(val version: Long, val highestSeenVersion: Long) :
        CryptoException("Version $version is older than the highest version seen, $highestSeenVersion")

    class MalformedData(reason: String) : CryptoException("Malformed data: $reason")

    class UnsupportedFormat(val formatVersion: Int) : CryptoException("Unsupported vault format version $formatVersion")

    class OperationFailed(operation: String) : CryptoException("Cryptographic operation failed: $operation")
}
