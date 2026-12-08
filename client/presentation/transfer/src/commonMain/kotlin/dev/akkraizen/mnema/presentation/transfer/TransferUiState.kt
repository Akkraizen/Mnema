package dev.akkraizen.mnema.presentation.transfer

data class TransferUiState(
    val busy: Boolean = false,
    val imported: Int? = null,
    val skipped: Int = 0,
    val exported: Boolean = false,
    val pendingExport: PendingExport? = null,
    val error: TransferError? = null,
)
