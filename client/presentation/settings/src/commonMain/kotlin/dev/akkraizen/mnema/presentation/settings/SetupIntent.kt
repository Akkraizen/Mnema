package dev.akkraizen.mnema.presentation.settings

sealed interface SetupIntent {
    data object KitSaved : SetupIntent

    data object Dismiss : SetupIntent
}
