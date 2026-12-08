package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType

data class RecoveryLink(val to: ItemId, val type: EdgeType, val itemType: ItemType, val title: String)
