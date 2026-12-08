package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.ItemPayload

class ImportResult(val items: List<ImportedItem>, val skipped: Int) {
    val payloads: List<ItemPayload>
        get() = items.map(ImportedItem::payload)

    override fun toString(): String = "ImportResult(items=${items.size}, skipped=$skipped)"
}
