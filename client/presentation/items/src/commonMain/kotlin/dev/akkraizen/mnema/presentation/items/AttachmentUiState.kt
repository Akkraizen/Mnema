package dev.akkraizen.mnema.presentation.items

data class AttachmentUiState(
    val busy: Boolean = false,
    val message: AttachmentMessage? = null,
    val export: AttachmentExport? = null,
)
