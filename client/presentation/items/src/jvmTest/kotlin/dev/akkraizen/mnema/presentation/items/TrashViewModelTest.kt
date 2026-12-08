package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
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

class TrashViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `deleted items can be restored, purged one by one or all at once`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val mail = session.addItem(Login("Почта"))
        val note = session.addItem(SecureNote("Заметка", Secret.fromText("текст")))
        val bank = session.addItem(Login("Банк"))
        val model = TrashViewModel(session)
        assertTrue(model.state.value.entries.isEmpty())

        session.deleteItem(mail.id)
        session.deleteItem(note.id)
        session.deleteItem(bank.id)
        val entry = model.state.value.entries.first { it.id == note.id }
        assertEquals(ItemType.NOTE, entry.type)
        assertEquals(time.nowMillis + VaultSession.TRASH_RETENTION_MILLIS, entry.purgedAtMillis)

        model.onIntent(TrashIntent.Restore(mail.id))
        assertEquals(listOf("Почта"), (session.state.value as VaultState.Unlocked).items.map { it.payload.title })
        model.onIntent(TrashIntent.Purge(note.id))
        assertEquals(listOf(bank.id), model.state.value.entries.map { it.id })
        model.onIntent(TrashIntent.Restore(note.id))
        assertTrue(model.state.value.failed)
        model.onIntent(TrashIntent.DismissError)
        assertFalse(model.state.value.failed)
        model.onIntent(TrashIntent.Empty)
        assertTrue(model.state.value.entries.isEmpty())
    }

    @Test
    fun `search narrows the trash and select all picks only what is shown`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val mail = session.addItem(Login("Почта"))
        val bank = session.addItem(Login("Банк", username = "client"))
        session.deleteItem(mail.id)
        session.deleteItem(bank.id)
        val model = TrashViewModel(session)

        model.onIntent(TrashIntent.Search("CLIENT"))
        assertEquals(listOf(bank.id), model.state.value.entries.map { it.id })
        assertEquals(2, model.state.value.total)

        model.onIntent(TrashIntent.SelectAll)
        assertEquals(setOf(bank.id), model.state.value.selected)

        model.onIntent(TrashIntent.Search("почт"))
        assertTrue(model.state.value.selected.isEmpty())

        model.onIntent(TrashIntent.Search(""))
        assertEquals(2, model.state.value.entries.size)
    }

    @Test
    fun `selected entries are restored or purged together`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val ids = listOf("One", "Two", "Three", "Four").map { session.addItem(Login(it)).id }
        ids.forEach { session.deleteItem(it) }
        val model = TrashViewModel(session)

        model.onIntent(TrashIntent.ToggleSelected(ids[0]))
        model.onIntent(TrashIntent.ToggleSelected(ids[1]))
        model.onIntent(TrashIntent.ToggleSelected(ids[1]))
        model.onIntent(TrashIntent.ToggleSelected(ids[2]))
        assertEquals(setOf(ids[0], ids[2]), model.state.value.selected)
        model.onIntent(TrashIntent.RestoreSelected)
        assertFalse(model.state.value.selecting)
        assertEquals(setOf(ids[0], ids[2]), (session.state.value as VaultState.Unlocked).items.mapTo(mutableSetOf()) { it.id })

        model.onIntent(TrashIntent.SelectAll)
        assertEquals(setOf(ids[1], ids[3]), model.state.value.selected)
        model.onIntent(TrashIntent.ClearSelection)
        assertFalse(model.state.value.selecting)
        model.onIntent(TrashIntent.ToggleSelected(ids[3]))
        model.onIntent(TrashIntent.PurgeSelected)
        assertEquals(listOf(ids[1]), model.state.value.entries.map { it.id })
        assertFalse(model.state.value.failed)
    }
}
