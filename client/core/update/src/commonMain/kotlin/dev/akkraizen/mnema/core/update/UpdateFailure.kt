package dev.akkraizen.mnema.core.update

enum class UpdateFailure {
    NETWORK,
    BAD_SIGNATURE,
    NO_INSTALLER,
    BAD_CHECKSUM,
    STORAGE,
}
