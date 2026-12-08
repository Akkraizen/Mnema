package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.ItemId

sealed interface EditorSuggestion {
    data class Text(val value: String, val detail: String = "") : EditorSuggestion

    data class MailboxPassword(val mailbox: ItemId, val address: String) : EditorSuggestion
}
