package dev.akkraizen.mnema.presentation.transfer

enum class TransferError {
    UNREADABLE,
    ENCRYPTED_EXPORT,
    WRONG_PASSWORD,
    CORRUPTED_BACKUP,
    VAULT_EXISTS,
    FILE_FAILED,
}
