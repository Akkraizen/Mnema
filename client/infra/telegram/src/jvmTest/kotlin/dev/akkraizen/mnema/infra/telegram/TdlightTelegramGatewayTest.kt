package dev.akkraizen.mnema.infra.telegram

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.rotation.TelegramApiCredentials
import dev.akkraizen.mnema.core.rotation.TelegramAuthState
import dev.akkraizen.mnema.core.rotation.TelegramSessionData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TdlightTelegramGatewayTest {
    @Test
    fun `tdlib starts with an encrypted database and hands the session back`() = runBlocking {
        val gateway = TdlightTelegramGateway(useTestDc = true)
        assertTrue(gateway.isSupported)
        val credentials = TelegramApiCredentials(1, SecretBytes.copyOf("0123456789abcdef0123456789abcdef".encodeToByteArray()))
        val first = gateway.open(credentials, TelegramSessionData(SecretBytes.copyOf(ByteArray(32) { 7 }), SecretBytes.copyOf(ByteArray(0))))
        assertEquals(TelegramAuthState.WAIT_PHONE, withTimeout(60_000) { first.state.first { it == TelegramAuthState.WAIT_PHONE } })
        val saved = first.close()
        assertTrue(saved.files.read { it.isNotEmpty() })

        val second = gateway.open(credentials, saved)
        assertEquals(TelegramAuthState.WAIT_PHONE, withTimeout(60_000) { second.state.first { it == TelegramAuthState.WAIT_PHONE } })
        second.close().close()
    }
}
