package dev.akkraizen.mnema.presentation.browser

import dev.akkraizen.mnema.core.browser.BrowserClient
import dev.akkraizen.mnema.core.browser.PairingRequest
import dev.akkraizen.mnema.core.browser.PasskeyApproval

data class BrowserUiState(
    val pending: PairingRequest? = null,
    val clients: List<BrowserClient> = emptyList(),
    val passkey: PasskeyApproval? = null,
    val install: ExtensionInstallState = ExtensionInstallState(),
    val outdatedClientIds: Set<String> = emptySet(),
)
