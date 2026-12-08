package dev.akkraizen.mnema.presentation.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.vault.AttachmentStore
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ItemImporter
import dev.akkraizen.mnema.core.vault.VaultBackup
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TransferViewModel(
    private val session: VaultSession,
    private val importer: ItemImporter,
    private val time: TimeProvider,
    private val attachments: AttachmentStore,
) : ViewModel() {
    private val mutableState = MutableStateFlow(TransferUiState())

    val state: StateFlow<TransferUiState> = mutableState.asStateFlow()

    fun onIntent(intent: TransferIntent) {
        when (intent) {
            is TransferIntent.Import -> run {
                val content = intent.content ?: return@run
                val result = try {
                    importer.parse(intent.format, content)
                } finally {
                    content.fill(0)
                }
                session.addItems(result.items)
                mutableState.update { it.copy(imported = result.items.size, skipped = result.skipped) }
            }
            TransferIntent.Export -> run {
                val date = CalendarDate.fromEpochMillisUtc(time.nowMillis())
                val name = "mnema-%04d-%02d-%02d.%s".replace("%04d", date.year.toString().padStart(4, '0'))
                    .replace("%02d-%02d", date.month.toString().padStart(2, '0') + "-" + date.day.toString().padStart(2, '0'))
                    .replace("%s", VaultBackup.FILE_EXTENSION)
                mutableState.update { it.copy(pendingExport = PendingExport(name, session.exportBackup(attachments))) }
            }
            is TransferIntent.ExportFinished -> mutableState.update {
                it.copy(pendingExport = null, exported = intent.saved, error = if (intent.saved) null else it.error)
            }
            is TransferIntent.Restore -> run {
                val content = intent.content
                intent.password.use { password ->
                    if (content == null) throw FileFailed()
                    session.restoreBackup(content, password, attachments)
                }
            }
            TransferIntent.Dismiss -> mutableState.update { it.copy(imported = null, skipped = 0, exported = false, error = null) }
        }
    }

    private fun run(block: suspend () -> Unit) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, error = null, imported = null, exported = false) }
        viewModelScope.launch {
            val error = try {
                block()
                null
            } catch (error: ImportException.Encrypted) {
                TransferError.ENCRYPTED_EXPORT
            } catch (error: ImportException) {
                TransferError.UNREADABLE
            } catch (error: VaultException.WrongPassword) {
                TransferError.WRONG_PASSWORD
            } catch (error: VaultException.Corrupted) {
                TransferError.CORRUPTED_BACKUP
            } catch (error: VaultException.AlreadyExists) {
                TransferError.VAULT_EXISTS
            } catch (error: FileFailed) {
                TransferError.FILE_FAILED
            }
            mutableState.update { it.copy(busy = false, error = error) }
        }
    }

    private class FileFailed : Exception()
}
