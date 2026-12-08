package dev.akkraizen.mnema.server.vault.domain

class InMemoryRepositories : AccountRepository, DeviceRepository, SessionRepository {
    private var account: Account? = null
    private val deviceMap = linkedMapOf<String, Device>()
    private val sessionMap = mutableMapOf<String, String>()

    override suspend fun find(): Account? = account

    override suspend fun create(account: Account): Boolean {
        if (this.account != null) return false
        this.account = account
        return true
    }

    override suspend fun replaceHeader(header: ByteArray, baseRevision: Long, prelogin: Prelogin, authHash: String?): Long? {
        val current = account ?: return null
        if (current.header.revision != baseRevision) return null
        val revision = baseRevision + 1
        account = Account(authHash ?: current.authHash, prelogin, StoredHeader(header, revision))
        return revision
    }

    override suspend fun find(id: String): Device? = deviceMap[id]

    override suspend fun all(): List<Device> = deviceMap.values.toList()

    override suspend fun create(device: Device) {
        deviceMap[device.id] = device
    }

    override suspend fun approve(id: String): Boolean {
        val device = deviceMap[id] ?: return false
        deviceMap[id] = device.copy(approved = true)
        return true
    }

    override suspend fun delete(id: String): Boolean {
        sessionMap.values.removeAll { it == id }
        return deviceMap.remove(id) != null
    }

    override suspend fun touch(id: String, nowMillis: Long) {
        deviceMap[id]?.let { deviceMap[id] = it.copy(lastSeenAtMillis = nowMillis) }
    }

    override suspend fun create(tokenDigest: String, deviceId: String, nowMillis: Long) {
        sessionMap[tokenDigest] = deviceId
    }

    override suspend fun deviceFor(tokenDigest: String): String? = sessionMap[tokenDigest]

    override suspend fun revoke(tokenDigest: String) {
        sessionMap.remove(tokenDigest)
    }
}

class InMemoryAttachments : AttachmentRepository {
    val blobs = linkedMapOf<String, ByteArray>()

    override suspend fun ids(): List<String> = blobs.keys.toList()

    override suspend fun read(id: String): ByteArray? = blobs[id]?.copyOf()

    override suspend fun put(id: String, content: ByteArray) {
        blobs[id] = content.copyOf()
    }

    override suspend fun delete(id: String): Boolean = blobs.remove(id) != null
}
