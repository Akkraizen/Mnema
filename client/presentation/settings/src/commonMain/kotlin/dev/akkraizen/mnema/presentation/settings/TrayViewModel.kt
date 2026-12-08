package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.vault.TraySettings
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TrayViewModel(private val settings: TraySettings) : ViewModel() {
    val closeToTray: StateFlow<Boolean> = settings.closeToTray

    init {
        viewModelScope.launch { settings.load() }
    }

    fun onIntent(intent: TrayIntent) {
        when (intent) {
            is TrayIntent.SetCloseToTray -> viewModelScope.launch { settings.setCloseToTray(intent.enabled) }
        }
    }
}
