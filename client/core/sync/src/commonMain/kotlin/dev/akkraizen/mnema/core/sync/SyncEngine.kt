package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.ignoring
import dev.akkraizen.mnema.core.common.DispatcherProvider
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.CryptoSizes
import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.KeyHierarchy
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.PasswordHashParameters
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.GraphCodec
import dev.akkraizen.mnema.core.graph.MalformedGraphException
import dev.akkraizen.mnema.core.vault.SettingsStore
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.core.vault.VaultStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SyncEngine(
    private val session: VaultSession,
    private val vaultStore: VaultStore,
    private val syncStore: SyncStore,
    private val settings: SettingsStore,
    private val gateway: SyncGateway,
    private val crypto: Crypto,
    private val dispatchers: DispatcherProvider,
    private val time: TimeProvider,
) {
    private val mutex = Mutex()
    private val mutableStatus = MutableStateFlow<SyncStatus>(SyncStatus.Disconnected)

    private val mutableCompleted = MutableStateFlow(0L)

    val status: StateFlow<SyncStatus> = mutableStatus.asStateFlow()

    val completedSyncs: StateFlow<Long> = mutableCompleted.asStateFlow()

    suspend fun serverAddress(): String? = settings.read(SyncSettings.SERVER)

    suspend fun deviceName(): String? = settings.read(SyncSettings.DEVICE_NAME)

    suspend fun refreshStatus() = mutex.withLock {
        if (mutableStatus.value is SyncStatus.Idle || mutableStatus.value == SyncStatus.Disconnected) {
            mutableStatus.value = idleOrDisconnected()
        }
    }

    fun start(scope: CoroutineScope, debounceMillis: Long = DEBOUNCE_MILLIS, periodMillis: Long = PERIOD_MILLIS): Job = scope.launch {
        launch {
            combine(session.state, session.documentRevision) { state, _ -> state }.collectLatest { state ->
                if (state is VaultState.Unlocked) {
                    delay(debounceMillis)
                    syncQuietly()
                }
            }
        }
        while (true) {
            delay(periodMillis)
            syncQuietly()
        }
    }

    suspend fun connect(server: String, setupToken: String, deviceName: String) = mutex.withLock {
        val authKey = session.authKey() ?: throw SyncException.PasswordRequired()
        authKey.use { key ->
            val header = session.vaultHeader()
            val result = gateway.setup(server, setupToken, key, header.encode(), header.prelogin(), deviceName)
            val token = result.token ?: throw SyncException.Rejected()
            remember(server, result.deviceId, deviceName)
            SyncCredentials(key.copy(), token).use { saveCredentials(it) }
            syncStore.reset()
            syncStore.saveCursor(SyncCursor(revision = 0, headerRevision = FIRST_HEADER_REVISION, headerDirty = false))
        }
        runSync()
    }

    suspend fun join(server: String, password: SecretChars, deviceName: String, secondFactorCode: String? = null): Boolean = mutex.withLock {
        if (vaultStore.loadHeader() != null) throw SyncException.VaultExists()
        val authKey = deriveAuthKey(gateway.prelogin(server), password)
        authKey.use { key ->
            val knownDevice = if (settings.read(SyncSettings.SERVER) == server) settings.read(SyncSettings.DEVICE_ID) else null
            val result = gateway.signIn(server, key, deviceName, knownDevice, secondFactorCode)
            remember(server, result.deviceId, deviceName)
            val token = result.token
            if (token == null) {
                mutableStatus.value = SyncStatus.AwaitingApproval
                return@withLock false
            }
            val remoteHeader = gateway.header(server, token)
            val header = decodeHeader(remoteHeader.content)
            val (records, since) = pullEverything(server, token)
            val live = records.filter { !it.deleted }.associateBy { it.id }.values.toList()
            try {
                session.importRemote(header, live.map { it.toEncrypted() }, password)
            } catch (error: VaultException.Corrupted) {
                throw SyncException.Rejected()
            }
            SyncCredentials(key.copy(), token).use { saveCredentials(it) }
            live.forEach { syncStore.markSynced(it.id, it.revision) }
            syncStore.saveCursor(SyncCursor(revision = since, headerRevision = remoteHeader.revision, headerDirty = false))
            finishSync()
        }
        true
    }

    suspend fun sync() = mutex.withLock { runSync() }

    suspend fun syncNow(): Boolean = mutex.withLock { completes { runSync() } }

    suspend fun resync(): Boolean = mutex.withLock {
        if (settings.read(SyncSettings.SERVER) == null) return@withLock false
        syncStore.saveCursor(syncStore.cursor().copy(revision = 0))
        completes { runSync() }
    }

    suspend fun pendingIds(): Set<RecordId> = syncStore.pending().map { it.id }.toSet()

    suspend fun forget(ids: Collection<RecordId>) = mutex.withLock { ids.forEach { syncStore.forget(it) } }

    private suspend fun completes(block: suspend () -> Unit): Boolean {
        val before = mutableCompleted.value
        block()
        return mutableCompleted.value > before
    }

    suspend fun signInWithCode(code: String) = mutex.withLock {
        val server = settings.read(SyncSettings.SERVER) ?: throw SyncException.NotConnected()
        val credentials = loadCredentials() ?: throw SyncException.PasswordRequired()
        credentials.use { signIn(server, it, code) }
        runSync()
    }

    suspend fun secondFactorEnabled(): Boolean = authorized { server, token -> gateway.secondFactorEnabled(server, token) }

    suspend fun beginSecondFactor(): RemoteSecondFactor = authorized { server, token -> gateway.beginSecondFactor(server, token) }

    suspend fun confirmSecondFactor(code: String) = authorized { server, token -> gateway.confirmSecondFactor(server, token, code) }

    suspend fun disableSecondFactor(code: String) = authorized { server, token -> gateway.disableSecondFactor(server, token, code) }

    suspend fun devices(): List<RemoteDevice> = authorized { server, token -> gateway.devices(server, token) }

    suspend fun approve(deviceId: String) = authorized { server, token -> gateway.approve(server, token, deviceId) }

    suspend fun revoke(deviceId: String) = authorized { server, token -> gateway.revoke(server, token, deviceId) }

    suspend fun isConnected(): Boolean = settings.read(SyncSettings.SERVER) != null

    suspend fun reminders(): Set<String> = authorized { server, token -> gateway.reminders(server, token) }

    suspend fun putReminder(id: String, dueAtMillis: Long) = authorized { server, token -> gateway.putReminder(server, token, id, dueAtMillis) }

    suspend fun deleteReminder(id: String) = authorized { server, token -> gateway.deleteReminder(server, token, id) }

    suspend fun attachments(): Set<String> = authorized { server, token -> gateway.attachments(server, token) }

    suspend fun putAttachment(id: String, blob: ByteArray) = authorized { server, token -> gateway.putAttachment(server, token, id, blob) }

    suspend fun attachment(id: String): ByteArray = authorized { server, token -> gateway.attachment(server, token, id) }

    suspend fun deleteAttachment(id: String) = authorized { server, token -> gateway.deleteAttachment(server, token, id) }

    suspend fun disconnect() = mutex.withLock {
        val server = settings.read(SyncSettings.SERVER)
        val credentials = if (session.state.value is VaultState.Unlocked) loadCredentials() else null
        credentials?.use { stored ->
            val token = stored.token
            if (server != null && token != null) ignoring(SyncException::class) { gateway.signOut(server, token) }
        }
        if (session.state.value is VaultState.Unlocked) session.writeLocalSecret(null)
        listOf(SyncSettings.SERVER, SyncSettings.DEVICE_ID, SyncSettings.LAST_SYNC).forEach { settings.write(it, null) }
        syncStore.saveCursor(SyncCursor())
        mutableStatus.value = SyncStatus.Disconnected
    }

    private suspend fun syncQuietly() = ignoring(SyncException::class, VaultException::class) { sync() }

    private suspend fun runSync() {
        val server = settings.read(SyncSettings.SERVER) ?: return
        if (session.state.value !is VaultState.Unlocked) return
        mutableStatus.value = SyncStatus.Syncing
        try {
            val credentials = loadCredentials() ?: throw SyncException.PasswordRequired()
            credentials.use { exchange(server, it, retry = true) }
        } catch (error: SyncException) {
            mutableStatus.value = statusAfter(error)
        } catch (error: VaultException.Corrupted) {
            mutableStatus.value = SyncStatus.Failed(SyncFailure.CORRUPTED)
        } catch (error: VaultException.NotUnlocked) {
            mutableStatus.value = idleOrDisconnected()
        }
    }

    private fun statusAfter(error: SyncException): SyncStatus = when (error) {
        is SyncException.PasswordRequired -> SyncStatus.NeedsPassword
        is SyncException.SecondFactorRequired -> SyncStatus.NeedsSecondFactor
        is SyncException.Unreachable -> SyncStatus.Failed(SyncFailure.UNREACHABLE)
        is SyncException.Unauthorized -> SyncStatus.Failed(SyncFailure.UNAUTHORIZED)
        else -> SyncStatus.Failed(SyncFailure.REJECTED)
    }

    private suspend fun exchange(server: String, credentials: SyncCredentials, retry: Boolean) {
        val token = credentials.token ?: signIn(server, credentials) ?: return
        try {
            if (!syncHeader(server, token, credentials)) return
            pullChanges(server, token)
            pushChanges(server, token)
            finishSync()
        } catch (error: SyncException.Unauthorized) {
            if (!retry) throw error
            credentials.withToken(null).use { fresh ->
                saveCredentials(fresh)
                exchange(server, fresh, retry = false)
            }
        }
    }

    private suspend fun signIn(server: String, credentials: SyncCredentials, secondFactorCode: String? = null): String? {
        val name = settings.read(SyncSettings.DEVICE_NAME) ?: DEFAULT_DEVICE_NAME
        val result = gateway.signIn(server, credentials.authKey, name, settings.read(SyncSettings.DEVICE_ID), secondFactorCode)
        remember(server, result.deviceId, name)
        val token = result.token
        if (token == null) {
            mutableStatus.value = SyncStatus.AwaitingApproval
            return null
        }
        credentials.withToken(token).use { saveCredentials(it) }
        return token
    }

    private suspend fun syncHeader(server: String, token: String, credentials: SyncCredentials): Boolean {
        val cursor = syncStore.cursor()
        val remote = gateway.header(server, token)
        if (remote.revision > cursor.headerRevision) return adoptRemoteHeader(cursor, remote)
        session.authKey().use { authKey ->
            if (!cursor.headerDirty) {
                if (authKey != null && !credentials.sameKey(authKey)) SyncCredentials(authKey.copy(), token).use { saveCredentials(it) }
                return true
            }
            uploadLocalHeader(server, token, cursor, credentials, authKey ?: throw SyncException.PasswordRequired())
        }
        return true
    }

    private suspend fun adoptRemoteHeader(cursor: SyncCursor, remote: RemoteHeader): Boolean {
        val locked = session.applyRemoteHeader(decodeHeader(remote.content))
        syncStore.saveCursor(cursor.copy(headerRevision = remote.revision, headerDirty = false))
        if (locked) mutableStatus.value = idleOrDisconnected()
        return !locked
    }

    private suspend fun uploadLocalHeader(server: String, token: String, cursor: SyncCursor, credentials: SyncCredentials, authKey: SecretBytes) {
        val header = session.vaultHeader()
        val changesKey = !credentials.sameKey(authKey)
        val replacement = HeaderReplacement(
            content = header.encode(),
            baseRevision = cursor.headerRevision,
            prelogin = header.prelogin(),
            currentAuthKey = if (changesKey) credentials.authKey else null,
            newAuthKey = if (changesKey) authKey else null,
        )
        val revision = try {
            gateway.replaceHeader(server, token, replacement)
        } catch (error: SyncException.StaleHeader) {
            return
        }
        if (changesKey) SyncCredentials(authKey.copy(), token).use { saveCredentials(it) }
        syncStore.saveCursor(syncStore.cursor().copy(headerRevision = revision, headerDirty = false))
    }

    private suspend fun pullChanges(server: String, token: String) {
        var since = syncStore.cursor().revision
        do {
            val pull = gateway.pull(server, token, since)
            apply(pull.records)
            if (pull.complete) dropMissing(pull.records)
            since = pull.revision
            syncStore.saveCursor(syncStore.cursor().copy(revision = since))
        } while (pull.hasMore)
    }

    private suspend fun pushChanges(server: String, token: String) {
        repeat(MAX_PUSH_ROUNDS) {
            val pending = syncStore.pending()
            if (pending.isEmpty()) return
            val records = vaultStore.loadRecords().associateBy { it.id }
            val seen = vaultStore.seenVersions().records
            val uploads = pending.mapNotNull { item -> upload(item, records[item.id], seen[item.id]) }
            for (chunk in uploads.chunked(PUSH_CHUNK)) {
                val result = gateway.push(server, token, chunk)
                result.applied.forEach { (id, revision) -> syncStore.markSynced(id, revision) }
                if (result.conflicts.isNotEmpty()) apply(result.conflicts, conflictsOnly = true)
            }
        }
    }

    private fun upload(pending: PendingRecord, record: EncryptedRecord?, seenVersion: Long?): RecordUpload? = when {
        pending.deleted -> RecordUpload(pending.id, pending.kind, seenVersion ?: 0, pending.serverRevision, deleted = true, payload = null)
        record == null -> null
        else -> RecordUpload(record.id, record.kind, record.version, pending.serverRevision, deleted = false, payload = record.payload)
    }

    private suspend fun apply(records: List<RemoteRecord>, conflictsOnly: Boolean = false) {
        if (records.isEmpty()) return
        val pending = syncStore.pending().associateBy { it.id }
        val upserts = mutableListOf<RemoteRecord>()
        val deletions = mutableListOf<RemoteRecord>()
        val graphMerges = mutableMapOf<RecordId, AccountGraph>()
        for (record in records.associateBy { it.id }.values) {
            val local = pending[record.id]
            val known = local?.serverRevision ?: syncStore.serverRevision(record.id)
            if (!conflictsOnly && record.revision <= known) continue
            if (local != null) resolveConflict(record, graphMerges)
            if (record.deleted) deletions += record else upserts += record
        }
        session.applyRemote(upserts.map { it.toEncrypted() }, deletions.map { it.id })
        upserts.forEach { syncStore.markSynced(it.id, it.revision) }
        deletions.forEach { syncStore.forget(it.id) }
        for ((id, local) in graphMerges) {
            val remote = session.readDocument(id)?.let(::decodeGraph) ?: AccountGraph.EMPTY
            val merged = remote.mergedWith(local)
            if (merged != remote) session.writeDocument(RecordKind.GRAPH, id, GraphCodec.encode(merged))
        }
    }

    private suspend fun resolveConflict(record: RemoteRecord, graphMerges: MutableMap<RecordId, AccountGraph>) {
        when (record.kind) {
            RecordKind.ITEM -> session.keepConflictCopy(record.id)
            RecordKind.GRAPH -> session.readDocument(record.id)?.let(::decodeGraph)?.let { graphMerges[record.id] = it }
            RecordKind.WORKFLOW, RecordKind.HEADER -> Unit
        }
    }

    private suspend fun dropMissing(remote: List<RemoteRecord>) {
        val present = remote.filter { !it.deleted }.map { it.id }.toSet()
        val pending = syncStore.pending().map { it.id }.toSet()
        val missing = vaultStore.loadRecords().map { it.id }.filter { it !in present && it !in pending }
        if (missing.isEmpty()) return
        session.applyRemote(emptyList(), missing)
        missing.forEach { syncStore.forget(it) }
    }

    private suspend fun pullEverything(server: String, token: String): Pair<List<RemoteRecord>, Long> {
        val records = mutableListOf<RemoteRecord>()
        var since = 0L
        do {
            val pull = gateway.pull(server, token, since)
            records += pull.records
            since = pull.revision
        } while (pull.hasMore)
        return records to since
    }

    private suspend fun <T> authorized(block: suspend (String, String) -> T): T = mutex.withLock { withToken(block) }

    private suspend fun <T> withToken(block: suspend (String, String) -> T): T {
        val server = settings.read(SyncSettings.SERVER) ?: throw SyncException.NotConnected()
        val credentials = loadCredentials() ?: throw SyncException.PasswordRequired()
        return credentials.use { stored ->
            val token = stored.token ?: signIn(server, stored) ?: throw SyncException.Unauthorized()
            block(server, token)
        }
    }

    private suspend fun loadCredentials(): SyncCredentials? {
        val stored = session.readLocalSecret()?.let(SyncCredentials::decode)
        if (stored != null) return stored
        return session.authKey()?.let { SyncCredentials(it, null) }
    }

    private suspend fun saveCredentials(credentials: SyncCredentials) {
        val bytes = credentials.encode()
        try {
            session.writeLocalSecret(bytes)
        } finally {
            bytes.fill(0)
        }
    }

    private suspend fun remember(server: String, deviceId: String, deviceName: String) {
        settings.write(SyncSettings.SERVER, server)
        settings.write(SyncSettings.DEVICE_ID, deviceId)
        settings.write(SyncSettings.DEVICE_NAME, deviceName)
    }

    private suspend fun finishSync() {
        val now = time.nowMillis()
        settings.write(SyncSettings.LAST_SYNC, now.toString())
        mutableStatus.value = SyncStatus.Idle(now)
        mutableCompleted.value += 1
    }

    private suspend fun idleOrDisconnected(): SyncStatus =
        if (settings.read(SyncSettings.SERVER) == null) SyncStatus.Disconnected else SyncStatus.Idle(settings.read(SyncSettings.LAST_SYNC)?.toLongOrNull())

    private suspend fun deriveAuthKey(prelogin: RemotePrelogin, password: SecretChars): SecretBytes {
        val parameters = PasswordHashParameters(prelogin.opsLimit, prelogin.memLimitBytes)
        if (!parameters.isAcceptableForVault || prelogin.salt.size != CryptoSizes.SALT) throw SyncException.Rejected()
        val keys = withContext(dispatchers.computation) { KeyHierarchy(crypto).deriveMasterKeys(password, prelogin.salt, parameters) }
        return keys.use { it.authKey.read { bytes -> SecretBytes.copyOf(bytes) } }
    }

    private fun decodeHeader(bytes: ByteArray): VaultHeader = try {
        VaultHeader.decode(bytes)
    } catch (error: CryptoException) {
        throw SyncException.Rejected()
    }

    private fun decodeGraph(bytes: ByteArray): AccountGraph? = try {
        GraphCodec.decode(bytes)
    } catch (error: MalformedGraphException) {
        null
    }

    companion object {
        const val FIRST_HEADER_REVISION = 1L
        const val PUSH_CHUNK = 500
        const val MAX_PUSH_ROUNDS = 3
        const val DEBOUNCE_MILLIS = 3_000L
        const val PERIOD_MILLIS = 5 * 60_000L
        const val DEFAULT_DEVICE_NAME = "Mnema"
    }
}

internal fun VaultHeader.prelogin(): RemotePrelogin = RemotePrelogin(salt, passwordHashParameters.opsLimit, passwordHashParameters.memLimitBytes)
