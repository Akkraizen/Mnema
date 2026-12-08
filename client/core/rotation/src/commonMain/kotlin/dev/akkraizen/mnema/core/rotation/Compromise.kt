package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId

data class Compromise(
    val id: RecordId,
    val itemId: ItemId,
    val steps: List<CompromiseStep>,
    val startedAtMillis: Long,
    val updatedAtMillis: Long,
) {
    val finished: Boolean
        get() = steps.all { it.done }

    val next: CompromiseStep?
        get() = steps.firstOrNull { !it.done }
}
