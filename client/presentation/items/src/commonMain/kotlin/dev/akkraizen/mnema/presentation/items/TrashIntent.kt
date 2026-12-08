package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId

sealed interface TrashIntent {
    data class Search(val query: String) : TrashIntent

    data class Restore(val id: ItemId) : TrashIntent

    data class Purge(val id: ItemId) : TrashIntent

    data object Empty : TrashIntent

    data object DismissError : TrashIntent

    data class ToggleSelected(val id: ItemId) : TrashIntent

    data object SelectAll : TrashIntent

    data object ClearSelection : TrashIntent

    data object RestoreSelected : TrashIntent

    data object PurgeSelected : TrashIntent
}
