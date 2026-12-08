package dev.akkraizen.mnema.ui.transfer

import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberFileOpener(onResult: (ByteArray?) -> Unit): (FileDialogRequest) -> Unit

@Composable
internal expect fun rememberFileSaver(onResult: (Boolean) -> Unit): (FileDialogRequest, String, ByteArray) -> Unit

@Composable
internal expect fun rememberNamedFileOpener(maxBytes: Long, onResult: (PickedFile?) -> Unit): (FileDialogRequest) -> Unit
