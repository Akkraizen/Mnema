package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.testing.FakeDeviceKeyStore
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class DeviceUnlockTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val store = InMemoryVaultStore()
    private val keyStore = FakeDeviceKeyStore()

    private fun password(text: String) = SecretChars.copyOf(text.toCharArray())

    private fun TestScope.session(deviceKeyStore: DeviceKeyStore? = keyStore) = VaultSession(
        store, crypto, SingleDispatcherProvider(StandardTestDispatcher(testScheduler)), FakeTimeProvider(), backgroundScope,
        deviceKeyStore = deviceKeyStore,
    )

    @Test
    fun `status reflects support and enrollment`() = runTest {
        assertEquals(DeviceUnlockStatus.UNSUPPORTED, session(deviceKeyStore = null).deviceUnlockStatus())
        val session = session()
        session.create(password("master"))
        assertEquals(DeviceUnlockStatus.AVAILABLE, session.deviceUnlockStatus())
        session.enableDeviceUnlock(password("master"))
        assertEquals(DeviceUnlockStatus.ENABLED, session.deviceUnlockStatus())
        keyStore.available = false
        assertEquals(DeviceUnlockStatus.UNSUPPORTED, session.deviceUnlockStatus())
    }

    @Test
    fun `enabling requires the master password`() = runTest {
        val session = session()
        session.create(password("master"))
        assertFailsWith<VaultException.WrongPassword> { session.enableDeviceUnlock(password("guess")) }
        assertNull(store.loadDeviceUnlock())
    }

    @Test
    fun `the device key unlocks the vault`() = runTest {
        val session = session()
        session.create(password("master"))
        session.addItem(Login("Mail"))
        session.enableDeviceUnlock(password("master"))
        session.lock()
        session.unlockWithDevice()
        assertEquals(1, (session.state.value as VaultState.Unlocked).items.size)
    }

    @Test
    fun `a cancelled prompt keeps the vault locked and the enrollment`() = runTest {
        val session = session()
        session.create(password("master"))
        session.enableDeviceUnlock(password("master"))
        session.lock()
        keyStore.nextOpen = DeviceKeyException.Cancelled()
        assertFailsWith<DeviceKeyException.Cancelled> { session.unlockWithDevice() }
        assertEquals(VaultState.Locked, session.state.value)
        assertEquals(DeviceUnlockStatus.ENABLED, session.deviceUnlockStatus())
    }

    @Test
    fun `an invalidated device key removes the enrollment`() = runTest {
        val session = session()
        session.create(password("master"))
        session.enableDeviceUnlock(password("master"))
        session.lock()
        keyStore.nextOpen = DeviceKeyException.Invalidated()
        assertFailsWith<DeviceKeyException.Invalidated> { session.unlockWithDevice() }
        assertEquals(DeviceUnlockStatus.AVAILABLE, session.deviceUnlockStatus())
        assertEquals(1, keyStore.deletions)
    }

    @Test
    fun `unlocking with the device fails when it was never enabled`() = runTest {
        val session = session()
        session.create(password("master"))
        session.lock()
        assertFailsWith<VaultException.DeviceUnlockNotEnabled> { session.unlockWithDevice() }
    }

    @Test
    fun `rotating the vault key removes the device enrollment`() = runTest {
        val session = session()
        session.create(password("master"))
        session.enableDeviceUnlock(password("master"))
        session.rotateVaultKey(password("master"))
        assertEquals(DeviceUnlockStatus.AVAILABLE, session.deviceUnlockStatus())
    }

    @Test
    fun `reauthentication accepts only the master password`() = runTest {
        val session = session()
        session.create(password("master"))
        session.reauthenticate(password("master"))
        assertFailsWith<VaultException.WrongPassword> { session.reauthenticate(password("guess")) }
        assertIs<VaultState.Unlocked>(session.state.value)
    }
}
