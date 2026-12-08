package dev.akkraizen.mnema.presentation.settings

sealed interface UpdateIntent {
    data object Check : UpdateIntent

    data object InstallNow : UpdateIntent
}
