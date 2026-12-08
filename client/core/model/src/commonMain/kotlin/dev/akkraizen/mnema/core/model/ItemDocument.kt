package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
internal class ItemDocument(
    val version: Int,
    val payload: ItemPayload,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val deletedAtMillis: Long? = null,
    val favorite: Boolean = false,
    val tags: List<String> = emptyList(),
    val attachments: List<Attachment> = emptyList(),
    val status: ItemStatus = ItemStatus.ACTIVE,
)
