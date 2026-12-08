package dev.akkraizen.mnema.presentation.sync

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.sync.HeaderReplacement
import dev.akkraizen.mnema.core.sync.RecordUpload
import dev.akkraizen.mnema.core.sync.RemoteDevice
import dev.akkraizen.mnema.core.sync.RemoteSecondFactor
import dev.akkraizen.mnema.core.sync.RemoteHeader
import dev.akkraizen.mnema.core.sync.RemotePrelogin
import dev.akkraizen.mnema.core.sync.RemotePull
import dev.akkraizen.mnema.core.sync.RemotePush
import dev.akkraizen.mnema.core.sync.SignInResult
import dev.akkraizen.mnema.core.sync.SyncEngine
import dev.akkraizen.mnema.core.sync.SyncException
import dev.akkraizen.mnema.core.sync.SyncGateway
import dev.akkraizen.mnema.core.sync.SyncStatus
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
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
import kotlin.test.assertIs

class SyncViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private class OfflineGateway : SyncGateway {
        var setupToken: String? = null

        override suspend fun prelogin(server: String): RemotePrelogin = throw SyncException.Unreachable()

        override suspend fun setup(server: String, setupToken: String, authKey: SecretBytes, header: ByteArray, prelogin: RemotePrelogin, deviceName: String): SignInResult {
            this.setupToken = setupToken
            throw SyncException.Forbidden()
        }

        override suspend fun signIn(server: String, authKey: SecretBytes, deviceName: String, deviceId: String?, secondFactorCode: String?): SignInResult =
            throw SyncException.Unreachable()

        override suspend fun secondFactorEnabled(server: String, token: String): Boolean = false

        override suspend fun beginSecondFactor(server: String, token: String): RemoteSecondFactor = throw SyncException.Unreachable()

        override suspend fun confirmSecondFactor(server: String, token: String, code: String) = Unit

        override suspend fun disableSecondFactor(server: String, token: String, code: String) = Unit

        override suspend fun signOut(server: String, token: String) = Unit

        override suspend fun devices(server: String, token: String): List<RemoteDevice> = emptyList()

        override suspend fun approve(server: String, token: String, deviceId: String) = Unit

        override suspend fun revoke(server: String, token: String, deviceId: String) = Unit

        override suspend fun header(server: String, token: String): RemoteHeader = throw SyncException.Unreachable()

        override suspend fun replaceHeader(server: String, token: String, replacement: HeaderReplacement): Long = throw SyncException.Unreachable()

        override suspend fun pull(server: String, token: String, since: Long): RemotePull = throw SyncException.Unreachable()

        override suspend fun push(server: String, token: String, uploads: List<RecordUpload>): RemotePush = throw SyncException.Unreachable()

    override suspend fun reminders(server: String, token: String): Set<String> = throw SyncException.Unreachable()

    override suspend fun putReminder(server: String, token: String, id: String, dueAtMillis: Long) = Unit

    override suspend fun deleteReminder(server: String, token: String, id: String) = Unit

    override suspend fun attachments(server: String, token: String): Set<String> = throw SyncException.Unreachable()

    override suspend fun putAttachment(server: String, token: String, id: String, blob: ByteArray) = Unit

    override suspend fun attachment(server: String, token: String, id: String): ByteArray = throw SyncException.Unreachable()

    override suspend fun deleteAttachment(server: String, token: String, id: String) = Unit
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `addresses and names are checked and server errors are shown`() = runTest(dispatcher) {
        val store = InMemoryVaultStore()
        val session = VaultSession(store, crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val gateway = OfflineGateway()
        val engine = SyncEngine(session, store, store, InMemorySettingsStore(), gateway, crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider())
        val model = SyncViewModel(engine)

        model.onIntent(SyncIntent.SetServer("http://vault.example.test"))
        model.onIntent(SyncIntent.Connect(SecretChars.copyOf("token".toCharArray())))
        assertEquals(SyncError.INVALID_ADDRESS, model.state.value.error)

        model.onIntent(SyncIntent.SetServer("https://vault.example.test/"))
        model.onIntent(SyncIntent.Connect(SecretChars.copyOf("token".toCharArray())))
        assertEquals(SyncError.NAME_REQUIRED, model.state.value.error)

        model.onIntent(SyncIntent.SetDeviceName("Laptop"))
        model.onIntent(SyncIntent.Connect(SecretChars.copyOf("token".toCharArray())))
        assertEquals("token", gateway.setupToken)
        assertEquals(SyncError.FORBIDDEN, model.state.value.error)
        assertEquals("https://vault.example.test", model.state.value.server)
        assertFalse(model.state.value.busy)
        assertIs<SyncStatus.Disconnected>(model.state.value.status)

        model.onIntent(SyncIntent.Join(SecretChars.copyOf("master password".toCharArray())))
        assertEquals(SyncError.VAULT_EXISTS, model.state.value.error)
    }
}
