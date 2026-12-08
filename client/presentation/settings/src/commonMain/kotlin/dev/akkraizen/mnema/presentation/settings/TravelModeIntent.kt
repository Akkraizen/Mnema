package dev.akkraizen.mnema.presentation.settings

sealed interface TravelModeIntent {
    data class ToggleTag(val tag: String) : TravelModeIntent

    data object Enable : TravelModeIntent

    data object Disable : TravelModeIntent

    data object DismissError : TravelModeIntent
}
