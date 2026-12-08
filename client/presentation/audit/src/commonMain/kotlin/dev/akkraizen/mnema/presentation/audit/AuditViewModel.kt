package dev.akkraizen.mnema.presentation.audit

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.AuditContext
import dev.akkraizen.mnema.core.graph.audit.AuditEngine
import dev.akkraizen.mnema.core.graph.audit.BreachCheck
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.BreachKeyRejected
import dev.akkraizen.mnema.core.graph.audit.TelegramAccountStatus
import dev.akkraizen.mnema.core.graph.audit.TwoFactorDirectory
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.AccountBreachMonitor
import dev.akkraizen.mnema.core.rotation.PasswordRotationPolicies
import dev.akkraizen.mnema.core.rotation.TelegramNumbers
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AuditViewModel(
    private val session: VaultSession,
    storage: GraphStorage,
    private val breachCheck: BreachCheck,
    private val time: TimeProvider,
    policies: PasswordRotationPolicies,
    numbers: TelegramNumbers,
    private val accountMonitor: AccountBreachMonitor,
    private val engine: AuditEngine = AuditEngine(),
    private val directory: TwoFactorDirectory = TwoFactorDirectory.bundled,
) : ViewModel() {
    private val breaches = MutableStateFlow(PasswordChecks())
    private val accounts = MutableStateFlow(AccountChecks())
    private val keyChanges = MutableStateFlow(0)
    private val graph = storage.graph.stateIn(viewModelScope, SharingStarted.Eagerly, AccountGraph.EMPTY)
    private val documents = combine(session.state, session.documentRevision, keyChanges) { vault, _, _ -> vault is VaultState.Unlocked }
        .mapLatest { unlocked -> if (unlocked) DocumentInputs.load(policies, numbers, accountMonitor) else DocumentInputs() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DocumentInputs())

    val state: StateFlow<AuditUiState> = combine(session.state, graph, breaches, accounts, documents) { vault, current, passwords, mailboxes, inputs ->
        val items = (vault as? VaultState.Unlocked)?.items.orEmpty()
        val titles = items.associate { it.id to it.payload.title }
        val context = AuditContext(
            items,
            current.restrictedTo(titles.keys),
            time.nowMillis(),
            passwords.found.filterKeys { it in titles },
            directory,
            inputs.rotationByTag,
            inputs.telegram,
            mailboxes.found.filterKeys { it in titles },
        )
        AuditUiState(
            findings = engine.run(context).map { finding ->
                FindingView(finding.rule, finding.severity, finding.items.mapNotNull { id -> titles[id]?.let { id to it } }, finding.count, finding.details)
            },
            breachStatus = passwords.status,
            breachedCount = passwords.found.count { it.value > 0 },
            checkedPasswords = passwords.found.size,
            accounts = AccountBreachView(
                configured = inputs.breachKeySet,
                status = mailboxes.status,
                checkedAddresses = mailboxes.found.size,
                breachedAddresses = mailboxes.found.count { it.value.isNotEmpty() },
                savingKey = mailboxes.savingKey,
                keyError = mailboxes.keyError,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AuditUiState())

    init {
        viewModelScope.launch {
            session.state.collect { if (it !is VaultState.Unlocked) reset() }
        }
    }

    fun onIntent(intent: AuditIntent) {
        session.recordActivity()
        when (intent) {
            AuditIntent.CheckBreaches -> checkBreaches()
            AuditIntent.CheckAccounts -> checkAccounts()
            is AuditIntent.SaveBreachKey -> saveKey(intent.apiKey)
            AuditIntent.RemoveBreachKey -> removeKey()
        }
    }

    private fun checkBreaches() {
        if (breaches.value.status == BreachStatus.CHECKING) return
        val items = (session.state.value as? VaultState.Unlocked)?.items ?: return
        breaches.update { it.copy(status = BreachStatus.CHECKING) }
        viewModelScope.launch {
            attempt {
                val found = breachCheck.check(items)
                breaches.value = PasswordChecks(found, BreachStatus.CHECKED)
            }.onFailure { breaches.update { it.copy(status = BreachStatus.FAILED) } }
        }
    }

    private fun checkAccounts() {
        if (accounts.value.status == BreachStatus.CHECKING) return
        val items = (session.state.value as? VaultState.Unlocked)?.items ?: return
        accounts.update { it.copy(status = BreachStatus.CHECKING, keyError = null) }
        viewModelScope.launch {
            attempt {
                val found = accountMonitor.check(items)
                accounts.update { it.copy(found = found, status = BreachStatus.CHECKED) }
            }.onFailure { error ->
                accounts.update { it.copy(status = BreachStatus.FAILED, keyError = if (error is BreachKeyRejected) AccountKeyError.REJECTED else null) }
            }
        }
    }

    private fun saveKey(apiKey: SecretChars) {
        if (accounts.value.savingKey) {
            apiKey.wipe()
            return
        }
        accounts.update { it.copy(savingKey = true, keyError = null) }
        viewModelScope.launch {
            val error = apiKey.use { key ->
                attempt {
                    accountMonitor.configure(key)
                    null
                }.getOrElse { failure ->
                    when (failure) {
                        is BreachKeyRejected -> AccountKeyError.REJECTED
                        is BreachCheckUnavailable -> AccountKeyError.UNAVAILABLE
                        else -> AccountKeyError.FAILED
                    }
                }
            }
            accounts.update { it.copy(savingKey = false, keyError = error) }
            keyChanges.update { it + 1 }
        }
    }

    private fun removeKey() {
        viewModelScope.launch {
            attempt { accountMonitor.remove() }
            accounts.value = AccountChecks()
            keyChanges.update { it + 1 }
        }
    }

    private fun reset() {
        breaches.value = PasswordChecks()
        accounts.value = AccountChecks()
    }
}

private data class PasswordChecks(
    val found: Map<ItemId, Int> = emptyMap(),
    val status: BreachStatus = BreachStatus.NOT_CHECKED,
)

private data class AccountChecks(
    val found: Map<ItemId, List<AccountBreach>> = emptyMap(),
    val status: BreachStatus = BreachStatus.NOT_CHECKED,
    val savingKey: Boolean = false,
    val keyError: AccountKeyError? = null,
)

private data class DocumentInputs(
    val rotationByTag: Map<String, Int> = emptyMap(),
    val telegram: List<TelegramAccountStatus> = emptyList(),
    val breachKeySet: Boolean = false,
) {
    companion object {
        suspend fun load(policies: PasswordRotationPolicies, numbers: TelegramNumbers, monitor: AccountBreachMonitor) = DocumentInputs(
            rotationByTag = attempt { policies.byTag() }.getOrDefault(emptyMap()),
            telegram = attempt {
                numbers.tracked().map { TelegramAccountStatus(it.accountId, it.numberId, it.security?.hasPassword) }
            }.getOrDefault(emptyList()),
            breachKeySet = attempt { monitor.isConfigured() }.getOrDefault(false),
        )
    }
}
