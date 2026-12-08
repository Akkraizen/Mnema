package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId

sealed interface ItemsIntent {
    data class Search(val query: String) : ItemsIntent

    data class SelectTab(val key: String) : ItemsIntent

    data class Open(val id: ItemId) : ItemsIntent

    data object Close : ItemsIntent

    data class Reveal(val field: FieldId) : ItemsIntent

    data class Hide(val field: FieldId) : ItemsIntent

    data class Copy(val field: FieldId) : ItemsIntent

    data object CopyTotp : ItemsIntent

    data class Delete(val id: ItemId) : ItemsIntent

    data class SetFavorite(val id: ItemId, val favorite: Boolean) : ItemsIntent

    data class SetTags(val id: ItemId, val text: String) : ItemsIntent

    data object Lock : ItemsIntent

    data object DismissMessage : ItemsIntent

    data class Filter(val filter: ItemFilter?) : ItemsIntent

    data class ToggleSelected(val id: ItemId) : ItemsIntent

    data class SelectRange(val id: ItemId, val order: List<ItemId>) : ItemsIntent

    data class SelectAll(val ids: List<ItemId>) : ItemsIntent

    data object ClearSelection : ItemsIntent

    data object DeleteSelected : ItemsIntent

    data class FavoriteSelected(val favorite: Boolean) : ItemsIntent

    data class TagSelected(val text: String) : ItemsIntent

    data class UntagSelected(val tag: String) : ItemsIntent

    data object UndoDelete : ItemsIntent

    data object ClearClipboard : ItemsIntent

    data class CopyPassword(val id: ItemId) : ItemsIntent

    data class CopyUsername(val id: ItemId) : ItemsIntent
}
