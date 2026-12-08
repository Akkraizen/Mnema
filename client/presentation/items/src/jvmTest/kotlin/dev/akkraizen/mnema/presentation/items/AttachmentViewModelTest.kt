package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Attachment
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.Attachments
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AttachmentViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `files are added, exported, wiped after saving and removed`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val item = session.addItem(Login("Банк"))
        val model = AttachmentViewModel(session, Attachments(session, InMemoryAttachmentStore(), InMemorySettingsStore(), crypto))

        model.onIntent(AttachmentIntent.Add(item.id, "contract.txt", "signed".encodeToByteArray()))
        assertEquals(AttachmentMessage.ADDED, model.state.value.message)
        val attachment = (session.state.value as VaultState.Unlocked).items.single().attachments.single()

        model.onIntent(AttachmentIntent.Export(item.id, attachment.id))
        val export = model.state.value.export!!
        assertEquals("contract.txt", export.name)
        assertEquals("signed", export.content.decodeToString())
        model.onIntent(AttachmentIntent.Exported(saved = true))
        assertTrue(export.content.all { it == 0.toByte() })
        assertNull(model.state.value.export)
        assertEquals(AttachmentMessage.SAVED, model.state.value.message)

        model.onIntent(AttachmentIntent.Add(item.id, "huge.bin", null))
        assertEquals(AttachmentMessage.TOO_LARGE, model.state.value.message)
        model.onIntent(AttachmentIntent.Add(item.id, "huge.bin", ByteArray(Attachment.MAX_SIZE_BYTES.toInt() + 1)))
        assertEquals(AttachmentMessage.TOO_LARGE, model.state.value.message)

        model.onIntent(AttachmentIntent.Remove(item.id, attachment.id))
        assertEquals(AttachmentMessage.REMOVED, model.state.value.message)
        assertTrue((session.state.value as VaultState.Unlocked).items.single().attachments.isEmpty())
        model.onIntent(AttachmentIntent.Export(item.id, attachment.id))
        assertEquals(AttachmentMessage.MISSING, model.state.value.message)
    }
}
