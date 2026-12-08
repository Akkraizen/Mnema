package dev.akkraizen.mnema.presentation.settings

sealed interface TrayIntent {
    data class SetCloseToTray(val enabled: Boolean) : TrayIntent
}
