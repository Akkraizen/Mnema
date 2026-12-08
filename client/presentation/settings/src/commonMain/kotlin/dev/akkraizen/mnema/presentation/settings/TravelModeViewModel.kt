package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.MnemaException
import dev.akkraizen.mnema.core.rotation.TravelException
import dev.akkraizen.mnema.core.rotation.TravelMode
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TravelModeViewModel(private val session: VaultSession, private val travel: TravelMode) : ViewModel() {
    private val mutableState = MutableStateFlow(TravelModeUiState())

    val state: StateFlow<TravelModeUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { travel.state.collect { reload() } }
    }

    fun onIntent(intent: TravelModeIntent) {
        session.recordActivity()
        when (intent) {
            is TravelModeIntent.ToggleTag -> run {
                val current = travel.tags()
                val updated = if (current.any { it.equals(intent.tag, ignoreCase = true) }) current.filterNot { it.equals(intent.tag, ignoreCase = true) } else current + intent.tag
                travel.setTags(updated)
            }
            TravelModeIntent.Enable -> run { travel.enable() }
            TravelModeIntent.Disable -> run { travel.disable() }
            TravelModeIntent.DismissError -> mutableState.update { it.copy(failure = null, failed = false) }
        }
    }

    private fun run(block: suspend () -> Unit) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, failure = null, failed = false) }
        viewModelScope.launch {
            val outcome = try {
                block()
                null
            } catch (error: TravelException) {
                error
            } catch (error: MnemaException) {
                error
            }
            reload()
            mutableState.update { it.copy(busy = false, failure = (outcome as? TravelException)?.failure, failed = outcome != null && outcome !is TravelException) }
        }
    }

    private suspend fun reload() {
        val unlocked = session.state.value as? VaultState.Unlocked
        val selected = if (unlocked == null) emptyList() else travel.tags()
        val items = unlocked?.items.orEmpty() + unlocked?.trash.orEmpty()
        val wanted = selected.map { it.lowercase() }.toSet()
        val available = (items.flatMap { it.tags } + selected).distinctBy(String::lowercase).sortedBy(String::lowercase)
        val travelState = travel.state.value
        mutableState.update {
            it.copy(
                enabled = travelState.enabled,
                hidden = travelState.hidden,
                selectedTags = selected,
                availableTags = available,
                matching = items.count { item -> item.tags.any { tag -> tag.lowercase() in wanted } },
            )
        }
    }
}
