package dev.akkraizen.mnema.core.browser

interface BrowserExtensionInstaller {
    suspend fun setup(): ExtensionSetup

    suspend fun registerHost()

    suspend fun removeHost()

    suspend fun installIn(firefox: FirefoxInstallation)

    companion object {
        val NONE: BrowserExtensionInstaller = object : BrowserExtensionInstaller {
            override suspend fun setup(): ExtensionSetup = ExtensionSetup.UNSUPPORTED

            override suspend fun registerHost() = throw ExtensionInstallException(ExtensionInstallFailure.UNSUPPORTED)

            override suspend fun removeHost() = Unit

            override suspend fun installIn(firefox: FirefoxInstallation) = throw ExtensionInstallException(ExtensionInstallFailure.UNSUPPORTED)
        }
    }
}
