package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.update.Updates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UpdateViewModel(private val updates: Updates) : ViewModel() {
    private val installing = MutableStateFlow(false)

    val state: StateFlow<UpdateUiState> = combine(updates.state, installing) { update, busy ->
        UpdateUiState(updates.currentVersion, update, busy)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UpdateUiState(updates.currentVersion, updates.state.value))

    fun onIntent(intent: UpdateIntent) {
        when (intent) {
            UpdateIntent.Check -> if (state.value.canCheck) viewModelScope.launch { updates.check() }
            UpdateIntent.InstallNow -> if (state.value.canInstall) install()
        }
    }

    private fun install() {
        installing.value = true
        viewModelScope.launch {
            try {
                updates.installNow()
            } finally {
                installing.value = false
            }
        }
    }
}
