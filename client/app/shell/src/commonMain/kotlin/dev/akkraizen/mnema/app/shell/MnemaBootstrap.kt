package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.common.MnemaException
import dev.akkraizen.mnema.core.common.ignoring
import dev.akkraizen.mnema.core.sync.SyncStatus
import dev.akkraizen.mnema.core.rotation.ReminderSync
import dev.akkraizen.mnema.core.rotation.TravelMode
import dev.akkraizen.mnema.core.sync.SyncEngine
import dev.akkraizen.mnema.core.vault.AutoLockSettings
import dev.akkraizen.mnema.core.vault.Attachments
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.core.Koin

fun Koin.bootstrap(): Job {
    val session = get<VaultSession>()
    val clipboard = get<SecretClipboard>()
    val autoLockSettings = get<AutoLockSettings>()
    val scope = get<CoroutineScope>(APP_SCOPE)
    val sync = get<SyncEngine>()
    val reminders = get<ReminderSync>()
    val attachments = get<Attachments>()
    var syncedThisRun = false
    sync.start(scope)
    get<ScheduledBackups>().start(scope)
    get<TravelMode>().start(scope)
    scope.launch {
        sync.status.collect { status ->
            if (status is SyncStatus.Syncing) syncedThisRun = true
            if (status is SyncStatus.Idle && status.lastSyncedAtMillis != null) {
                ignoring(MnemaException::class) { reminders.run() }
                if (syncedThisRun) ignoring(MnemaException::class) { attachments.reconcile() }
            }
        }
    }
    return scope.launch {
        autoLockSettings.apply(session)
        session.state.collect { state ->
            if (state == VaultState.Locked) clipboard.clearNow()
            if (state is VaultState.Unlocked) ignoring(MnemaException::class) { attachments.cleanUp() }
        }
    }
}
