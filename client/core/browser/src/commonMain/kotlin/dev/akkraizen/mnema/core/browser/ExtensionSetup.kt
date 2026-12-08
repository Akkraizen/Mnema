package dev.akkraizen.mnema.core.browser

data class ExtensionSetup(
    val supported: Boolean,
    val bundledVersion: String?,
    val host: HostRegistration,
    val firefoxes: List<FirefoxInstallation>,
    val signed: Boolean = false,
) {
    val installableFirefoxes: List<FirefoxInstallation> get() = if (signed) firefoxes else firefoxes.filter { it.edition.acceptsUnsigned }

    companion object {
        val UNSUPPORTED = ExtensionSetup(supported = false, bundledVersion = null, host = HostRegistration.MISSING, firefoxes = emptyList())
    }
}
