package dev.akkraizen.mnema.presentation.browser

import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.ExtensionSetup
import dev.akkraizen.mnema.core.browser.FirefoxInstallation

data class ExtensionInstallState(
    val setup: ExtensionSetup = ExtensionSetup.UNSUPPORTED,
    val busy: Boolean = false,
    val failure: ExtensionInstallFailure? = null,
    val openedIn: FirefoxInstallation? = null,
)
