package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TrashViewModel(private val session: VaultSession) : ViewModel() {
    private val local = MutableStateFlow(TrashUiState())

    val state: StateFlow<TrashUiState> = combine(session.state, local) { vault, current ->
        val trash = (vault as? VaultState.Unlocked)?.trash.orEmpty()
        val shown = trash.filter { it.matches(current.query) }
        val present = shown.mapTo(mutableSetOf()) { it.id }
        current.copy(
            total = trash.size,
            entries = shown.map { item ->
                val deletedAt = item.deletedAtMillis ?: 0
                TrashEntry(item.id, item.payload.title, ItemType.of(item.payload), deletedAt, deletedAt + VaultSession.TRASH_RETENTION_MILLIS)
            },
            selected = current.selected intersect present,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TrashUiState())

    fun onIntent(intent: TrashIntent) {
        session.recordActivity()
        when (intent) {
            is TrashIntent.Restore -> run { session.restoreItem(intent.id) }
            is TrashIntent.Purge -> run { session.purgeItem(intent.id) }
            TrashIntent.Empty -> run { session.emptyTrash() }
            is TrashIntent.Search -> local.update { it.copy(query = intent.query) }
            TrashIntent.DismissError -> local.update { it.copy(failed = false) }
            is TrashIntent.ToggleSelected -> local.update { it.copy(selected = SelectionRange.toggle(it.selected, intent.id)) }
            TrashIntent.SelectAll -> local.update { it.copy(selected = state.value.entries.mapTo(mutableSetOf()) { entry -> entry.id }) }
            TrashIntent.ClearSelection -> local.update { it.copy(selected = emptySet()) }
            TrashIntent.RestoreSelected -> runSelected { session.restoreItem(it) }
            TrashIntent.PurgeSelected -> runSelected { session.purgeItem(it) }
        }
    }

    private fun runSelected(action: suspend (ItemId) -> Unit) {
        val ids = state.value.selected.toList()
        if (ids.isEmpty()) return
        run {
            try {
                ids.forEach { action(it) }
            } finally {
                local.update { it.copy(selected = emptySet()) }
            }
        }
    }

    private fun run(block: suspend () -> Unit) {
        if (local.value.busy) return
        local.update { it.copy(busy = true, failed = false) }
        viewModelScope.launch {
            val failed = attempt {
                block()
                false
            }.getOrElse { true }
            local.update { it.copy(busy = false, failed = failed) }
        }
    }
}
