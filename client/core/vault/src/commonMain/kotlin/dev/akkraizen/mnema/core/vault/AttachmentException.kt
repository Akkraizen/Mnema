package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.MnemaException

sealed class AttachmentException(message: String) : MnemaException(message) {
    class TooLarge : AttachmentException("The file is larger than the attachment limit")

    class TooMany : AttachmentException("The item already has the most attachments allowed")

    class Missing : AttachmentException("The attachment is not on this device and could not be downloaded")

    class Damaged : AttachmentException("The attachment does not open with its key")
}
