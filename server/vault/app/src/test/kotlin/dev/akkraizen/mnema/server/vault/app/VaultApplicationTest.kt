package dev.akkraizen.mnema.server.vault.app

import dev.akkraizen.mnema.server.vault.data.SodiumSecrets
import dev.akkraizen.mnema.server.vault.data.VaultDatabase
import dev.akkraizen.mnema.shared.protocol.ProtocolPaths
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class VaultApplicationTest {
    @Test
    fun `configuration comes from MNEMA variables`() {
        val config = VaultConfig.fromEnvironment(
            mapOf(
                "MNEMA_DATABASE_URL" to "jdbc:postgresql://db/mnema",
                "MNEMA_DATABASE_USER" to "mnema",
                "MNEMA_DATABASE_PASSWORD" to "secret",
                "MNEMA_PORT" to "9000",
                "MNEMA_SETUP_TOKEN" to " ",
                "MNEMA_BEHIND_PROXY" to "false",
            ),
        )
        assertEquals(9000, config.port)
        assertNull(config.setupToken)
        assertFalse(config.behindProxy)
        assertFalse(config.toString().contains("secret"))
        assertFailsWith<IllegalArgumentException> { VaultConfig.fromEnvironment(emptyMap()) }
        assertFailsWith<IllegalArgumentException> {
            VaultConfig.fromEnvironment(mapOf("MNEMA_DATABASE_URL" to "u", "MNEMA_DATABASE_USER" to "u", "MNEMA_DATABASE_PASSWORD" to "p", "MNEMA_PORT" to "x"))
        }
    }

    @Test
    fun `the module serves the api behind a proxy`() = testApplication {
        val url = "jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
        val config = VaultConfig(databaseUrl = url, databaseUser = "sa", databasePassword = "")
        val database = VaultDatabase.connect(url, "sa", "")
        val secrets = runBlocking { SodiumSecrets.initialize(opsLimit = 1UL, memLimitBytes = 8 * 1024 * 1024) }
        application { vaultModule(config, database, secrets) }
        val response = client.get(ProtocolPaths.PRELOGIN) { header("X-Forwarded-For", "203.0.113.5") }
        assertEquals(HttpStatusCode.PreconditionFailed, response.status)
    }
}
