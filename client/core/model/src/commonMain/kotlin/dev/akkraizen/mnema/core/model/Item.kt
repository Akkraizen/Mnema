package dev.akkraizen.mnema.core.model

import dev.akkraizen.mnema.core.common.TextSearch

data class Item(
    val id: ItemId,
    val payload: ItemPayload,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val deletedAtMillis: Long? = null,
    val favorite: Boolean = false,
    val tags: List<String> = emptyList(),
    val status: ItemStatus = ItemStatus.ACTIVE,
    val attachments: List<Attachment> = emptyList(),
) {
    val inTrash: Boolean
        get() = deletedAtMillis != null

    fun matches(query: String): Boolean = TextSearch.matches(query, payload.searchableText() + tags + attachments.map { it.name })

    fun wipe() {
        payload.wipe()
        attachments.forEach { it.wipe() }
    }
}
