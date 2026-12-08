package dev.akkraizen.mnema.presentation.unlock

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.testing.FakeDeviceKeyStore
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnlockViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val store = InMemoryVaultStore()
    private val keyStore = FakeDeviceKeyStore()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.session() =
        VaultSession(store, crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope, deviceKeyStore = keyStore)

    private fun chars(text: String) = SecretChars.copyOf(text.toCharArray())

    @Test
    fun `a new vault asks for creation and shows the recovery key once`() = runTest(dispatcher) {
        val model = UnlockViewModel(session())
        assertEquals(UnlockStage.CREATE, model.state.value.stage)
        model.onIntent(UnlockIntent.Create(chars("master password"), chars("master password")))
        assertEquals(UnlockStage.SHOW_RECOVERY_KEY, model.state.value.stage)
        assertEquals(64, model.state.value.recoveryKey!!.length)
        assertFalse(model.state.value.toString().contains(model.state.value.recoveryKey!!))
        model.onIntent(UnlockIntent.RecoveryKeySaved)
        assertEquals(UnlockStage.UNLOCKED, model.state.value.stage)
        assertNull(model.state.value.recoveryKey)
    }

    @Test
    fun `weak or mismatched passwords are refused before any work`() = runTest(dispatcher) {
        val model = UnlockViewModel(session())
        val short = chars("short")
        model.onIntent(UnlockIntent.Create(short, chars("short")))
        assertEquals(UnlockError.PASSWORD_TOO_SHORT, model.state.value.error)
        assertTrue(short.isWiped)
        model.onIntent(UnlockIntent.Create(chars("master password"), chars("master passwort")))
        assertEquals(UnlockError.PASSWORDS_DIFFER, model.state.value.error)
        assertEquals(UnlockStage.CREATE, model.state.value.stage)
    }

    @Test
    fun `unlocking reports a wrong password and then succeeds`() = runTest(dispatcher) {
        session().create(chars("master password"))
        val model = UnlockViewModel(session())
        assertEquals(UnlockStage.UNLOCK, model.state.value.stage)
        val wrong = chars("master passwort")
        model.onIntent(UnlockIntent.Unlock(wrong))
        assertEquals(UnlockError.WRONG_PASSWORD, model.state.value.error)
        assertTrue(wrong.isWiped)
        model.onIntent(UnlockIntent.Unlock(chars("master password")))
        assertEquals(UnlockStage.UNLOCKED, model.state.value.stage)
        assertNull(model.state.value.error)
    }

    @Test
    fun `the recovery key sets a new password`() = runTest(dispatcher) {
        val recoveryKey = session().create(chars("forgotten password")).format().concatToString()
        val model = UnlockViewModel(session())
        model.onIntent(UnlockIntent.StartRecovery)
        assertEquals(UnlockStage.RECOVER, model.state.value.stage)
        model.onIntent(UnlockIntent.Recover(chars("not a key"), chars("new password"), chars("new password")))
        assertEquals(UnlockError.MALFORMED_RECOVERY_KEY, model.state.value.error)
        model.onIntent(UnlockIntent.Recover(chars(recoveryKey.lowercase()), chars("new password"), chars("new password")))
        assertEquals(UnlockStage.UNLOCKED, model.state.value.stage)
    }

    @Test
    fun `device unlock is offered once enrolled`() = runTest(dispatcher) {
        val first = session()
        first.create(chars("master password"))
        first.enableDeviceUnlock(chars("master password"))
        first.lock()
        val model = UnlockViewModel(session())
        assertTrue(model.state.value.deviceUnlockEnabled)
        model.onIntent(UnlockIntent.UnlockWithDevice)
        assertEquals(UnlockStage.UNLOCKED, model.state.value.stage)
    }
}
