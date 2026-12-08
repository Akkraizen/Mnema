package dev.akkraizen.mnema.core.browser

enum class ExtensionInstallFailure {
    UNSUPPORTED,
    NOT_BUNDLED,
    HOST_NOT_REGISTERED,
    FIREFOX_NOT_SUPPORTED,
    FIREFOX_NOT_STARTED,
    WRITE_FAILED,
}
