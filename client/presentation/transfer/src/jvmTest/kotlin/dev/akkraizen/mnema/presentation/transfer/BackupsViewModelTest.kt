package dev.akkraizen.mnema.presentation.transfer

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryBackupFolder
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.VaultSession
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

class BackupsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `backups can be switched off and made on demand`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val folder = InMemoryBackupFolder()
        val model = BackupsViewModel(session, ScheduledBackups(session, folder, InMemorySettingsStore(), time))

        model.onIntent(BackupsIntent.SetEnabled(false))
        assertFalse(model.state.value.enabled)
        model.onIntent(BackupsIntent.BackUpNow)
        assertEquals(1, folder.files.size)
        assertEquals(time.nowMillis, model.state.value.lastBackupAtMillis)
        assertEquals(null, model.state.value.lastVerifiedAtMillis)

        time.advanceBy(1_000)
        model.onIntent(BackupsIntent.VerifyNow)
        assertEquals(time.nowMillis, model.state.value.lastVerifiedAtMillis)
        assertFalse(model.state.value.verificationFailed)
    }
}
