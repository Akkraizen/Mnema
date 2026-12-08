package dev.akkraizen.mnema.presentation.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.browser.BrowserClient
import dev.akkraizen.mnema.core.browser.BrowserExtensionInstaller
import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.core.browser.ExtensionInstallException
import dev.akkraizen.mnema.core.browser.ExtensionVersion
import dev.akkraizen.mnema.core.browser.FirefoxInstallation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
    private val service: BrowserService,
    private val installer: BrowserExtensionInstaller = BrowserExtensionInstaller.NONE,
) : ViewModel() {
    private val install = MutableStateFlow(ExtensionInstallState())

    val state: StateFlow<BrowserUiState> = combine(service.pendingPairing, service.clients, service.passkeyApprovals.pending, install) { pending, clients, passkey, install ->
        BrowserUiState(pending, clients.sortedByDescending { it.lastSeenAtMillis }, passkey, install, outdated(clients, install.setup.bundledVersion))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserUiState())

    init {
        viewModelScope.launch { service.load() }
        viewModelScope.launch { refreshInstall() }
    }

    fun onIntent(intent: BrowserIntent) {
        viewModelScope.launch {
            when (intent) {
                is BrowserIntent.Approve -> service.approve(intent.requestId)
                is BrowserIntent.Deny -> service.deny(intent.requestId)
                is BrowserIntent.Revoke -> service.revoke(intent.clientId)
                is BrowserIntent.ApprovePasskey -> service.passkeyApprovals.respond(intent.account)
                BrowserIntent.DenyPasskey -> service.passkeyApprovals.respond(null)
                BrowserIntent.RefreshInstall -> refreshInstall()
                BrowserIntent.RegisterHost -> installStep { installer.registerHost() }
                BrowserIntent.RemoveHost -> installStep { installer.removeHost() }
                is BrowserIntent.InstallIn -> installStep(openedIn = intent.firefox) { installer.installIn(intent.firefox) }
                BrowserIntent.DismissInstallMessage -> install.update { it.copy(failure = null, openedIn = null) }
            }
        }
    }

    private suspend fun refreshInstall() {
        val setup = try {
            installer.setup()
        } catch (error: ExtensionInstallException) {
            return install.update { it.copy(failure = error.failure) }
        }
        install.update { it.copy(setup = setup) }
    }

    private suspend fun installStep(openedIn: FirefoxInstallation? = null, action: suspend () -> Unit) {
        if (install.value.busy) return
        install.update { it.copy(busy = true, failure = null, openedIn = null) }
        val failure = try {
            action()
            null
        } catch (error: ExtensionInstallException) {
            error.failure
        }
        install.update { it.copy(busy = false, failure = failure, openedIn = if (failure == null) openedIn else null) }
        refreshInstall()
    }

    private fun outdated(clients: List<BrowserClient>, bundled: String?): Set<String> {
        if (bundled == null) return emptySet()
        return clients.filter { client -> client.extensionVersion?.let { ExtensionVersion.isOlder(it, bundled) } == true }.map { it.id }.toSet()
    }
}
