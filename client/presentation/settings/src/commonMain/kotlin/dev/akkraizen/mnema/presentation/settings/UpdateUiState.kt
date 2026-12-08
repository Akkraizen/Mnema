package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.update.UpdateState

data class UpdateUiState(
    val currentVersion: String?,
    val update: UpdateState,
    val installing: Boolean = false,
) {
    val available: Boolean
        get() = update !is UpdateState.Unavailable

    val canCheck: Boolean
        get() = available && !installing && update !is UpdateState.Checking && update !is UpdateState.Downloading

    val canInstall: Boolean
        get() = !installing && update is UpdateState.Ready
}
