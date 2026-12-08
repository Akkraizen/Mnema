package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.vault.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SetupViewModel(private val settings: SettingsStore) : ViewModel() {
    private val mutableState = MutableStateFlow(SetupUiState())

    val state: StateFlow<SetupUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val kitSaved = settings.read(KIT_SAVED) == TRUE
            val dismissed = settings.read(DISMISSED) == TRUE
            mutableState.update { SetupUiState(kitSaved = it.kitSaved || kitSaved, dismissed = it.dismissed || dismissed, loaded = true) }
        }
    }

    fun onIntent(intent: SetupIntent) {
        when (intent) {
            SetupIntent.KitSaved -> {
                mutableState.update { it.copy(kitSaved = true) }
                viewModelScope.launch { settings.write(KIT_SAVED, TRUE) }
            }
            SetupIntent.Dismiss -> {
                mutableState.update { it.copy(dismissed = true) }
                viewModelScope.launch { settings.write(DISMISSED, TRUE) }
            }
        }
    }

    private companion object {
        const val KIT_SAVED = "setup.kit.saved"
        const val DISMISSED = "setup.dismissed"
        const val TRUE = "true"
    }
}
