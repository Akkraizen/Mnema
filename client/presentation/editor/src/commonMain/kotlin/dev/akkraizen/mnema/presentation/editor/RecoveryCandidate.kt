package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType

data class RecoveryCandidate(val id: ItemId, val itemType: ItemType, val title: String) {
    fun matches(query: String): Boolean {
        val terms = query.trim().lowercase().split(WHITESPACE).filter { it.isNotEmpty() }
        val haystack = title.lowercase()
        return terms.all { it in haystack }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
