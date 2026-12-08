package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.Item

sealed interface VaultState {
    data object Loading : VaultState

    data object Absent : VaultState

    data object Locked : VaultState

    data class Unlocked(val items: List<Item>, val trash: List<Item> = emptyList()) : VaultState
}
