package dev.akkraizen.mnema.infra.browser

import dev.akkraizen.mnema.core.browser.BrowserRequest
import dev.akkraizen.mnema.core.browser.BrowserResponse
import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.core.browser.BrowserTheme
import dev.akkraizen.mnema.core.browser.ThemeRole
import dev.akkraizen.mnema.core.vault.ThemeMode
import dev.akkraizen.mnema.core.browser.SettingsBrowserClientStore
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.common.DispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.SocketChannel
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class BrowserBridgeServerTest {
    private fun SocketChannel.ask(json: String): JsonObject {
        Frames.write(this, json.encodeToByteArray())
        return Json.parseToJsonElement(Frames.read(this)!!.decodeToString()) as JsonObject
    }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    @Test
    fun `the extension pairs, reads logins and fills over the socket`() = runBlocking {
        val crypto = SodiumCrypto.initialize()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = VaultSession(InMemoryVaultStore(), crypto, DispatcherProvider.withStorage(Dispatchers.IO), FakeTimeProvider(), scope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val item = session.addItem(Login("Почта", username = "owner", password = Secret.fromText("p\"1"), urls = listOf("https://mail.example.test")))
        val service = BrowserService(session, SettingsBrowserClientStore(InMemorySettingsStore()), crypto, TotpGenerator(crypto), FakeTimeProvider())
        val path = Files.createTempDirectory("bridge").resolve("browser.sock")
        BrowserBridgeServer(service, path).start(scope)
        try {
            SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
                channel.connect(UnixDomainSocketAddress.of(path))
                assertEquals("INVALID", channel.ask("not json").text("error"))
                val pending = channel.ask("{\"id\":\"1\",\"type\":\"pair\",\"name\":\"Firefox\"}")
                assertEquals("pairPending", pending.text("type"))
                assertEquals("1", pending.text("id"))
                service.approve(pending.text("requestId"))
                val token = channel.ask("{\"id\":\"2\",\"type\":\"pairStatus\",\"requestId\":\"${pending.text("requestId")}\"}").text("token")
                val logins = channel.ask("{\"id\":\"3\",\"type\":\"logins\",\"token\":\"$token\",\"url\":\"https://mail.example.test/\"}")
                assertEquals(item.id.value, (logins.getValue("logins") as kotlinx.serialization.json.JsonArray).single().let { (it as JsonObject).text("id") })
                val filled = channel.ask("{\"id\":\"4\",\"type\":\"credentials\",\"token\":\"$token\",\"url\":\"https://mail.example.test/\",\"itemId\":\"${item.id.value}\"}")
                assertEquals("p\"1", filled.text("password"))
                val lookalike = channel.ask("{\"id\":\"6\",\"type\":\"logins\",\"token\":\"$token\",\"url\":\"https://mail.examp1e.test/\"}")
                assertEquals("mail.example.test", lookalike.text("lookalike"))
                assertEquals("NOT_PAIRED", channel.ask("{\"id\":\"5\",\"type\":\"logins\",\"token\":\"x\",\"url\":\"https://mail.example.test/\"}").text("error"))
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `the theme reply carries the mode and both palettes as hex colours`() {
        val theme = BrowserTheme(ThemeMode.SYSTEM, mapOf(ThemeRole.PRIMARY to 0xFF00696B.toInt()), mapOf(ThemeRole.PRIMARY to 0x0080D5D4))
        val reply = Json.parseToJsonElement(BrowserMessageCodec.encode("7", BrowserResponse.Theme(theme)).decodeToString()) as JsonObject
        assertEquals("theme", reply.text("type"))
        assertEquals("system", reply.text("mode"))
        assertEquals("#00696b", (reply.getValue("light") as JsonObject).text("primary"))
        assertEquals("#80d5d4", (reply.getValue("dark") as JsonObject).text("primary"))
        assertEquals(BrowserRequest.Theme("t"), BrowserMessageCodec.decode("{\"id\":\"8\",\"type\":\"theme\",\"token\":\"t\"}".encodeToByteArray()).request)
    }

    @Test
    fun `passkey requests decode their lists and replies carry every field`() {
        val create = BrowserMessageCodec.decode(
            "{\"id\":\"9\",\"type\":\"passkeyCreate\",\"token\":\"t\",\"url\":\"https://example.test/\",\"rpId\":\"example.test\",\"userHandle\":\"AQID\",\"userName\":\"me\",\"challenge\":\"AA\",\"algorithms\":[-8,-7,\"x\"],\"excludeIds\":[\"Bw\",3]}".encodeToByteArray(),
        ).request
        assertEquals(BrowserRequest.PasskeyCreate("t", "https://example.test/", "example.test", "AQID", "me", "AA", listOf(-8, -7), listOf("Bw")), create)
        val get = BrowserMessageCodec.decode("{\"id\":\"10\",\"type\":\"passkeyGet\",\"token\":\"t\",\"url\":\"https://example.test/\",\"challenge\":\"AA\"}".encodeToByteArray()).request
        assertEquals(BrowserRequest.PasskeyGet("t", "https://example.test/", null, "AA", emptyList()), get)
        val reply = Json.parseToJsonElement(
            BrowserMessageCodec.encode("11", BrowserResponse.PasskeyAssertion("Bw", "e30", "AA", "MA", "AQID")).decodeToString(),
        ) as JsonObject
        assertEquals("passkeyAssertion", reply.text("type"))
        assertEquals("e30", reply.text("clientDataJSON"))
        assertEquals("AQID", reply.text("userHandle"))
    }
}
