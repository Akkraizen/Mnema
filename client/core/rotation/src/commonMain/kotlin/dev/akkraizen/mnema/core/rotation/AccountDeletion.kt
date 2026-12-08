package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId

data class AccountDeletion(
    val id: RecordId,
    val itemId: ItemId,
    val steps: List<DeletionStep>,
    val startedAtMillis: Long,
    val updatedAtMillis: Long,
) {
    val ready: Boolean
        get() = steps.all { it.done }
}
