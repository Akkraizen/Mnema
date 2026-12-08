package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.rotation.CurrencySpending
import dev.akkraizen.mnema.core.rotation.ExpiryEntry

data class ExpiryUiState(
    val entries: List<ExpiryEntry> = emptyList(),
    val total: Int = 0,
    val query: String = "",
    val spending: List<CurrencySpending> = emptyList(),
    val renewing: Set<String> = emptySet(),
    val message: ExpiryMessage? = null,
)
