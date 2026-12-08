package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.TimeProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ScheduledBackups(
    private val session: VaultSession,
    private val folder: BackupFolder,
    private val settings: SettingsStore,
    private val time: TimeProvider,
    private val intervalMillis: Long = DEFAULT_INTERVAL_MILLIS,
    private val keep: Int = DEFAULT_KEEP,
    private val attachments: AttachmentStore? = null,
    private val verifyIntervalMillis: Long = DEFAULT_VERIFY_INTERVAL_MILLIS,
) {
    private val mutex = Mutex()
    private val mutableStatus = MutableStateFlow(BackupStatus(location = folder.location))

    val status: StateFlow<BackupStatus> = mutableStatus.asStateFlow()

    fun start(scope: CoroutineScope): Job = scope.launch {
        load()
        session.state.map { it is VaultState.Unlocked }.distinctUntilChanged().collectLatest { unlocked ->
            while (unlocked) {
                backUpIfDue()
                verifyIfDue()
                delay(CHECK_PERIOD_MILLIS)
            }
        }
    }

    suspend fun load() {
        val enabled = settings.read(ENABLED_KEY)?.toBooleanStrictOrNull() ?: DEFAULT_ENABLED
        val copies = copies()
        val verifiedAt = settings.read(VERIFIED_KEY)?.toLongOrNull()
        val suspended = settings.read(SUSPENDED_KEY)?.toBooleanStrictOrNull() ?: false
        mutableStatus.update {
            it.copy(enabled = enabled, copies = copies.size, lastBackupAtMillis = copies.firstOrNull()?.second, lastVerifiedAtMillis = verifiedAt, suspended = suspended)
        }
    }

    suspend fun setEnabled(enabled: Boolean) {
        settings.write(ENABLED_KEY, enabled.toString())
        mutableStatus.update { it.copy(enabled = enabled) }
        if (enabled) backUpIfDue()
    }

    suspend fun suspendAndPurge() = mutex.withLock {
        settings.write(SUSPENDED_KEY, true.toString())
        copies().forEach { folder.delete(it.first) }
        mutableStatus.update { it.copy(suspended = true, copies = 0, lastBackupAtMillis = null, lastVerifiedAtMillis = null, verificationFailed = false) }
        settings.write(VERIFIED_KEY, null)
    }

    suspend fun resume() = mutex.withLock {
        settings.write(SUSPENDED_KEY, null)
        mutableStatus.update { it.copy(suspended = false) }
    }

    suspend fun backUpIfDue(): Boolean {
        if (!status.value.enabled || status.value.suspended) return false
        val last = copies().firstOrNull()?.second
        if (last != null && time.nowMillis() - last in 0 until intervalMillis) return false
        return backUpNow()
    }

    suspend fun backUpNow(): Boolean = mutex.withLock {
        if (session.state.value !is VaultState.Unlocked || status.value.suspended) return false
        try {
            val now = time.nowMillis()
            folder.write(fileName(now), session.exportBackup(attachments))
            val copies = copies()
            copies.drop(keep).forEach { folder.delete(it.first) }
            mutableStatus.update { it.copy(lastBackupAtMillis = now, copies = copies.size.coerceAtMost(keep), failed = false) }
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            mutableStatus.update { it.copy(failed = true) }
            false
        }
    }

    suspend fun verifyIfDue(): BackupVerification? {
        if (!status.value.enabled || status.value.suspended) return null
        val last = status.value.lastVerifiedAtMillis ?: settings.read(VERIFIED_KEY)?.toLongOrNull()
        if (last != null && time.nowMillis() - last in 0 until verifyIntervalMillis) return null
        return verifyNow()
    }

    suspend fun verifyNow(): BackupVerification? {
        val first = verifyLatest() ?: return null
        if (first != BackupVerification.OTHER_KEY) return first
        if (!backUpNow()) return recordVerification(BackupVerification.CORRUPTED)
        return verifyLatest()
    }

    private suspend fun verifyLatest(): BackupVerification? = mutex.withLock {
        if (session.state.value !is VaultState.Unlocked) return null
        val latest = copies().firstOrNull()?.first ?: return null
        mutableStatus.update { it.copy(verifying = true) }
        try {
            val bytes = folder.read(latest)
            val result = if (bytes == null) BackupVerification.CORRUPTED else session.verifyBackup(bytes)
            if (result == BackupVerification.OTHER_KEY) result else recordVerification(result)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            recordVerification(BackupVerification.CORRUPTED)
        } finally {
            mutableStatus.update { it.copy(verifying = false) }
        }
    }

    private suspend fun recordVerification(result: BackupVerification): BackupVerification {
        if (result == BackupVerification.VERIFIED) {
            val now = time.nowMillis()
            settings.write(VERIFIED_KEY, now.toString())
            mutableStatus.update { it.copy(lastVerifiedAtMillis = now, verificationFailed = false) }
        } else {
            mutableStatus.update { it.copy(verificationFailed = true) }
        }
        return result
    }

    private suspend fun copies(): List<Pair<String, Long>> = folder.list()
        .mapNotNull { name -> millisOf(name)?.let { name to it } }
        .sortedByDescending { it.second }

    companion object {
        const val ENABLED_KEY = "backups.enabled"
        const val VERIFIED_KEY = "backups.verifiedAt"
        const val SUSPENDED_KEY = "backups.suspended"
        const val DEFAULT_VERIFY_INTERVAL_MILLIS = 7 * 24 * 60 * 60 * 1000L
        const val DEFAULT_ENABLED = true
        const val DEFAULT_KEEP = 10
        const val DEFAULT_INTERVAL_MILLIS = 24 * 60 * 60 * 1000L
        const val CHECK_PERIOD_MILLIS = 60 * 60 * 1000L
        private const val PREFIX = "mnema-auto-"

        fun fileName(millis: Long): String = "$PREFIX$millis.${VaultBackup.FILE_EXTENSION}"

        fun millisOf(name: String): Long? =
            name.takeIf { it.startsWith(PREFIX) && it.endsWith(".${VaultBackup.FILE_EXTENSION}") }
                ?.removePrefix(PREFIX)?.removeSuffix(".${VaultBackup.FILE_EXTENSION}")?.toLongOrNull()
    }
}
