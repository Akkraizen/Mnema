package dev.akkraizen.mnema.core.vault

data class BackupStatus(
    val enabled: Boolean = ScheduledBackups.DEFAULT_ENABLED,
    val lastBackupAtMillis: Long? = null,
    val copies: Int = 0,
    val location: String = "",
    val failed: Boolean = false,
    val lastVerifiedAtMillis: Long? = null,
    val verificationFailed: Boolean = false,
    val verifying: Boolean = false,
    val suspended: Boolean = false,
)
