package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.SecretBytes

interface SyncGateway {
    suspend fun prelogin(server: String): RemotePrelogin

    suspend fun setup(server: String, setupToken: String, authKey: SecretBytes, header: ByteArray, prelogin: RemotePrelogin, deviceName: String): SignInResult

    suspend fun signIn(server: String, authKey: SecretBytes, deviceName: String, deviceId: String?, secondFactorCode: String?): SignInResult

    suspend fun secondFactorEnabled(server: String, token: String): Boolean

    suspend fun beginSecondFactor(server: String, token: String): RemoteSecondFactor

    suspend fun confirmSecondFactor(server: String, token: String, code: String)

    suspend fun disableSecondFactor(server: String, token: String, code: String)

    suspend fun signOut(server: String, token: String)

    suspend fun devices(server: String, token: String): List<RemoteDevice>

    suspend fun approve(server: String, token: String, deviceId: String)

    suspend fun revoke(server: String, token: String, deviceId: String)

    suspend fun header(server: String, token: String): RemoteHeader

    suspend fun replaceHeader(server: String, token: String, replacement: HeaderReplacement): Long

    suspend fun pull(server: String, token: String, since: Long): RemotePull

    suspend fun push(server: String, token: String, uploads: List<RecordUpload>): RemotePush

    suspend fun reminders(server: String, token: String): Set<String>

    suspend fun putReminder(server: String, token: String, id: String, dueAtMillis: Long)

    suspend fun deleteReminder(server: String, token: String, id: String)

    suspend fun attachments(server: String, token: String): Set<String>

    suspend fun putAttachment(server: String, token: String, id: String, blob: ByteArray)

    suspend fun attachment(server: String, token: String, id: String): ByteArray

    suspend fun deleteAttachment(server: String, token: String, id: String)
}
