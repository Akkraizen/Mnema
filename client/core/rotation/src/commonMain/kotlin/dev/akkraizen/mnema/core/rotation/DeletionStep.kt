package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.model.ItemId

data class DeletionStep(val kind: DeletionStepKind, val itemId: ItemId?, val done: Boolean)
