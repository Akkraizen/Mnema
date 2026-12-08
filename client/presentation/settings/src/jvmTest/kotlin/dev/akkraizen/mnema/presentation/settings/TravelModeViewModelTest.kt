package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.rotation.TravelFailure
import dev.akkraizen.mnema.core.rotation.TravelMode
import dev.akkraizen.mnema.core.rotation.TravelSync
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemoryBackupFolder
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.Attachments
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TravelModeViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private inner class Documents : WorkflowDocuments {
        private val map = linkedMapOf<RecordId, ByteArray>()

        override suspend fun all(): Map<RecordId, ByteArray> = map.mapValues { it.value.copyOf() }

        override suspend fun save(id: RecordId?, content: ByteArray): RecordId = (id ?: RecordId.random(crypto)).also { map[it] = content.copyOf() }

        override suspend fun delete(id: RecordId) {
            map.remove(id)
        }
    }

    private class Sync : TravelSync {
        var connected = false

        override val completedSyncs: Flow<Long> = MutableStateFlow(0L)

        override suspend fun connected(): Boolean = connected

        override suspend fun sync(): Boolean = true

        override suspend fun resync(): Boolean = true

        override suspend fun pending(): Set<ItemId> = emptySet()

        override suspend fun forget(ids: Collection<ItemId>) = Unit
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `tags are chosen from the vault and travel mode needs sync before it hides them`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(Login("Bank"), tags = listOf("Money"))
        session.addItem(Login("Mail"), tags = listOf("Work"))
        val settings = InMemorySettingsStore()
        val sync = Sync()
        val travel = TravelMode(session, Documents(), sync, Attachments(session, InMemoryAttachmentStore(), settings, crypto), ScheduledBackups(session, InMemoryBackupFolder(), settings, time), settings)
        val model = TravelModeViewModel(session, travel)

        assertEquals(listOf("Money", "Work"), model.state.value.availableTags)
        model.onIntent(TravelModeIntent.ToggleTag("Money"))
        assertEquals(listOf("Money"), model.state.value.selectedTags)
        assertEquals(1, model.state.value.matching)

        model.onIntent(TravelModeIntent.Enable)
        assertEquals(TravelFailure.NOT_CONNECTED, model.state.value.failure)
        assertFalse(model.state.value.enabled)

        sync.connected = true
        model.onIntent(TravelModeIntent.Enable)
        assertTrue(model.state.value.enabled)
        assertEquals(1, model.state.value.hidden)
        assertEquals(null, model.state.value.failure)

        model.onIntent(TravelModeIntent.Disable)
        assertFalse(model.state.value.enabled)
        model.onIntent(TravelModeIntent.ToggleTag("money"))
        assertTrue(model.state.value.selectedTags.isEmpty())
    }
}
