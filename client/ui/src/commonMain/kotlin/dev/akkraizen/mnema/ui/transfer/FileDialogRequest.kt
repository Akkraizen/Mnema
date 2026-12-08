package dev.akkraizen.mnema.ui.transfer

internal class FileDialogRequest(val title: String, extensions: Set<String> = emptySet()) {
    val extensions: Set<String> = extensions.map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() }.toSet()

    fun defaultExtensionFor(fileName: String): String? =
        fileName.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() } ?: extensions.firstOrNull()
}
