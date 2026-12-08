package dev.akkraizen.mnema.infra.sshagent

import dev.akkraizen.mnema.core.ssh.SshAgent
import dev.akkraizen.mnema.core.ssh.SshApprovals
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.SocketChannel
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

class SshAgentServerTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @Test
    fun `frames carry a length prefix and oversized frames end the connection`() {
        val output = ByteArrayOutputStream()
        AgentFrames.write(output, byteArrayOf(11))
        assertContentEquals(byteArrayOf(0, 0, 0, 1, 11), output.toByteArray())
        assertContentEquals(byteArrayOf(11), AgentFrames.read(ByteArrayInputStream(output.toByteArray())))
        assertNull(AgentFrames.read(ByteArrayInputStream(byteArrayOf(0x7F, 0, 0, 0, 1))))
        assertNull(AgentFrames.read(ByteArrayInputStream(ByteArray(0))))
    }

    @Test
    fun `a locked vault answers an identity request with no keys over the socket`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(Dispatchers.IO), FakeTimeProvider(), scope)
        val socket = Files.createTempDirectory("mnema-agent").resolve(SshAgentServer.SOCKET_NAME)
        val job = SshAgentServer(SshAgent(session, crypto, SshApprovals())).startOnUnixSocket(scope, socket)
        try {
            SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
                channel.connect(UnixDomainSocketAddress.of(socket))
                AgentFrames.write(Channels.newOutputStream(channel), byteArrayOf(11))
                assertContentEquals(byteArrayOf(12, 0, 0, 0, 0), AgentFrames.read(Channels.newInputStream(channel)))
            }
        } finally {
            job.cancel()
            scope.cancel()
        }
    }
}
