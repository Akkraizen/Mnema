package dev.akkraizen.mnema.ui.transfer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch

private const val MAX_IMPORT_BYTES = 64L * 1024 * 1024

@Composable
internal actual fun rememberFileOpener(onResult: (ByteArray?) -> Unit): (FileDialogRequest) -> Unit {
    val callback by rememberUpdatedState(onResult)
    val scope = rememberCoroutineScope()
    return remember(scope) {
        { request: FileDialogRequest ->
            scope.launch {
                val file = DesktopFileDialogs.pick(request) ?: return@launch
                callback(DesktopFileDialogs.read(file, MAX_IMPORT_BYTES))
            }
        }
    }
}

@Composable
internal actual fun rememberFileSaver(onResult: (Boolean) -> Unit): (FileDialogRequest, String, ByteArray) -> Unit {
    val callback by rememberUpdatedState(onResult)
    val scope = rememberCoroutineScope()
    return remember(scope) {
        { request: FileDialogRequest, name: String, content: ByteArray ->
            scope.launch {
                val file = DesktopFileDialogs.save(request, name)
                callback(file != null && DesktopFileDialogs.write(file, content))
            }
        }
    }
}

@Composable
internal actual fun rememberNamedFileOpener(maxBytes: Long, onResult: (PickedFile?) -> Unit): (FileDialogRequest) -> Unit {
    val callback by rememberUpdatedState(onResult)
    val scope = rememberCoroutineScope()
    return remember(scope, maxBytes) {
        { request: FileDialogRequest ->
            scope.launch {
                val file = DesktopFileDialogs.pick(request) ?: return@launch
                callback(PickedFile(file.name, DesktopFileDialogs.read(file, maxBytes)))
            }
        }
    }
}
