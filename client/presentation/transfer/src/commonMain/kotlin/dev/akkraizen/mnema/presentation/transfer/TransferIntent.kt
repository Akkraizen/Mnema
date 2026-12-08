package dev.akkraizen.mnema.presentation.transfer

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.vault.ImportFormat

sealed interface TransferIntent {
    class Import(val format: ImportFormat, val content: ByteArray?) : TransferIntent

    data object Export : TransferIntent

    class ExportFinished(val saved: Boolean) : TransferIntent

    class Restore(val content: ByteArray?, val password: SecretChars) : TransferIntent

    data object Dismiss : TransferIntent
}
