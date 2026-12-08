package dev.akkraizen.mnema.ui.transfer

import androidx.compose.ui.Modifier

internal actual fun Modifier.fileDrop(maxBytes: Long, onHover: (Boolean) -> Unit, onDrop: (List<PickedFile>) -> Unit): Modifier = this
