package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemId

sealed interface AttachmentIntent {
    class Add(val itemId: ItemId, val name: String, val content: ByteArray?) : AttachmentIntent

    data class Export(val itemId: ItemId, val attachmentId: String) : AttachmentIntent

    data class Exported(val saved: Boolean) : AttachmentIntent

    data class Remove(val itemId: ItemId, val attachmentId: String) : AttachmentIntent

    data object DismissMessage : AttachmentIntent
}
