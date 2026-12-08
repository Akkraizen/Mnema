package dev.akkraizen.mnema.presentation.transfer

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportFormat
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ImportedItem
import dev.akkraizen.mnema.core.vault.ItemImporter
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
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
import kotlin.test.assertTrue

class TransferViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val importer = object : ItemImporter {
        override fun parse(format: ImportFormat, content: ByteArray): ImportResult {
            if (content.isEmpty()) throw ImportException.Unreadable()
            return ImportResult(listOf(ImportedItem(Login("Импорт"))), skipped = 2)
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `import, export and restore`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = 1_700_000_000_000)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val model = TransferViewModel(session, importer, time, InMemoryAttachmentStore())

        model.onIntent(TransferIntent.Import(ImportFormat.CSV, ByteArray(0)))
        assertEquals(TransferError.UNREADABLE, model.state.value.error)
        model.onIntent(TransferIntent.Import(ImportFormat.CSV, byteArrayOf(1)))
        assertEquals(1, model.state.value.imported)
        assertEquals(2, model.state.value.skipped)

        model.onIntent(TransferIntent.Export)
        val export = model.state.value.pendingExport!!
        assertEquals("mnema-2023-11-14.mnemabackup", export.fileName)
        model.onIntent(TransferIntent.ExportFinished(saved = true))
        assertTrue(model.state.value.exported)

        val fresh = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        fresh.load()
        val restore = TransferViewModel(fresh, importer, time, InMemoryAttachmentStore())
        restore.onIntent(TransferIntent.Restore(export.content, SecretChars.copyOf("nope".toCharArray())))
        assertEquals(TransferError.WRONG_PASSWORD, restore.state.value.error)
        restore.onIntent(TransferIntent.Restore(export.content, SecretChars.copyOf("master password".toCharArray())))
        assertEquals(listOf("Импорт"), (fresh.state.value as VaultState.Unlocked).items.map { it.payload.title })
    }
}
