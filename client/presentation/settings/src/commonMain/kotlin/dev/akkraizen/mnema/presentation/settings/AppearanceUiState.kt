package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.vault.Appearance

data class AppearanceUiState(
    val appearance: Appearance = Appearance.DEFAULT,
    val loaded: Boolean = false,
)
