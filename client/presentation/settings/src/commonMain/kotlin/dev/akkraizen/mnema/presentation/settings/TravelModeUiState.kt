package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.rotation.TravelFailure

data class TravelModeUiState(
    val enabled: Boolean = false,
    val hidden: Int = 0,
    val selectedTags: List<String> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val matching: Int = 0,
    val busy: Boolean = false,
    val failure: TravelFailure? = null,
    val failed: Boolean = false,
)
