package dev.akkraizen.mnema.presentation.transfer

sealed interface BackupsIntent {
    data class SetEnabled(val enabled: Boolean) : BackupsIntent

    data object BackUpNow : BackupsIntent

    data object VerifyNow : BackupsIntent
}
