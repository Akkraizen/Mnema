package dev.akkraizen.mnema.server.vault.data

import com.sun.net.httpserver.HttpServer
import dev.akkraizen.mnema.server.vault.domain.SecurityAlert
import kotlinx.coroutines.test.runTest
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RemindersAdapterTest {
    private val database = TestDatabase.create()
    private val reminders = ExposedReminderRepository(database)

    @AfterTest
    fun tearDown() = database.close()

    @Test
    fun `reminders are due once and purged after sending`() = runTest {
        reminders.put("a", 100)
        reminders.put("b", 500)
        reminders.put("a", 200)
        assertEquals(listOf("a"), reminders.due(300))
        reminders.markSent("a")
        assertTrue(reminders.due(300).isEmpty())
        assertEquals(1, reminders.purgeSent(1_000))
        assertEquals(listOf("b"), reminders.ids())
        assertTrue(reminders.delete("b"))
    }

    @Test
    fun `ntfy receives a message without any vault data`() = runTest {
        val received = mutableListOf<Pair<String?, String>>()
        val priorities = mutableListOf<String?>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/mnema") { exchange ->
            received += exchange.requestHeaders.getFirst("Authorization") to exchange.requestBody.readBytes().decodeToString()
            priorities += exchange.requestHeaders.getFirst("Priority")
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }
        server.start()
        try {
            val notifier = NtfyNotifier("http://127.0.0.1:${server.address.port}/mnema", "tk")
            notifier.notifyExpiry()
            notifier.alert(SecurityAlert.DEVICE_WAITING)
            notifier.alert(SecurityAlert.SIGN_IN_FAILED)
        } finally {
            server.stop(0)
        }
        assertEquals(listOf<String?>("Bearer tk", "Bearer tk", "Bearer tk"), received.map { it.first })
        assertTrue(received.first().second.contains("Mnema"))
        assertEquals(listOf<String?>("default", "high", "high"), priorities.toList())
        assertTrue(received.map { it.second }.distinct().size == 3)
    }
}
