package dev.akkraizen.mnema.ui.transfer

import dev.akkraizen.mnema.presentation.transfer.TransferError
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource

internal val TransferError.message: StringResource
    get() = when (this) {
        TransferError.UNREADABLE -> Res.string.transfer_error_unreadable
        TransferError.ENCRYPTED_EXPORT -> Res.string.transfer_error_encrypted
        TransferError.WRONG_PASSWORD -> Res.string.transfer_error_password
        TransferError.CORRUPTED_BACKUP -> Res.string.transfer_error_corrupted
        TransferError.VAULT_EXISTS -> Res.string.sync_error_vault_exists
        TransferError.FILE_FAILED -> Res.string.transfer_error_file
    }
