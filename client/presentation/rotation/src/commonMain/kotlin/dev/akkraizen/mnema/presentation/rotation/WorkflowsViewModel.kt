package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.generator.PasswordGenerator
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.rotation.AccountDeletion
import dev.akkraizen.mnema.core.rotation.AccountDeletionEngine
import dev.akkraizen.mnema.core.rotation.Compromise
import dev.akkraizen.mnema.core.rotation.CompromisePlaybook
import dev.akkraizen.mnema.core.rotation.PasswordChange
import dev.akkraizen.mnema.core.rotation.PasswordChangeEngine
import dev.akkraizen.mnema.core.rotation.RotationException
import dev.akkraizen.mnema.core.vault.AutofillFields
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WorkflowsViewModel(
    private val session: VaultSession,
    private val changes: PasswordChangeEngine,
    private val playbook: CompromisePlaybook,
    private val generator: PasswordGenerator,
    private val clipboard: SecretClipboard,
    private val deletion: AccountDeletionEngine,
) : ViewModel() {
    private val mutableState = MutableStateFlow(WorkflowsUiState())
    private var loaded: List<PasswordChange> = emptyList()
    private var revealed: Set<RecordId> = emptySet()

    val state: StateFlow<WorkflowsUiState> = mutableState.asStateFlow()

    fun onIntent(intent: WorkflowsIntent) {
        session.recordActivity()
        when (intent) {
            WorkflowsIntent.Refresh -> run { }
            is WorkflowsIntent.StartPasswordChange -> run {
                if (changes.changeFor(intent.itemId) == null) {
                    val generated = generator.generate()
                    try {
                        changes.start(intent.itemId, generated.secret)
                    } finally {
                        generated.secret.wipe()
                    }
                }
            }
            is WorkflowsIntent.RevealPending -> {
                revealed = revealed + intent.id
                publish()
            }
            is WorkflowsIntent.HidePending -> {
                revealed = revealed - intent.id
                publish()
            }
            is WorkflowsIntent.CopyPending -> {
                val change = loaded.firstOrNull { it.id == intent.id } ?: return
                viewModelScope.launch {
                    val chars = change.pendingPassword.read { it.copyOf() }
                    try {
                        clipboard.copy(chars)
                    } finally {
                        chars.fill('\u0000')
                    }
                    mutableState.update { it.copy(copied = true) }
                }
            }
            is WorkflowsIntent.ConfirmChanged -> run { changes.confirmChanged(intent.id) }
            is WorkflowsIntent.CancelChange -> run { changes.cancel(intent.id) }
            is WorkflowsIntent.StartCompromise -> run { playbook.start(intent.itemId) }
            is WorkflowsIntent.SetStepDone -> run { playbook.setDone(intent.id, intent.itemId, intent.done) }
            is WorkflowsIntent.CloseCompromise -> run { playbook.close(intent.id) }
            is WorkflowsIntent.StartDeletion -> run { deletion.start(intent.itemId) }
            is WorkflowsIntent.SetDeletionStepDone -> run { deletion.setDone(intent.id, intent.step, intent.done) }
            is WorkflowsIntent.FinishDeletion -> run { deletion.finish(intent.id) }
            is WorkflowsIntent.CancelDeletion -> run { deletion.cancel(intent.id) }
            WorkflowsIntent.DismissError -> mutableState.update { it.copy(error = null, copied = false) }
        }
    }

    override fun onCleared() {
        wipeLoaded()
        super.onCleared()
    }

    private fun run(block: suspend () -> Unit) {
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = attempt {
                block()
                null
            }.getOrElse { error ->
                when (error) {
                    is RotationException.InvalidAccount -> WorkflowsError.NOT_A_LOGIN
                    is RotationException.AlreadyRunning -> WorkflowsError.ALREADY_RUNNING
                    else -> WorkflowsError.FAILED
                }
            }
            reload()
            mutableState.update { it.copy(busy = false, error = error) }
        }
    }

    private suspend fun reload() {
        val items = (session.state.value as? VaultState.Unlocked)?.items.orEmpty()
        if (items.isEmpty()) {
            wipeLoaded()
            mutableState.update { it.copy(changes = emptyList(), compromises = emptyList(), deletions = emptyList()) }
            return
        }
        wipeLoaded()
        loaded = changes.changes()
        revealed = revealed.filter { id -> loaded.any { it.id == id } }.toSet()
        val compromises = playbook.playbooks().map { it.toView(items) }
        val deletions = deletion.deletions().map { it.toView(items) }
        mutableState.update { it.copy(compromises = compromises, deletions = deletions) }
        publish()
    }

    private fun publish() {
        val items = (session.state.value as? VaultState.Unlocked)?.items.orEmpty().associateBy { it.id }
        val views = loaded.map { change ->
            val item = items[change.itemId]
            PasswordChangeView(
                id = change.id,
                itemId = change.itemId,
                title = item?.payload?.title.orEmpty(),
                urls = item?.let { AutofillFields.urls(it.payload) }.orEmpty(),
                step = change.step,
                pending = if (change.id in revealed) change.pendingPassword.read { it.concatToString() } else null,
                pendingLength = change.pendingPassword.length,
            )
        }
        val changing = loaded.map { it.itemId }.toSet()
        mutableState.update { state ->
            state.copy(
                changes = views,
                compromises = state.compromises.map { compromise ->
                    compromise.copy(steps = compromise.steps.map { it.copy(changing = it.itemId in changing) })
                },
            )
        }
    }

    private fun Compromise.toView(items: List<Item>): CompromiseView {
        val byId = items.associateBy { it.id }
        val changing = loaded.map { it.itemId }.toSet()
        return CompromiseView(
            id = id,
            itemId = itemId,
            title = byId[itemId]?.payload?.title.orEmpty(),
            steps = steps.map { step ->
                val payload = byId[step.itemId]?.payload
                CompromiseStepView(
                    itemId = step.itemId,
                    title = payload?.title.orEmpty(),
                    type = payload?.let(ItemType::of),
                    done = step.done,
                    compromised = step.itemId == itemId,
                    canChangePassword = payload is Login || payload is EmailAddress,
                    changing = step.itemId in changing,
                )
            },
        )
    }

    private fun AccountDeletion.toView(items: List<Item>): DeletionView {
        val byId = items.associateBy { it.id }
        return DeletionView(
            id = id,
            itemId = itemId,
            title = byId[itemId]?.payload?.title.orEmpty(),
            steps = steps.mapIndexed { index, step ->
                val payload = step.itemId?.let { byId[it] }?.payload
                DeletionStepView(index, step.kind, step.itemId, payload?.title.orEmpty(), payload?.let(ItemType::of), step.done)
            },
        )
    }

    private fun wipeLoaded() {
        loaded.forEach { it.pendingPassword.wipe() }
        loaded = emptyList()
    }
}
