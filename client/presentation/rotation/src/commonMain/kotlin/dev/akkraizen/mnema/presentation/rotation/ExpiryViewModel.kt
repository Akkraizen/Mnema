package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.rotation.ExpiryRenewal
import dev.akkraizen.mnema.core.rotation.ExpiryTracker
import dev.akkraizen.mnema.core.rotation.SpendingSummary
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ExpiryViewModel(private val session: VaultSession, private val time: TimeProvider) : ViewModel() {
    private val progress = MutableStateFlow(ExpiryUiState())

    val state: StateFlow<ExpiryUiState> = combine(session.state, progress) { vault, local ->
        val items = (vault as? VaultState.Unlocked)?.items
        val now = time.nowMillis()
        val all = items?.let { ExpiryTracker.entries(it, now) }.orEmpty()
        val matching = items.orEmpty().filter { it.matches(local.query) }.mapTo(mutableSetOf()) { it.id }
        local.copy(
            entries = all.filter { it.itemId in matching },
            total = all.size,
            spending = items?.let { SpendingSummary.of(it, now) }.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ExpiryUiState())

    fun onIntent(intent: ExpiryIntent) {
        session.recordActivity()
        when (intent) {
            is ExpiryIntent.Renew -> renew(intent.id)
            is ExpiryIntent.Search -> progress.update { it.copy(query = intent.query) }
            ExpiryIntent.DismissMessage -> progress.update { it.copy(message = null) }
        }
    }

    private fun renew(id: ItemId) {
        if (id.value in progress.value.renewing) return
        val item = (session.state.value as? VaultState.Unlocked)?.items?.firstOrNull { it.id == id } ?: return
        val renewed = ExpiryRenewal.renew(item.payload, CalendarDate.fromEpochMillisUtc(time.nowMillis())) ?: return
        progress.update { it.copy(renewing = it.renewing + id.value) }
        viewModelScope.launch {
            val message = attempt {
                session.updateItem(id, renewed)
                ExpiryMessage.RENEWED
            }.getOrElse { ExpiryMessage.RENEW_FAILED }
            progress.update { it.copy(renewing = it.renewing - id.value, message = message) }
        }
    }
}
