package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.DispatcherProvider
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.common.TitleOrder
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.CryptoSizes
import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.KeyRotation
import dev.akkraizen.mnema.core.crypto.KeyHierarchy
import dev.akkraizen.mnema.core.crypto.RecordCipher
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.RecoveryKey
import dev.akkraizen.mnema.core.crypto.SymmetricKey
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.crypto.VaultKeyring
import dev.akkraizen.mnema.core.crypto.VaultKeys
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemCodec
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.model.ItemUsage
import dev.akkraizen.mnema.core.model.Attachment
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class VaultSession(
    private val store: VaultStore,
    private val crypto: Crypto,
    private val dispatchers: DispatcherProvider,
    private val time: TimeProvider,
    private val scope: CoroutineScope,
    autoLockPolicy: AutoLockPolicy = AutoLockPolicy.DEFAULT,
    private val deviceKeyStore: DeviceKeyStore? = null,
) {
    private val keyring = VaultKeyring(crypto)
    private val hierarchy = KeyHierarchy(crypto)
    private val reader = VaultRecordReader(crypto)
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow<VaultState>(VaultState.Loading)

    @Volatile
    private var open: OpenVault? = null

    @Volatile
    private var autoLockJob: Job? = null

    val state: StateFlow<VaultState> = mutableState.asStateFlow()

    private val mutableDocumentRevision = MutableStateFlow(0L)

    val documentRevision: StateFlow<Long> = mutableDocumentRevision.asStateFlow()

    var autoLockPolicy: AutoLockPolicy = autoLockPolicy
        set(value) {
            field = value
            recordActivity()
        }

    suspend fun load() = mutex.withLock {
        if (open == null) {
            mutableState.value = if (storage { store.loadHeader() } == null) VaultState.Absent else VaultState.Locked
        }
    }

    suspend fun create(password: SecretChars): RecoveryKey = mutex.withLock {
        if (storage { store.loadHeader() } != null) throw VaultException.AlreadyExists()
        val vault = computation { keyring.create(password) }
        try {
            storage { store.commit(VaultChange(header = vault.header)) }
            openWith(vault.header, vault.vaultKey, SeenVersions.NONE, vault.authKey)
        } catch (error: Throwable) {
            vault.recoveryKey.wipe()
            vault.authKey.wipe()
            throw error
        }
        vault.recoveryKey
    }

    suspend fun unlock(password: SecretChars) = mutex.withLock {
        val header = requireHeader()
        val seen = storage { store.seenVersions() }
        val unlocked = computation {
            translate(::wrongPassword) { keyring.unlockWithPassword(header, password, seen.passwordVersion) }
        }
        openWith(header, unlocked.vaultKey, seen, unlocked.authKey)
    }

    suspend fun unlockWithRecoveryKey(recoveryKey: RecoveryKey, newPassword: SecretChars) = mutex.withLock {
        val header = requireHeader()
        val seen = storage { store.seenVersions() }
        val vaultKey = computation {
            translate(::wrongRecoveryKey) { keyring.unlockWithRecoveryKey(header, recoveryKey, seen.recoveryVersion) }
        }
        try {
            val change = computation { keyring.changePassword(header, vaultKey, newPassword) }
            storage { store.commit(VaultChange(header = change.header)) }
            openWith(change.header, vaultKey, seen, change.authKey)
        } catch (error: Throwable) {
            vaultKey.wipe()
            throw error
        }
    }

    suspend fun unlockWithDevice() = mutex.withLock {
        val header = requireHeader()
        val vaultKey = openDeviceKey()
        val seen = storage { store.seenVersions() }
        openWith(header, vaultKey, seen, null)
    }

    suspend fun deviceUnlockStatus(): DeviceUnlockStatus {
        val keyStore = deviceKeyStore ?: return DeviceUnlockStatus.UNSUPPORTED
        if (!keyStore.isAvailable()) return DeviceUnlockStatus.UNSUPPORTED
        return if (storage { store.loadDeviceUnlock() } != null) DeviceUnlockStatus.ENABLED else DeviceUnlockStatus.AVAILABLE
    }

    suspend fun enableDeviceUnlock(password: SecretChars) = mutex.withLock {
        val vault = requireOpen()
        val keyStore = deviceKeyStore?.takeIf { it.isAvailable() } ?: throw DeviceKeyException.Unavailable()
        verifyPassword(vault.header, password)
        val material = vault.vaultKey.read { SecretBytes.copyOf(it) }
        val sealed = try {
            keyStore.seal(material)
        } finally {
            material.wipe()
        }
        storage { store.saveDeviceUnlock(sealed) }
        recordActivity()
    }

    suspend fun disableDeviceUnlock() = mutex.withLock { forgetDeviceUnlock() }

    suspend fun reauthenticate(password: SecretChars) = mutex.withLock {
        val vault = requireOpen()
        verifyPassword(vault.header, password)
        recordActivity()
    }

    suspend fun lock() = mutex.withLock { lockNow() }

    suspend fun graphDocumentId(): RecordId = mutex.withLock { requireOpen().header.vaultId }

    suspend fun documentIds(kind: RecordKind): List<RecordId> = mutex.withLock {
        requireOpen().documents.filterValues { it.kind == kind }.keys.sortedBy { it.toString() }
    }

    suspend fun readDocument(id: RecordId): ByteArray? = mutex.withLock { requireOpen().documents[id]?.content?.copyOf() }

    suspend fun writeDocument(kind: RecordKind, id: RecordId, content: ByteArray) = mutex.withLock {
        require(kind == RecordKind.GRAPH || kind == RecordKind.WORKFLOW) { "Only graph and workflow documents are stored this way" }
        val vault = requireOpen()
        val existing = vault.documents[id]
        require(existing == null || existing.kind == kind) { "A document cannot change its kind" }
        val version = (existing?.version ?: 0) + 1
        val copy = content.copyOf()
        val record = computation {
            SecretBytes.copyOf(copy).use { plaintext -> vault.cipher.seal(vault.keys.keyFor(kind), kind, id, version, plaintext) }
        }
        storage { store.commit(VaultChange(upserts = listOf(record))) }
        existing?.content?.fill(0)
        vault.documents[id] = OpenDocument(kind, copy, version)
        documentsChanged()
        recordActivity()
    }

    suspend fun deleteDocument(id: RecordId) = mutex.withLock {
        val vault = requireOpen()
        val existing = vault.documents[id] ?: return@withLock
        storage { store.commit(VaultChange(deletions = listOf(id))) }
        existing.content.fill(0)
        vault.documents.remove(id)
        documentsChanged()
        recordActivity()
    }

    suspend fun addItem(payload: ItemPayload, tags: List<String> = emptyList(), status: ItemStatus = ItemStatus.ACTIVE): Item = mutex.withLock {
        val vault = requireOpen()
        val now = time.nowMillis()
        val item = Item(newItemId(), payload, now, now, tags = ItemTags.normalize(tags), status = status)
        persist(vault, item, version = 1)
        item
    }

    suspend fun updateItem(id: ItemId, payload: ItemPayload, tags: List<String>? = null, status: ItemStatus? = null): Item = mutex.withLock {
        val vault = requireOpen()
        val existing = vault.anyItem(id)
        val item = existing.item.copy(
            payload = payload,
            updatedAtMillis = time.nowMillis(),
            tags = tags?.let(ItemTags::normalize) ?: existing.item.tags,
            status = status ?: existing.item.status,
        )
        persist(vault, item, version = existing.version + 1)
        item
    }

    suspend fun deleteItem(id: ItemId) = mutex.withLock {
        val vault = requireOpen()
        val existing = vault.activeItem(id)
        persist(vault, existing.item.copy(deletedAtMillis = time.nowMillis()), version = existing.version + 1)
    }

    suspend fun setFavorite(id: ItemId, favorite: Boolean): Item = mark(id) { it.copy(favorite = favorite) }

    suspend fun setTags(id: ItemId, tags: List<String>): Item = mark(id) { it.copy(tags = ItemTags.normalize(tags)) }

    suspend fun setAttachments(id: ItemId, attachments: List<Attachment>): Item = mark(id) { it.copy(attachments = attachments) }

    suspend fun markUsed(id: ItemId) = mutex.withLock {
        val vault = open ?: return@withLock
        val existing = vault.items[id]?.takeUnless { it.item.inTrash } ?: return@withLock
        val payload = ItemUsage.markedUsed(existing.item.payload, time.nowMillis()) ?: return@withLock
        persist(vault, existing.item.copy(payload = payload), version = existing.version + 1)
    }

    private suspend fun mark(id: ItemId, change: (Item) -> Item): Item = mutex.withLock {
        val vault = requireOpen()
        val existing = vault.activeItem(id)
        val item = change(existing.item)
        if (item != existing.item) persist(vault, item, version = existing.version + 1)
        item
    }

    suspend fun restoreItem(id: ItemId): Item = mutex.withLock {
        val vault = requireOpen()
        val existing = vault.trashedItem(id)
        val item = existing.item.copy(deletedAtMillis = null)
        persist(vault, item, version = existing.version + 1)
        item
    }

    suspend fun purgeItem(id: ItemId) = mutex.withLock {
        val vault = requireOpen()
        purge(vault, listOf(vault.trashedItem(id).item.id))
    }

    suspend fun emptyTrash(): Int = mutex.withLock {
        val vault = requireOpen()
        val trashed = vault.items.values.filter { it.item.inTrash }.map { it.item.id }
        if (trashed.isNotEmpty()) purge(vault, trashed)
        trashed.size
    }

    private suspend fun purgeExpiredTrash(vault: OpenVault) {
        val cutoff = time.nowMillis() - TRASH_RETENTION_MILLIS
        val expired = vault.items.values.filter { (it.item.deletedAtMillis ?: return@filter false) <= cutoff }.map { it.item.id }
        if (expired.isNotEmpty()) purge(vault, expired)
    }

    private suspend fun purge(vault: OpenVault, ids: List<ItemId>) {
        storage { store.commit(VaultChange(deletions = ids.map { it.toRecordId() })) }
        ids.forEach { id -> vault.items.remove(id)?.item?.wipe() }
        publish(vault)
        recordActivity()
    }

    suspend fun authKey(): SecretBytes? = mutex.withLock { open?.authKey?.read { SecretBytes.copyOf(it) } }

    suspend fun vaultHeader(): VaultHeader = mutex.withLock { requireHeader() }

    suspend fun readLocalSecret(): ByteArray? = mutex.withLock {
        val vault = requireOpen()
        val record = storage { store.loadLocalSecret() } ?: return@withLock null
        computation {
            try {
                vault.cipher.open(vault.keys.keyFor(RecordKind.WORKFLOW), record).use { plaintext -> plaintext.read { it.copyOf() } }
            } catch (error: CryptoException) {
                null
            }
        }
    }

    suspend fun writeLocalSecret(content: ByteArray?) = mutex.withLock {
        val vault = requireOpen()
        if (content == null) {
            storage { store.saveLocalSecret(null) }
            return@withLock
        }
        val version = (storage { store.loadLocalSecret() }?.version ?: 0) + 1
        val record = computation {
            SecretBytes.copyOf(content).use { plaintext ->
                vault.cipher.seal(vault.keys.keyFor(RecordKind.WORKFLOW), RecordKind.WORKFLOW, vault.header.vaultId, version, plaintext)
            }
        }
        storage { store.saveLocalSecret(record) }
    }

    suspend fun importRemote(header: VaultHeader, records: List<EncryptedRecord>, password: SecretChars, attachments: Map<String, ByteArray> = emptyMap()) = mutex.withLock {
        if (storage { store.loadHeader() } != null) throw VaultException.AlreadyExists()
        val unlocked = computation { translate(::wrongPassword) { keyring.unlockWithPassword(header, password) } }
        try {
            computation { reader.verifyImport(header, unlocked.vaultKey, records, attachments) }
            storage { store.commit(VaultChange(header = header, upserts = records.filter { it.kind != RecordKind.HEADER }, remote = true)) }
        } catch (error: Throwable) {
            unlocked.close()
            throw error
        }
        openWith(header, unlocked.vaultKey, storage { store.seenVersions() }, unlocked.authKey)
    }

    suspend fun applyRemote(upserts: List<EncryptedRecord>, deletions: List<RecordId>) = mutex.withLock {
        val vault = requireOpen()
        val accepted = upserts.filter { it.kind != RecordKind.HEADER }
        val seen = storage { store.seenVersions() }
        val openedItems = LinkedHashMap<ItemId, OpenItem>()
        val openedDocuments = LinkedHashMap<RecordId, OpenDocument>()
        try {
            computation { reader.openAll(vault.cipher, vault.keys, accepted, seen, openedItems, openedDocuments) }
            storage { store.commit(VaultChange(upserts = accepted, deletions = deletions, remote = true)) }
        } catch (error: Throwable) {
            wipe(openedItems, openedDocuments)
            throw error
        }
        vault.items.putAll(openedItems)
        openedDocuments.forEach { (id, document) ->
            vault.documents[id]?.content?.fill(0)
            vault.documents[id] = document
        }
        for (id in deletions) {
            vault.items.remove(id.toItemId())
            vault.documents.remove(id)?.content?.fill(0)
        }
        publish(vault)
        documentsChanged()
    }

    suspend fun evict(ids: Collection<ItemId>) = mutex.withLock {
        val vault = requireOpen()
        val present = ids.distinct().filter { it in vault.items }
        if (present.isEmpty()) return@withLock
        storage { store.commit(VaultChange(deletions = present.map { it.toRecordId() }, remote = true)) }
        present.forEach { id -> vault.items.remove(id)?.item?.wipe() }
        publish(vault)
    }

    suspend fun applyRemoteHeader(header: VaultHeader): Boolean = mutex.withLock {
        val current = requireHeader()
        if (current.vaultId != header.vaultId) throw VaultException.Corrupted("the server holds a different vault")
        if (current.encode().contentEquals(header.encode())) return@withLock false
        val seen = storage { store.seenVersions() }
        if (header.passwordVersion < seen.passwordVersion || header.recoveryVersion < seen.recoveryVersion) {
            throw VaultException.Corrupted("the server header is older than the one on this device")
        }
        storage { store.commit(VaultChange(header = header, remote = true)) }
        lockNow()
        true
    }

    suspend fun keepConflictCopy(id: RecordId): ItemId? = mutex.withLock {
        val vault = requireOpen()
        val existing = vault.items[id.toItemId()] ?: return@withLock null
        val copy = Item(newItemId(), existing.item.payload, existing.item.createdAtMillis, time.nowMillis(), tags = existing.item.tags, status = existing.item.status)
        persist(vault, copy, version = 1)
        copy.id
    }

    suspend fun exportBackup(attachments: AttachmentStore? = null): ByteArray = mutex.withLock {
        val vault = requireOpen()
        val records = storage { store.loadRecords() }
        val ids = vault.items.values.flatMap { entry -> entry.item.attachments.map(Attachment::id) }.distinct()
        val blobs = if (attachments == null) emptyMap() else storage { ids.mapNotNull { id -> attachments.read(id)?.let { id to it } }.toMap() }
        VaultBackup.encode(vault.header, records, blobs)
    }

    suspend fun verifyBackup(backup: ByteArray): BackupVerification = mutex.withLock {
        val vault = requireOpen()
        val contents = try {
            VaultBackup.decode(backup)
        } catch (error: VaultException) {
            return@withLock BackupVerification.CORRUPTED
        } catch (error: IllegalArgumentException) {
            return@withLock BackupVerification.CORRUPTED
        }
        val sameKey = contents.header.vaultId == vault.header.vaultId &&
            contents.header.recoveryVersion == vault.header.recoveryVersion &&
            contents.header.wrappedByRecovery.contentEquals(vault.header.wrappedByRecovery)
        if (!sameKey) return@withLock BackupVerification.OTHER_KEY
        try {
            computation { reader.verifyImport(contents.header, vault.vaultKey, contents.records, contents.attachments) }
            BackupVerification.VERIFIED
        } catch (error: VaultException.Corrupted) {
            BackupVerification.CORRUPTED
        }
    }

    suspend fun restoreBackup(backup: ByteArray, password: SecretChars, attachments: AttachmentStore? = null) {
        val contents = VaultBackup.decode(backup)
        importRemote(contents.header, contents.records, password, contents.attachments)
        if (attachments != null) storage { contents.attachments.forEach { (id, blob) -> attachments.write(id, blob) } }
    }

    suspend fun addItems(items: List<ImportedItem>): Int {
        items.forEach { addItem(it.payload, it.tags, it.status) }
        return items.size
    }

    fun search(query: String): List<Item> = (state.value as? VaultState.Unlocked)?.items.orEmpty().filter { it.matches(query) }

    suspend fun changeMasterPassword(current: SecretChars, new: SecretChars) = mutex.withLock {
        val vault = requireOpen()
        verifyPassword(vault.header, current)
        val change = computation { keyring.changePassword(vault.header, vault.vaultKey, new) }
        try {
            storage { store.commit(VaultChange(header = change.header)) }
        } catch (error: Throwable) {
            change.authKey.wipe()
            throw error
        }
        vault.header = change.header
        vault.authKey?.wipe()
        vault.authKey = change.authKey
        recordActivity()
    }

    suspend fun replaceRecoveryKey(password: SecretChars): RecoveryKey = mutex.withLock {
        val vault = requireOpen()
        verifyPassword(vault.header, password)
        val replacement = computation { keyring.replaceRecoveryKey(vault.header, vault.vaultKey) }
        try {
            storage { store.commit(VaultChange(header = replacement.header)) }
        } catch (error: Throwable) {
            replacement.recoveryKey.wipe()
            throw error
        }
        vault.header = replacement.header
        recordActivity()
        replacement.recoveryKey
    }

    suspend fun rotateVaultKey(password: SecretChars): RecoveryKey = mutex.withLock {
        val vault = requireOpen()
        val rotation = computation { translate(::wrongPassword) { keyring.rotateVaultKey(vault.header, password) } }
        rotation.previousVaultKey.wipe()
        val newKeys = hierarchy.deriveVaultKeys(rotation.vaultKey)
        try {
            val records = storage { store.loadRecords() }
            val resealed = computation { records.map { reseal(vault, newKeys, it) } }
            storage { store.commit(VaultChange(header = rotation.header, upserts = resealed)) }
            adoptRotation(vault, rotation, newKeys, resealed)
        } catch (error: Throwable) {
            newKeys.wipe()
            rotation.vaultKey.wipe()
            rotation.recoveryKey.wipe()
            rotation.authKey.wipe()
            throw error
        }
        forgetDeviceUnlock()
        recordActivity()
        rotation.recoveryKey
    }

    fun recordActivity() {
        if (open != null) scheduleLock(autoLockPolicy.idleTimeoutMillis)
    }

    fun onBackground() {
        if (open != null) scheduleLock(autoLockPolicy.backgroundTimeoutMillis)
    }

    fun onForeground() = recordActivity()

    private fun adoptRotation(vault: OpenVault, rotation: KeyRotation, newKeys: VaultKeys, resealed: List<EncryptedRecord>) {
        val versions = resealed.associate { it.id to it.version }
        vault.keys.wipe()
        vault.vaultKey.wipe()
        vault.keys = newKeys
        vault.vaultKey = rotation.vaultKey
        vault.header = rotation.header
        vault.authKey?.wipe()
        vault.authKey = rotation.authKey
        for ((id, current) in vault.items.entries.toList()) {
            vault.items[id] = OpenItem(current.item, versions[id.toRecordId()] ?: current.version)
        }
        for ((id, current) in vault.documents.entries.toList()) {
            vault.documents[id] = OpenDocument(current.kind, current.content, versions[id] ?: current.version)
        }
    }

    private suspend fun openWith(header: VaultHeader, vaultKey: SymmetricKey, seen: SeenVersions, authKey: SymmetricKey?) {
        val keys = hierarchy.deriveVaultKeys(vaultKey)
        val items = LinkedHashMap<ItemId, OpenItem>()
        val documents = LinkedHashMap<RecordId, OpenDocument>()
        try {
            val cipher = RecordCipher(crypto, header.formatVersion)
            val records = storage { store.loadRecords() }
            computation { reader.openAll(cipher, keys, records, seen, items, documents) }
            val vault = OpenVault(header, vaultKey, keys, cipher, items, documents, authKey)
            open = vault
            publish(vault)
            purgeExpiredTrash(vault)
            documentsChanged()
            recordActivity()
        } catch (error: Throwable) {
            wipe(items, documents)
            keys.wipe()
            vaultKey.wipe()
            authKey?.wipe()
            throw error
        }
    }

    private fun wipe(items: Map<ItemId, OpenItem>, documents: Map<RecordId, OpenDocument>) {
        items.values.forEach { it.item.wipe() }
        documents.values.forEach { it.content.fill(0) }
    }

    private suspend fun persist(vault: OpenVault, item: Item, version: Long) {
        val record = computation {
            SecretBytes.takeOwnership(ItemCodec.encode(item)).use { plaintext ->
                vault.cipher.seal(vault.keys.itemKey, RecordKind.ITEM, item.id.toRecordId(), version, plaintext)
            }
        }
        storage { store.commit(VaultChange(upserts = listOf(record))) }
        vault.items[item.id] = OpenItem(item, version)
        publish(vault)
        recordActivity()
    }

    private fun reseal(vault: OpenVault, newKeys: VaultKeys, record: EncryptedRecord): EncryptedRecord =
        vault.cipher.open(vault.keys.keyFor(record.kind), record).use { plaintext ->
            vault.cipher.seal(newKeys.keyFor(record.kind), record.kind, record.id, record.version + 1, plaintext)
        }

    private suspend fun verifyPassword(header: VaultHeader, password: SecretChars) {
        computation { translate(::wrongPassword) { keyring.unlockWithPassword(header, password) } }.close()
    }

    private suspend fun openDeviceKey(): SymmetricKey {
        val keyStore = deviceKeyStore ?: throw VaultException.DeviceUnlockNotEnabled()
        val sealed = storage { store.loadDeviceUnlock() } ?: throw VaultException.DeviceUnlockNotEnabled()
        val material = try {
            keyStore.open(sealed)
        } catch (error: DeviceKeyException.Invalidated) {
            forgetDeviceUnlock()
            throw error
        }
        if (material.size != CryptoSizes.KEY) {
            material.wipe()
            forgetDeviceUnlock()
            throw DeviceKeyException.Invalidated()
        }
        return SymmetricKey.takeOwnership(material)
    }

    private suspend fun forgetDeviceUnlock() {
        storage { store.saveDeviceUnlock(null) }
        deviceKeyStore?.delete()
    }

    private suspend fun requireHeader(): VaultHeader = storage { store.loadHeader() } ?: throw VaultException.NoVault()

    private fun requireOpen(): OpenVault = open ?: throw VaultException.NotUnlocked()

    private fun publish(vault: OpenVault) {
        val (trash, items) = vault.items.values.map { it.item }.partition { it.inTrash }
        mutableState.value = VaultState.Unlocked(
            items.sortedWith(compareBy(TitleOrder) { it.payload.title }),
            trash.sortedByDescending { it.deletedAtMillis },
        )
    }

    private fun lockNow() {
        autoLockJob?.cancel()
        autoLockJob = null
        val vault = open ?: return
        open = null
        vault.wipe()
        mutableState.value = VaultState.Locked
        documentsChanged()
    }

    private fun scheduleLock(delayMillis: Long) {
        autoLockJob?.cancel()
        autoLockJob = scope.launch {
            delay(delayMillis)
            lock()
        }
    }

    private suspend fun <T> storage(block: suspend () -> T): T = withContext(dispatchers.storage) { block() }

    private suspend fun <T> computation(block: suspend () -> T): T = withContext(dispatchers.computation) { block() }

    private inline fun <T> translate(onAuthenticationFailure: () -> VaultException, block: () -> T): T = try {
        block()
    } catch (error: CryptoException.AuthenticationFailed) {
        throw onAuthenticationFailure()
    } catch (error: CryptoException.RollbackDetected) {
        throw VaultException.Corrupted("an older vault header was replayed")
    }

    private fun wrongPassword(): VaultException = VaultException.WrongPassword()

    private fun wrongRecoveryKey(): VaultException = VaultException.WrongRecoveryKey()

    private fun documentsChanged() {
        mutableDocumentRevision.value++
    }

    private fun newItemId(): ItemId = RecordId.random(crypto).toItemId()

    private fun OpenVault.anyItem(id: ItemId): OpenItem = items[id] ?: throw VaultException.ItemNotFound(id.value)

    private fun OpenVault.activeItem(id: ItemId): OpenItem = anyItem(id).takeUnless { it.item.inTrash } ?: throw VaultException.ItemNotFound(id.value)

    private fun OpenVault.trashedItem(id: ItemId): OpenItem = anyItem(id).takeIf { it.item.inTrash } ?: throw VaultException.ItemNotFound(id.value)

    private fun ItemId.toRecordId(): RecordId = RecordId.parse(value)

    private fun RecordId.toItemId(): ItemId = ItemId.parse(toString())

    companion object {
        const val TRASH_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000
    }
}
