package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.model.ItemId

sealed interface ExpiryIntent {
    data class Search(val query: String) : ExpiryIntent

    data class Renew(val id: ItemId) : ExpiryIntent

    data object DismissMessage : ExpiryIntent
}
