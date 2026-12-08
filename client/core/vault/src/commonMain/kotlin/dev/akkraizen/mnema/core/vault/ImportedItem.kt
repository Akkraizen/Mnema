package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemStatus

class ImportedItem(
    val payload: ItemPayload,
    val tags: List<String> = emptyList(),
    val status: ItemStatus = ItemStatus.ACTIVE,
) {
    override fun toString(): String = "ImportedItem(tags=${tags.size}, status=$status)"
}
