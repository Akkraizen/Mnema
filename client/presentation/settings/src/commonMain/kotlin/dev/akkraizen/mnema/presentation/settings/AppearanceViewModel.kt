package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.core.vault.AppearanceSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppearanceViewModel(private val settings: AppearanceSettings) : ViewModel() {
    private val mutableState = MutableStateFlow(AppearanceUiState())

    val state: StateFlow<AppearanceUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val stored = settings.load()
            if (!mutableState.value.loaded) mutableState.value = AppearanceUiState(stored, loaded = true)
        }
    }

    fun onIntent(intent: AppearanceIntent) {
        val current = mutableState.value.appearance
        val next = when (intent) {
            is AppearanceIntent.SetMode -> current.copy(mode = intent.mode)
            is AppearanceIntent.SetAccent -> current.copy(accent = intent.accent)
            is AppearanceIntent.SetPalette -> current.copy(palette = intent.palette)
            is AppearanceIntent.SetDensity -> current.copy(density = intent.density)
            is AppearanceIntent.SetTextSize -> current.copy(textSize = intent.textSize)
        }
        apply(next)
    }

    private fun apply(appearance: Appearance) {
        mutableState.value = AppearanceUiState(appearance, loaded = true)
        viewModelScope.launch { settings.save(appearance) }
    }
}
