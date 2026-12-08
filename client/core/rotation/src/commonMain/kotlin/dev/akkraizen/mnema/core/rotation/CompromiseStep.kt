package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.model.ItemId

data class CompromiseStep(val itemId: ItemId, val done: Boolean)
