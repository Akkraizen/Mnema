package dev.akkraizen.mnema.core.browser

enum class FirefoxEdition(val acceptsUnsigned: Boolean) {
    ZEN(acceptsUnsigned = false),
    DEVELOPER(acceptsUnsigned = true),
    NIGHTLY(acceptsUnsigned = true),
    ESR(acceptsUnsigned = true),
    RELEASE(acceptsUnsigned = false),
}
