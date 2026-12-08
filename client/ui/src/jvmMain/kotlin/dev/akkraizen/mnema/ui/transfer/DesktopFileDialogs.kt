package dev.akkraizen.mnema.ui.transfer

import dev.akkraizen.mnema.core.common.attempt
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogParent
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object DesktopFileDialogs {
    private val open = AtomicBoolean(false)

    @Volatile
    private var lastDirectory: File? = null

    suspend fun pick(request: FileDialogRequest): File? = exclusive {
        val settings = settingsFor(request)
        val picked = FileKit.openFilePicker(
            type = FileKitType.File(request.extensions.ifEmpty { null }),
            directory = startDirectory(),
            dialogSettings = settings,
        )
        picked?.file?.also(::rememberDirectoryOf)
    }

    suspend fun save(request: FileDialogRequest, suggestedName: String): File? = exclusive {
        val settings = settingsFor(request)
        val defaultExtension = request.defaultExtensionFor(suggestedName)
        val chosen = FileKit.openFileSaver(
            suggestedName = suggestedName,
            defaultExtension = defaultExtension,
            allowedExtensions = defaultExtension?.let { request.extensions + it },
            directory = startDirectory(),
            dialogSettings = settings,
        )
        chosen?.file?.also(::rememberDirectoryOf)
    }

    suspend fun read(file: File, maxBytes: Long): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { file.takeIf { it.isFile && it.length() <= maxBytes }?.readBytes() }.getOrNull()
    }

    suspend fun write(file: File, content: ByteArray): Boolean = withContext(Dispatchers.IO) {
        runCatching { file.writeBytes(content) }.isSuccess
    }

    private suspend fun exclusive(block: suspend () -> File?): File? {
        if (!open.compareAndSet(false, true)) return null
        return try {
            attempt { block() }.getOrNull()
        } finally {
            open.set(false)
        }
    }

    private fun settingsFor(request: FileDialogRequest): FileKitDialogSettings =
        FileKitDialogSettings(title = request.title, parent = activeWindow()?.let(FileKitDialogParent::awt))

    private fun activeWindow(): Window? =
        KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow?.takeIf { it.isDisplayable }

    private fun startDirectory(): PlatformFile? = lastDirectory?.takeIf { it.isDirectory }?.let(::PlatformFile)

    private fun rememberDirectoryOf(file: File) {
        lastDirectory = file.absoluteFile.parentFile
    }
}
