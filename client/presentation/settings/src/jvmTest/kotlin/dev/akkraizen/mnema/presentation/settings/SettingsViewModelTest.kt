package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.testing.FakeDeviceKeyStore
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.AutoLockPolicy
import dev.akkraizen.mnema.core.vault.AutoLockSettings
import dev.akkraizen.mnema.core.vault.DeviceUnlockStatus
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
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
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SettingsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val settingsStore = InMemorySettingsStore()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.session(): VaultSession {
        val session = VaultSession(
            InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope,
            deviceKeyStore = FakeDeviceKeyStore(),
        )
        session.create(chars("master password"))
        return session
    }

    private fun chars(text: String) = SecretChars.copyOf(text.toCharArray())

    @Test
    fun `changing the password validates the new one and the current one`() = runTest(dispatcher) {
        val session = session()
        val model = SettingsViewModel(session, AutoLockSettings(settingsStore))
        model.onIntent(SettingsIntent.Open(SettingsDialog.CHANGE_PASSWORD))
        model.onIntent(SettingsIntent.ChangePassword(chars("master password"), chars("new password"), chars("new passwort")))
        assertEquals(SettingsMessage.PASSWORDS_DIFFER, model.state.value.message)
        model.onIntent(SettingsIntent.ChangePassword(chars("guess"), chars("new password"), chars("new password")))
        assertEquals(SettingsMessage.WRONG_PASSWORD, model.state.value.message)
        assertEquals(SettingsDialog.CHANGE_PASSWORD, model.state.value.dialog)
        model.onIntent(SettingsIntent.ChangePassword(chars("master password"), chars("new password"), chars("new password")))
        assertEquals(SettingsMessage.PASSWORD_CHANGED, model.state.value.message)
        assertNull(model.state.value.dialog)
        session.lock()
        assertFailsWith<VaultException.WrongPassword> { session.unlock(chars("master password")) }
    }

    @Test
    fun `rotating the vault key shows the new recovery key`() = runTest(dispatcher) {
        val model = SettingsViewModel(session(), AutoLockSettings(settingsStore))
        model.onIntent(SettingsIntent.Open(SettingsDialog.ROTATE_VAULT_KEY))
        model.onIntent(SettingsIntent.RotateVaultKey(chars("master password")))
        assertEquals(64, assertNotNull(model.state.value.recoveryKey).length)
        assertNull(model.state.value.dialog)
        model.onIntent(SettingsIntent.RecoveryKeySaved)
        assertNull(model.state.value.recoveryKey)
    }

    @Test
    fun `device unlock can be enabled and disabled`() = runTest(dispatcher) {
        val model = SettingsViewModel(session(), AutoLockSettings(settingsStore))
        assertEquals(DeviceUnlockStatus.AVAILABLE, model.state.value.deviceUnlock)
        model.onIntent(SettingsIntent.EnableDeviceUnlock(chars("master password")))
        assertEquals(DeviceUnlockStatus.ENABLED, model.state.value.deviceUnlock)
        assertEquals(SettingsMessage.DEVICE_UNLOCK_ENABLED, model.state.value.message)
        model.onIntent(SettingsIntent.DisableDeviceUnlock)
        assertEquals(DeviceUnlockStatus.AVAILABLE, model.state.value.deviceUnlock)
    }

    @Test
    fun `lock locks the session`() = runTest(dispatcher) {
        val session = session()
        SettingsViewModel(session, AutoLockSettings(settingsStore)).onIntent(SettingsIntent.Lock)
        assertEquals(VaultState.Locked, session.state.value)
    }

    @Test
    fun `auto lock changes apply at once and are saved`() = runTest(dispatcher) {
        val session = session()
        val model = SettingsViewModel(session, AutoLockSettings(settingsStore))
        assertEquals(AutoLockPolicy.DEFAULT, model.state.value.autoLock)
        model.onIntent(SettingsIntent.SetIdleTimeout(60_000))
        model.onIntent(SettingsIntent.SetBackgroundTimeout(0))
        assertEquals(AutoLockPolicy(60_000, 0), session.autoLockPolicy)
        assertEquals(AutoLockPolicy(60_000, 0), AutoLockSettings(settingsStore).load())
        assertEquals(AutoLockPolicy(60_000, 0), SettingsViewModel(session, AutoLockSettings(settingsStore)).state.value.autoLock)
    }
}
