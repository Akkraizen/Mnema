package dev.akkraizen.mnema.ui.transfer

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private const val MAX_IMPORT_BYTES = 64 * 1024 * 1024

@Composable
internal actual fun rememberFileOpener(onResult: (ByteArray?) -> Unit): (FileDialogRequest) -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> input.readNBytes(MAX_IMPORT_BYTES + 1) }
        }.getOrNull()?.takeIf { bytes -> bytes.size <= MAX_IMPORT_BYTES }
        callback(bytes)
    }
    return remember { { _: FileDialogRequest -> launcher.launch(arrayOf("*/*")) } }
}

@Composable
internal actual fun rememberFileSaver(onResult: (Boolean) -> Unit): (FileDialogRequest, String, ByteArray) -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val content = pending
        pending = null
        val saved = uri != null && content != null && runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(content) } != null
        }.getOrDefault(false)
        callback(saved)
    }
    return remember {
        { _: FileDialogRequest, name: String, content: ByteArray ->
            pending = content
            launcher.launch(name)
        }
    }
}

@Composable
internal actual fun rememberNamedFileOpener(maxBytes: Long, onResult: (PickedFile?) -> Unit): (FileDialogRequest) -> Unit {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val picked = uri.let {
            val name = runCatching {
                context.contentResolver.query(it, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull() ?: "file"
            val bytes = runCatching {
                context.contentResolver.openInputStream(it)?.use { input -> input.readNBytes((maxBytes + 1).toInt()) }
            }.getOrNull()?.takeIf { bytes -> bytes.size <= maxBytes }
            PickedFile(name, bytes)
        }
        callback(picked)
    }
    return remember { { _: FileDialogRequest -> launcher.launch(arrayOf("*/*")) } }
}
