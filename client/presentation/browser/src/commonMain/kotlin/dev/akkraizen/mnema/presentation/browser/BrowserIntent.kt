package dev.akkraizen.mnema.presentation.browser

import dev.akkraizen.mnema.core.browser.FirefoxInstallation

sealed interface BrowserIntent {
    class Approve(val requestId: String) : BrowserIntent

    class Deny(val requestId: String) : BrowserIntent

    class Revoke(val clientId: String) : BrowserIntent

    class ApprovePasskey(val account: Int) : BrowserIntent

    data object DenyPasskey : BrowserIntent

    data object RefreshInstall : BrowserIntent

    data object RegisterHost : BrowserIntent

    data object RemoveHost : BrowserIntent

    data class InstallIn(val firefox: FirefoxInstallation) : BrowserIntent

    data object DismissInstallMessage : BrowserIntent
}
