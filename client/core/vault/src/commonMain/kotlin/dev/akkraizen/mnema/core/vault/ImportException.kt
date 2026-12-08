package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.MnemaException

sealed class ImportException(message: String) : MnemaException(message) {
    class Unreadable : ImportException("the file is not in the expected format")

    class Encrypted : ImportException("the export is encrypted; export it without a password")
}
