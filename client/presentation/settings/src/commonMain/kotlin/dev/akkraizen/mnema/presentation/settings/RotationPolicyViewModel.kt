package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.attempt
import dev.akkraizen.mnema.core.rotation.PasswordRotationPolicies
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RotationPolicyViewModel(private val session: VaultSession, private val policies: PasswordRotationPolicies) : ViewModel() {
    private val mutableState = MutableStateFlow(RotationPolicyUiState())

    val state: StateFlow<RotationPolicyUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { reload() }
    }

    fun onIntent(intent: RotationPolicyIntent) {
        session.recordActivity()
        when (intent) {
            RotationPolicyIntent.Refresh -> run { }
            is RotationPolicyIntent.Set -> run { policies.set(intent.tag, intent.days) }
            is RotationPolicyIntent.Remove -> run { policies.set(intent.tag, null) }
            RotationPolicyIntent.DismissError -> mutableState.update { it.copy(failed = false) }
        }
    }

    private fun run(block: suspend () -> Unit) {
        mutableState.update { it.copy(busy = true, failed = false) }
        viewModelScope.launch {
            val failed = attempt { block() }.isFailure
            reload()
            mutableState.update { it.copy(busy = false, failed = failed) }
        }
    }

    private suspend fun reload() {
        val byTag = if (session.state.value is VaultState.Unlocked) attempt { policies.byTag() }.getOrDefault(emptyMap()) else emptyMap()
        val items = (session.state.value as? VaultState.Unlocked)?.items.orEmpty()
        val tags = items.flatMap { it.tags }
            .distinctBy(String::lowercase)
            .filter { tag -> byTag.keys.none { it.equals(tag, ignoreCase = true) } }
            .sortedBy(String::lowercase)
        val list = byTag.map { (tag, days) -> TagRotation(tag, days) }.sortedBy { it.tag.lowercase() }
        mutableState.update { it.copy(policies = list, tags = tags) }
    }
}
