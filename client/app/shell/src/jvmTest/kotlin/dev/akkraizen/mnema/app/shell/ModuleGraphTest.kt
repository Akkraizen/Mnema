package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.testing.FakeClipboard
import dev.akkraizen.mnema.core.testing.FakeDeviceKeyStore
import dev.akkraizen.mnema.core.testing.InMemoryBackupFolder
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.vault.AttachmentStore
import dev.akkraizen.mnema.core.vault.BackupFolder
import dev.akkraizen.mnema.core.vault.Clipboard
import dev.akkraizen.mnema.core.vault.DeviceKeyStore
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.database.createJvmVaultDatabase
import dev.akkraizen.mnema.presentation.audit.AuditViewModel
import dev.akkraizen.mnema.presentation.editor.EditorViewModel
import dev.akkraizen.mnema.presentation.graph.GraphViewModel
import dev.akkraizen.mnema.presentation.editor.GeneratorViewModel
import dev.akkraizen.mnema.presentation.items.ItemsViewModel
import dev.akkraizen.mnema.presentation.items.AttachmentViewModel
import dev.akkraizen.mnema.presentation.settings.AppearanceViewModel
import dev.akkraizen.mnema.presentation.settings.TrayViewModel
import dev.akkraizen.mnema.presentation.settings.EmailAliasViewModel
import dev.akkraizen.mnema.presentation.settings.SshAgentViewModel
import dev.akkraizen.mnema.presentation.settings.SettingsViewModel
import dev.akkraizen.mnema.presentation.transfer.BackupsViewModel
import dev.akkraizen.mnema.presentation.unlock.UnlockViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ModuleGraphTest {
    private val clipboard = FakeClipboard()

    private val testPlatform = module {
        includes(jvmPlatformModule)
        single { createJvmVaultDatabase(null) }
        single<Clipboard> { clipboard }
        single<DeviceKeyStore> { FakeDeviceKeyStore() }
        single<BackupFolder> { InMemoryBackupFolder() }
        single<AttachmentStore> { InMemoryAttachmentStore() }
    }

    private lateinit var koin: Koin

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        koin = koinApplication { modules(mnemaModules(testPlatform)) }.koin
    }

    @AfterTest
    fun tearDown() {
        koin.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `every view model resolves`() {
        assertNotNull(koin.get<UnlockViewModel>())
        assertNotNull(koin.get<ItemsViewModel>())
        assertNotNull(koin.get<EditorViewModel>())
        assertNotNull(koin.get<GeneratorViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
        assertNotNull(koin.get<AppearanceViewModel>())
        assertNotNull(koin.get<TrayViewModel>())
        assertNotNull(koin.get<GraphViewModel>())
        assertNotNull(koin.get<AuditViewModel>())
        assertNotNull(koin.get<BackupsViewModel>())
        assertNotNull(koin.get<EmailAliasViewModel>())
        assertNotNull(koin.get<AttachmentViewModel>())
        assertNotNull(koin.get<SshAgentViewModel>())
    }

    @Test
    fun `locking the vault clears a copied secret`() = runBlocking {
        val job = koin.bootstrap()
        val session = koin.get<VaultSession>()
        session.create(SecretChars.copyOf("master password".toCharArray()))
        koin.get<SecretClipboard>().copy("secret".toCharArray())
        assertEquals("secret", clipboard.content)
        session.lock()
        withTimeout(5_000) {
            while (clipboard.content != null) kotlinx.coroutines.delay(10)
        }
        assertNull(clipboard.content)
        assertEquals(VaultState.Locked, session.state.first())
        job.cancel()
    }
}
