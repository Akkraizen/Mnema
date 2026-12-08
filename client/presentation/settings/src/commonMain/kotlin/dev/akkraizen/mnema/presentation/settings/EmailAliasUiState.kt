package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.rotation.EmailAliasSetup

data class EmailAliasUiState(
    val setup: EmailAliasSetup? = null,
    val busy: Boolean = false,
    val error: EmailAliasSetupError? = null,
)
