package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.ssh.SshAgent
import dev.akkraizen.mnema.core.ssh.SshAgentEndpoint
import dev.akkraizen.mnema.core.ssh.SshAgentSettings
import dev.akkraizen.mnema.core.ssh.SshApprovals
import dev.akkraizen.mnema.core.ssh.SshSignApproval
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SshAgentViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the agent is switched on only where an endpoint exists and approvals reach the dialog`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val store = InMemorySettingsStore()
        val approvals = SshApprovals()
        val desktop = SshAgentViewModel(session, SshAgent(session, crypto, approvals), SshAgentSettings(store), approvals, SshAgentEndpoint("/tmp/agent.sock"))
        desktop.onIntent(SshAgentIntent.SetEnabled(true))
        assertTrue(desktop.state.value.enabled)
        assertEquals("true", store.read(SshAgentSettings.KEY))

        val phoneSettings = InMemorySettingsStore()
        val phone = SshAgentViewModel(session, SshAgent(session, crypto, approvals), SshAgentSettings(phoneSettings), approvals, SshAgentEndpoint.NONE)
        phone.onIntent(SshAgentIntent.SetEnabled(true))
        assertFalse(phone.state.value.enabled)
        assertFalse(phone.state.value.available)

        val request = SshSignApproval("Прод", "SHA256:abc", "deploy")
        val answer = async { approvals.ask(request) }
        assertEquals(request, desktop.state.value.pending)
        desktop.onIntent(SshAgentIntent.Approve)
        assertTrue(answer.await())
        assertNull(desktop.state.value.pending)
    }
}
