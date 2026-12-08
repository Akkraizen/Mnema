package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.RecordId

class FakeSyncServer : SyncGateway {
    private class Device(val id: String, val name: String, var approved: Boolean)

    private class Stored(val record: RemoteRecord)

    private var authKey: ByteArray? = null
    private var prelogin: RemotePrelogin? = null
    private var header: RemoteHeader? = null
    private val devices = linkedMapOf<String, Device>()
    private val tokens = mutableMapOf<String, String>()
    private val records = linkedMapOf<RecordId, Stored>()
    private var revision = 0L
    private var counter = 0

    var online = true

    val recordCount: Int
        get() = records.values.count { !it.record.deleted }

    override suspend fun prelogin(server: String): RemotePrelogin {
        reachable()
        return prelogin ?: throw SyncException.NotSetUp()
    }

    override suspend fun setup(
        server: String,
        setupToken: String,
        authKey: SecretBytes,
        header: ByteArray,
        prelogin: RemotePrelogin,
        deviceName: String,
    ): SignInResult {
        reachable()
        if (setupToken != SETUP_TOKEN) throw SyncException.Forbidden()
        if (this.authKey != null) throw SyncException.AlreadySetUp()
        this.authKey = authKey.read { it.copyOf() }
        this.prelogin = prelogin
        this.header = RemoteHeader(header, 1)
        val device = newDevice(deviceName, approved = true)
        return SignInResult(device.id, newToken(device.id))
    }

    var secondFactorCode: String? = null

    override suspend fun signIn(server: String, authKey: SecretBytes, deviceName: String, deviceId: String?, secondFactorCode: String?): SignInResult {
        reachable()
        val expected = this.authKey ?: throw SyncException.NotSetUp()
        if (!authKey.read { it.contentEquals(expected) }) throw SyncException.Unauthorized()
        val required = this.secondFactorCode
        if (required != null && secondFactorCode == null) throw SyncException.SecondFactorRequired()
        if (required != null && secondFactorCode != required) throw SyncException.SecondFactorInvalid()
        val device = deviceId?.let { devices[it] } ?: newDevice(deviceName, approved = false)
        return SignInResult(device.id, if (device.approved) newToken(device.id) else null)
    }

    override suspend fun secondFactorEnabled(server: String, token: String): Boolean {
        deviceOf(token)
        return secondFactorCode != null
    }

    override suspend fun beginSecondFactor(server: String, token: String): RemoteSecondFactor {
        deviceOf(token)
        return RemoteSecondFactor(SecretBytes.copyOf(ByteArray(32) { 1 }), "SHA256", 6, 30)
    }

    override suspend fun confirmSecondFactor(server: String, token: String, code: String) {
        deviceOf(token)
        secondFactorCode = code
    }

    override suspend fun disableSecondFactor(server: String, token: String, code: String) {
        deviceOf(token)
        if (code != secondFactorCode) throw SyncException.SecondFactorInvalid()
        secondFactorCode = null
    }

    fun revokeAllSessions() = tokens.clear()

    override suspend fun signOut(server: String, token: String) {
        tokens.remove(token)
    }

    override suspend fun devices(server: String, token: String): List<RemoteDevice> {
        val current = deviceOf(token)
        return devices.values.map { RemoteDevice(it.id, it.name, it.approved, 0, 0, it.id == current) }
    }

    override suspend fun approve(server: String, token: String, deviceId: String) {
        deviceOf(token)
        devices.getValue(deviceId).approved = true
    }

    override suspend fun revoke(server: String, token: String, deviceId: String) {
        deviceOf(token)
        devices.remove(deviceId)
        tokens.values.removeAll { it == deviceId }
    }

    override suspend fun header(server: String, token: String): RemoteHeader {
        deviceOf(token)
        return header ?: throw SyncException.NotSetUp()
    }

    override suspend fun replaceHeader(server: String, token: String, replacement: HeaderReplacement): Long {
        deviceOf(token)
        val current = header ?: throw SyncException.NotSetUp()
        if (current.revision != replacement.baseRevision) throw SyncException.StaleHeader()
        val newKey = replacement.newAuthKey
        if (newKey != null) {
            val expected = authKey
            val presented = replacement.currentAuthKey ?: throw SyncException.Unauthorized()
            if (expected == null || !presented.read { it.contentEquals(expected) }) throw SyncException.Unauthorized()
            authKey = newKey.read { it.copyOf() }
        }
        prelogin = replacement.prelogin
        header = RemoteHeader(replacement.content, current.revision + 1)
        return current.revision + 1
    }

    override suspend fun pull(server: String, token: String, since: Long): RemotePull {
        deviceOf(token)
        val changed = records.values.map { it.record }.filter { it.revision > since }.sortedBy { it.revision }
        return RemotePull(changed, revision, complete = false, hasMore = false)
    }

    override suspend fun push(server: String, token: String, uploads: List<RecordUpload>): RemotePush {
        deviceOf(token)
        val applied = linkedMapOf<RecordId, Long>()
        val conflicts = mutableListOf<RemoteRecord>()
        for (upload in uploads) {
            val stored = records[upload.id]?.record
            val conflict = if (stored == null) upload.baseRevision != 0L else stored.revision != upload.baseRevision || upload.version < stored.version
            if (conflict) {
                stored?.let(conflicts::add)
                continue
            }
            revision++
            records[upload.id] = Stored(RemoteRecord(upload.id, upload.kind, upload.version, revision, upload.deleted, upload.payload))
            applied[upload.id] = revision
        }
        return RemotePush(applied, conflicts)
    }

    override suspend fun reminders(server: String, token: String): Set<String> = emptySet()

    override suspend fun putReminder(server: String, token: String, id: String, dueAtMillis: Long) = Unit

    override suspend fun deleteReminder(server: String, token: String, id: String) = Unit

    val attachmentBlobs = mutableMapOf<String, ByteArray>()

    override suspend fun attachments(server: String, token: String): Set<String> {
        deviceOf(token)
        return attachmentBlobs.keys.toSet()
    }

    override suspend fun putAttachment(server: String, token: String, id: String, blob: ByteArray) {
        deviceOf(token)
        attachmentBlobs[id] = blob.copyOf()
    }

    override suspend fun attachment(server: String, token: String, id: String): ByteArray {
        deviceOf(token)
        return attachmentBlobs[id]?.copyOf() ?: throw SyncException.Rejected()
    }

    override suspend fun deleteAttachment(server: String, token: String, id: String) {
        deviceOf(token)
        attachmentBlobs.remove(id)
    }

    private fun reachable() {
        if (!online) throw SyncException.Unreachable()
    }

    private fun deviceOf(token: String): String {
        reachable()
        val id = tokens[token] ?: throw SyncException.Unauthorized()
        if (devices[id]?.approved != true) throw SyncException.Unauthorized()
        return id
    }

    private fun newDevice(name: String, approved: Boolean): Device {
        val device = Device("device-${++counter}", name, approved)
        devices[device.id] = device
        return device
    }

    private fun newToken(deviceId: String): String {
        val token = "token-${++counter}"
        tokens[token] = deviceId
        return token
    }

    companion object {
        const val SETUP_TOKEN = "setup"
    }
}
