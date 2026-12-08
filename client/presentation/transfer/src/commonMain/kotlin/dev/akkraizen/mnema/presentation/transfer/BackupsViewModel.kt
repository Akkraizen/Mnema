package dev.akkraizen.mnema.presentation.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.vault.BackupStatus
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class BackupsViewModel(private val session: VaultSession, private val backups: ScheduledBackups) : ViewModel() {
    val state: StateFlow<BackupStatus> = backups.status

    init {
        viewModelScope.launch { backups.load() }
    }

    fun onIntent(intent: BackupsIntent) {
        session.recordActivity()
        viewModelScope.launch {
            when (intent) {
                is BackupsIntent.SetEnabled -> backups.setEnabled(intent.enabled)
                BackupsIntent.BackUpNow -> backups.backUpNow()
                BackupsIntent.VerifyNow -> backups.verifyNow()
            }
        }
    }
}
